export const MAX_UPLOAD_SIZE = 20 * 1024 * 1024

const ALLOWED_DOCUMENT_TYPES = {
  pdf: {
    label: 'PDF',
    mimeTypes: ['application/pdf'],
    signatures: [[0x25, 0x50, 0x44, 0x46]],
  },
  docx: {
    label: 'DOCX',
    mimeTypes: [
      'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
      'application/zip',
    ],
    signatures: [[0x50, 0x4b, 0x03, 0x04], [0x50, 0x4b, 0x05, 0x06], [0x50, 0x4b, 0x07, 0x08]],
  },
}

// Biểu mẫu dạng bảng tính được phép trong Quy định hồ sơ (F-AD-02: .xlsx)
const ALLOWED_HO_SO_TYPES = {
  ...ALLOWED_DOCUMENT_TYPES,
  xlsx: {
    label: 'XLSX',
    mimeTypes: [
      'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      'application/zip',
    ],
    signatures: [[0x50, 0x4b, 0x03, 0x04], [0x50, 0x4b, 0x05, 0x06], [0x50, 0x4b, 0x07, 0x08]],
  },
}

export function getFileExtension(fileName = '') {
  return fileName.split('.').pop()?.toLowerCase() ?? ''
}

export async function validateThuyetMinhFile(file) {
  if (!file) return { valid: false, message: 'Vui lòng chọn file thuyết minh.' }
  if (file.size <= 0) return { valid: false, message: 'Tệp tin tải lên rỗng.' }
  if (file.size > MAX_UPLOAD_SIZE) return { valid: false, message: 'Dung lượng tối đa là 20MB cho mỗi file.' }

  const ext = getFileExtension(file.name)
  const rule = ALLOWED_DOCUMENT_TYPES[ext]
  if (!rule) return { valid: false, message: 'Chỉ hỗ trợ file PDF hoặc DOCX cho bản thuyết minh.' }

  if (file.type && !rule.mimeTypes.includes(file.type)) {
    return { valid: false, message: `File ${rule.label} có MIME type không hợp lệ.` }
  }

  const header = new Uint8Array(await file.slice(0, 8).arrayBuffer())
  const hasValidSignature = rule.signatures.some(signature =>
    signature.every((byte, index) => header[index] === byte)
  )

  if (!hasValidSignature) {
    return { valid: false, message: 'Tệp tin bị sai chữ ký định dạng thực tế. Vui lòng chọn đúng file PDF hoặc DOCX.' }
  }

  return { valid: true }
}

/**
 * Validate file nộp theo một mục Quy định hồ sơ (F-AD-03): PDF, DOCX hoặc XLSX, tối đa 20MB,
 * kiểm tra MIME + chữ ký định dạng thực tế.
 */
export async function validateHoSoFile(file, tenBieuMau = 'tài liệu') {
  if (!file) return { valid: false, message: `Vui lòng chọn file ${tenBieuMau}.` }
  if (file.size <= 0) return { valid: false, message: 'Tệp tin tải lên rỗng.' }
  if (file.size > MAX_UPLOAD_SIZE) return { valid: false, message: 'Dung lượng tối đa là 20MB cho mỗi file.' }

  const ext = getFileExtension(file.name)
  const rule = ALLOWED_HO_SO_TYPES[ext]
  if (!rule) return { valid: false, message: 'Chỉ hỗ trợ file PDF, DOCX hoặc XLSX.' }

  if (file.type && !rule.mimeTypes.includes(file.type)) {
    return { valid: false, message: `File ${rule.label} có MIME type không hợp lệ.` }
  }

  const header = new Uint8Array(await file.slice(0, 8).arrayBuffer())
  const hasValidSignature = rule.signatures.some(signature =>
    signature.every((byte, index) => header[index] === byte)
  )
  if (!hasValidSignature) {
    return { valid: false, message: `Tệp tin bị sai chữ ký định dạng thực tế. Vui lòng chọn đúng file ${rule.label}.` }
  }
  return { valid: true }
}

// Minh chứng nghiệm thu (GĐ 1.7): thêm ảnh JPG/PNG theo whitelist NFR §6
const ALLOWED_EVIDENCE_TYPES = {
  ...ALLOWED_HO_SO_TYPES,
  jpg: { label: 'JPG', mimeTypes: ['image/jpeg'], signatures: [[0xff, 0xd8, 0xff]] },
  jpeg: { label: 'JPG', mimeTypes: ['image/jpeg'], signatures: [[0xff, 0xd8, 0xff]] },
  png: { label: 'PNG', mimeTypes: ['image/png'], signatures: [[0x89, 0x50, 0x4e, 0x47]] },
}

/** Báo cáo kết quả: PDF/DOCX. Minh chứng: PDF/DOCX/XLSX/JPG/PNG. Tối đa 20MB, kiểm chữ ký định dạng. */
export async function validateResultFile(file, { evidence = false } = {}) {
  const types = evidence ? ALLOWED_EVIDENCE_TYPES : ALLOWED_DOCUMENT_TYPES
  if (!file) return { valid: false, message: 'Vui lòng chọn file.' }
  if (file.size <= 0) return { valid: false, message: `Tệp ${file.name} rỗng.` }
  if (file.size > MAX_UPLOAD_SIZE) return { valid: false, message: `Tệp ${file.name} vượt quá 20MB.` }
  const rule = types[getFileExtension(file.name)]
  if (!rule) {
    return { valid: false, message: evidence
      ? `Tệp ${file.name}: chỉ hỗ trợ PDF, DOCX, XLSX, JPG, PNG.`
      : 'Báo cáo kết quả phải là file PDF hoặc DOCX.' }
  }
  const header = new Uint8Array(await file.slice(0, 8).arrayBuffer())
  const ok = rule.signatures.some(sig => sig.every((byte, i) => header[i] === byte))
  if (!ok) return { valid: false, message: `Tệp ${file.name} sai định dạng thực tế (${rule.label}).` }
  return { valid: true }
}
