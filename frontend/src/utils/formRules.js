/**
 * Kiểm tra dữ liệu form trước khi gửi — khớp ràng buộc của backend (DTO + service) và đặc tả.
 * Chỉ để báo lỗi sớm cho người dùng; backend vẫn kiểm lại. Quyền thao tác (nút nào hiện) KHÔNG
 * quyết định ở đây mà lấy từ GET /de-tai/{id}/can-actions (dẫn xuất từ máy trạng thái phía server).
 *
 * Mỗi hàm trả về '' nếu hợp lệ, ngược lại là thông báo lỗi tiếng Việt.
 */

/** Quyết định xét duyệt kết quả phản biện mà backend chấp nhận (GĐ 1.5). */
export const REVIEW_DECISIONS = Object.freeze(['CHAP_NHAN', 'YEU_CAU_SUA', 'TU_CHOI'])

/** Mặc định tỷ lệ tạm ứng khi soạn hợp đồng (max_advance_rate, BR-05). */
export const DEFAULT_ADVANCE_RATE = 0.7

export function todayIso() {
  const d = new Date()
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

function isoDate(value) {
  return value ? String(value).slice(0, 10) : ''
}

function blank(value) {
  return String(value ?? '').trim() === ''
}

/** F-NK-03: yêu cầu bổ sung hồ sơ — nội dung + hạn phản hồi (không trong quá khứ). */
export function validateYeuCauBoSung({ noiDung, deadlinePhanHoi } = {}) {
  if (blank(noiDung)) return 'Vui lòng nhập nội dung yêu cầu bổ sung.'
  if (!deadlinePhanHoi) return 'Vui lòng chọn hạn phản hồi.'
  if (isoDate(deadlinePhanHoi) < todayIso()) return 'Hạn phản hồi không được ở quá khứ.'
  return ''
}

/** F-NK-04: từ chối hồ sơ — bắt buộc lý do. */
export function validateTuChoiHoSo({ lyDo } = {}) {
  return blank(lyDo) ? 'Vui lòng nhập lý do từ chối.' : ''
}

/** GĐ 1.4: lập tổ phản biện — ít nhất 1 thành viên (BR-07) và hạn nộp từ hôm nay. */
export function validateLapToPhanBien({ thanhVienIds, deadlineNop } = {}) {
  if (!Array.isArray(thanhVienIds) || thanhVienIds.length === 0) return 'Cần chọn ít nhất 1 thành viên phản biện.'
  if (!deadlineNop) return 'Vui lòng chọn hạn nộp kết quả phản biện.'
  if (isoDate(deadlineNop) < todayIso()) return 'Hạn nộp phản biện không được ở quá khứ.'
  return ''
}

/** GĐ 1.5: thành viên tổ PB nộp kết quả — kết quả + nhận xét. */
export function validatePbKetQua({ ketQua, nhanXet } = {}) {
  if (blank(ketQua)) return 'Vui lòng chọn kết quả phản biện.'
  if (blank(nhanXet)) return 'Vui lòng nhập nhận xét.'
  return ''
}

/** GĐ 1.5: NCKH xét duyệt kết quả phản biện. */
export function validateXetDuyetPB({ quyetDinh, noiDungYeuCauSua, deadlineNopLai, ghiChu } = {}) {
  if (!REVIEW_DECISIONS.includes(quyetDinh)) return 'Vui lòng chọn quyết định.'
  if (quyetDinh === 'YEU_CAU_SUA') {
    if (blank(noiDungYeuCauSua)) return 'Vui lòng nhập nội dung yêu cầu chỉnh sửa.'
    if (!deadlineNopLai) return 'Vui lòng chọn hạn nộp lại thuyết minh.'
    if (isoDate(deadlineNopLai) < todayIso()) return 'Hạn nộp lại không được ở quá khứ.'
  }
  if (quyetDinh === 'TU_CHOI' && blank(ghiChu)) return 'Vui lòng nhập lý do từ chối.'
  return ''
}

/** GĐ 1.6: soạn / sửa dự thảo hợp đồng. Tỷ lệ tạm ứng không bắt buộc, trong khoảng 0–1. */
export function validateSoanHopDong({ kinhPhi, ngayBatDau, ngayKetThuc, tyLeTamUng } = {}) {
  if (!(Number(kinhPhi) > 0)) return 'Kinh phí hợp đồng phải lớn hơn 0.'
  if (!ngayBatDau || !ngayKetThuc) return 'Vui lòng nhập ngày bắt đầu và ngày kết thúc.'
  if (isoDate(ngayKetThuc) < isoDate(ngayBatDau)) return 'Ngày kết thúc không được trước ngày bắt đầu.'
  if (tyLeTamUng !== null && tyLeTamUng !== undefined && tyLeTamUng !== '') {
    const rate = Number(tyLeTamUng)
    if (!Number.isFinite(rate) || rate < 0 || rate > 1) return 'Tỷ lệ tạm ứng phải từ 0 đến 100%.'
  }
  return ''
}

/** GĐ 1.6: ký hợp đồng — bản scan PDF + ngày ký không ở tương lai. */
export function validateKyHopDong({ fileScan, ngayKy } = {}) {
  if (!fileScan) return 'Vui lòng tải lên bản scan hợp đồng đã ký (PDF).'
  if (fileScan.name && !/\.pdf$/i.test(fileScan.name)) return 'Bản scan hợp đồng phải là tệp PDF.'
  if (!ngayKy) return 'Vui lòng nhập ngày ký hợp đồng.'
  if (isoDate(ngayKy) > todayIso()) return 'Ngày ký không được ở tương lai.'
  return ''
}

/** Lý do bắt buộc (treo, huỷ, thu hồi, rút đề tài, từ chối tạm ứng/gia hạn...). */
export function validateLyDo(lyDo, label = 'lý do') {
  return blank(lyDo) ? `Vui lòng nhập ${label}.` : ''
}
