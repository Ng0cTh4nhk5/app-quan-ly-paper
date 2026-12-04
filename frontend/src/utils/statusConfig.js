/**
 * Nguồn duy nhất cho nhãn + màu của mọi mã trạng thái hiển thị trên giao diện
 * (trạng thái đề tài theo state-machine.md §2, và trạng thái các yêu cầu tạm ứng/gia hạn/dự toán/rút).
 * Màu dùng lớp badge-* trong style.css (token thiết kế), không mã hex cứng.
 */

const T = (label, tone) => Object.freeze({ label, tone })

export const STATUS = Object.freeze({
  // ── Đề tài ──────────────────────────────────────────────────────────────
  DRAFT: T('Bản nháp', 'secondary'),
  CHO_PNCKH_XEM_XET: T('Chờ P.NCKH xem xét', 'info'),
  DANG_XEM_XET_BOI_PNCKH: T('P.NCKH đang xem xét', 'info'),
  CHO_BO_SUNG_HO_SO: T('Chờ bổ sung hồ sơ', 'warning'),
  DANG_PHAN_BIEN: T('Đang phản biện', 'info'),
  CHO_CHINH_SUA_THUYET_MINH: T('Chờ sửa thuyết minh', 'warning'),
  DANG_LAP_HOP_DONG: T('Đang lập hợp đồng', 'info'),
  DANG_THUC_HIEN: T('Đang thực hiện', 'success'),
  CHO_NGHIEM_THU: T('Chờ nghiệm thu', 'info'),
  CHO_CHINH_SUA_SAU_NGHIEM_THU: T('Chờ sửa sau nghiệm thu', 'warning'),
  CHO_QUYET_TOAN: T('Chờ quyết toán', 'warning'),
  DANG_QUYET_TOAN: T('Đang quyết toán', 'warning'),
  CHO_HOAN_TRA_TAM_UNG: T('Chờ hoàn trả tạm ứng', 'warning'),
  HOAN_TAT: T('Hoàn tất', 'success'),
  BI_TREO: T('Bị treo', 'danger'),
  BI_TU_CHOI: T('Bị từ chối', 'danger'),
  DA_HUY: T('Đã huỷ', 'danger'),
  DA_RUT: T('Đã rút', 'secondary'),
  KHONG_NGHIEM_THU: T('Không nghiệm thu', 'danger'),
  BI_THU_HOI: T('Bị thu hồi', 'danger'),

  // ── Tạm ứng ─────────────────────────────────────────────────────────────
  CHO_DUYET: T('Chờ duyệt', 'warning'),
  DA_GIAI_NGAN: T('Đã giải ngân', 'success'),

  // ── Gia hạn / điều chỉnh dự toán / rút đề tài ──────────────────────────
  PENDING: T('Chờ duyệt', 'warning'),
  APPROVED: T('Đã duyệt', 'success'),
  REJECTED: T('Từ chối', 'danger'),
  WITHDRAWN: T('Đã rút yêu cầu', 'secondary'),

  // ── Hợp đồng (hop_dong.trang_thai_hop_dong) ─────────────────────────────
  CHO_PHAN_HOI: T('Chờ GV phản hồi', 'info'),
  YEU_CAU_SUA: T('GV yêu cầu sửa', 'warning'),
  CHO_KY: T('Chờ ký', 'info'),
  DA_KY: T('Đã ký', 'success'),
})

/** Trạng thái kết thúc của đề tài (không còn thao tác nghiệp vụ). */
export const TERMINAL_TOPIC_STATES = Object.freeze(['HOAN_TAT', 'BI_TREO', 'BI_TU_CHOI', 'DA_HUY', 'DA_RUT',
  'KHONG_NGHIEM_THU', 'BI_THU_HOI'])

export function statusLabel(code) {
  return STATUS[code]?.label ?? code ?? '—'
}

export function statusBadgeClass(code) {
  return `badge-${STATUS[code]?.tone ?? 'secondary'}`
}

export function formatVND(amount) {
  if (amount == null || amount === '') return '—'
  return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(Number(amount))
}

export function formatDateTime(iso) {
  if (!iso) return '—'
  return new Intl.DateTimeFormat('vi-VN', {
    day: '2-digit', month: '2-digit', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  }).format(new Date(iso))
}

export function formatDate(iso) {
  if (!iso) return '—'
  return new Intl.DateTimeFormat('vi-VN', {
    day: '2-digit', month: '2-digit', year: 'numeric',
  }).format(new Date(iso))
}

/** Nhãn hành động trong lịch sử xử lý (audit_log.hanh_dong). Mã lạ hiển thị dạng "Tao de tai" từ mã gốc. */
export const AUDIT_ACTION = Object.freeze({
  TAO_DE_TAI: 'Tạo đề tài', CAP_NHAT_DE_TAI: 'Cập nhật đề tài', GUI_HO_SO: 'Gửi hồ sơ',
  THEM_PHAN_BIEN_DE_XUAT: 'Thêm phản biện đề xuất', XOA_PHAN_BIEN_DE_XUAT: 'Xoá phản biện đề xuất',
  TIEP_NHAN_HO_SO: 'P.NCKH tiếp nhận hồ sơ', YEU_CAU_BO_SUNG: 'Yêu cầu bổ sung hồ sơ',
  BO_SUNG_HO_SO: 'Bổ sung hồ sơ', NOP_BO_SUNG: 'Nộp bổ sung hồ sơ', TU_CHOI_HO_SO: 'Từ chối hồ sơ',
  LAP_TO_PHAN_BIEN: 'Lập tổ phản biện', NOP_KET_QUA_PHAN_BIEN: 'Thành viên PB nộp kết quả',
  YEU_CAU_SUA_THUYET_MINH: 'Yêu cầu sửa thuyết minh', YEU_CAU_SUA: 'Yêu cầu sửa thuyết minh',
  NOP_LAI_THUYET_MINH: 'Nộp lại thuyết minh', TU_CHOI_SAU_PHAN_BIEN: 'Từ chối sau phản biện',
  CHAP_THUAN_PHAN_BIEN: 'Chấp nhận kết quả phản biện',
  SOAN_HOP_DONG: 'Soạn dự thảo hợp đồng', GV_PHAN_HOI_HOP_DONG: 'GV yêu cầu sửa hợp đồng',
  GV_DONG_Y_HOP_DONG: 'GV đồng ý hợp đồng', KY_HOP_DONG: 'Ký hợp đồng',
  TAO_TAM_UNG: 'Đề nghị tạm ứng', DUYET_TAM_UNG: 'Duyệt tạm ứng', TU_CHOI_TAM_UNG: 'Từ chối tạm ứng',
  TAO_GIA_HAN: 'Đề nghị gia hạn', DUYET_GIA_HAN: 'Duyệt gia hạn', TU_CHOI_GIA_HAN: 'Từ chối gia hạn',
  GIA_HAN_HANG_LOAT: 'Gia hạn hàng loạt',
  TAO_DIEU_CHINH_DU_TOAN: 'Đề nghị điều chỉnh dự toán', DUYET_DIEU_CHINH_DU_TOAN: 'Duyệt điều chỉnh dự toán',
  TU_CHOI_DIEU_CHINH_DU_TOAN: 'Từ chối điều chỉnh dự toán', RUT_DIEU_CHINH_DU_TOAN: 'Rút đề nghị điều chỉnh dự toán',
  NOP_BAO_CAO: 'Nộp báo cáo kết quả', XAC_NHAN_DU_DIEU_KIEN_NT: 'Xác nhận đủ điều kiện nghiệm thu',
  YEU_CAU_BO_SUNG_HO_SO_NT: 'Yêu cầu bổ sung hồ sơ nghiệm thu',
  YEU_CAU_RUT: 'Yêu cầu rút đề tài', XAC_NHAN_RUT: 'Xác nhận rút đề tài',
  XAC_NHAN_RUT_CO_TAM_UNG: 'Xác nhận rút đề tài (chờ hoàn trả tạm ứng)', TU_CHOI_YEU_CAU_RUT: 'Từ chối yêu cầu rút',
  NCKH_TREO_DE_TAI: 'P.NCKH treo đề tài', AUTO_TREO: 'Hệ thống treo đề tài (quá hạn)',
  HUY_DE_TAI: 'Huỷ đề tài', HUY_DE_TAI_CO_TAM_UNG: 'Huỷ đề tài (chờ hoàn trả tạm ứng)',
  THU_HOI_VI_PHAM: 'Thu hồi đề tài (vi phạm)',
  // Audit cấp hệ thống (quản trị)
  TAO_KY_NCKH: 'Tạo kỳ NCKH', MO_KY_NCKH: 'Mở kỳ NCKH', DONG_KY_NCKH: 'Đóng kỳ NCKH',
  TAO_CHUONG_TRINH: 'Tạo chương trình', CAP_NHAT_CHUONG_TRINH: 'Cập nhật chương trình',
  XOA_CHUONG_TRINH: 'Xoá chương trình', UPLOAD_TEMPLATE: 'Tải lên biểu mẫu',
  TAO_QUY_DINH_HO_SO: 'Thêm quy định hồ sơ', XOA_QUY_DINH_HO_SO: 'Xoá quy định hồ sơ',
  CAP_NHAT_CAU_HINH: 'Cập nhật cấu hình',
})

/** Kết quả của từng thành viên tổ phản biện (F-PB-02). */
export const PB_RESULT = Object.freeze({
  CHUA_NOP: 'Chưa nộp', CHAP_NHAN: 'Chấp nhận', CAN_SUA: 'Cần sửa', TU_CHOI: 'Từ chối',
})

export function auditActionLabel(code) {
  if (!code) return '—'
  if (AUDIT_ACTION[code]) return AUDIT_ACTION[code]
  const text = code.toLowerCase().replace(/_/g, ' ')
  return text.charAt(0).toUpperCase() + text.slice(1)
}

// Khoá metadata audit → nhãn ('' = chỉ hiện giá trị). Khoá *Id/*Ids là tham chiếu kỹ thuật, không hiển thị.
const AUDIT_META_LABEL = {
  ghiChu: '', noiDung: '', hoTen: '', lyDo: 'Lý do', ketQua: 'Kết quả', suaDoi: 'Sửa đổi',
  dotThu: 'Đợt', soTien: 'Số tiền', kinhPhi: 'Kinh phí', soNgay: 'Số ngày', hanCu: 'Hạn cũ', ngayKy: 'Ngày ký',
  phienBanGoc: 'Dựa trên phiên bản', phienBanMoi: 'Phiên bản mới',
}
const AUDIT_META_MONEY = new Set(['soTien', 'kinhPhi'])

/** Ghi chú audit có thể là JSON metadata — hiển thị giá trị có nhãn, không hiện chuỗi JSON thô hay id kỹ thuật. */
export function auditNote(ghiChu) {
  if (!ghiChu) return ''
  const text = String(ghiChu).trim()
  if (!text.startsWith('{')) return text
  let obj
  try {
    obj = JSON.parse(text)
  } catch {
    return text // không phải JSON hợp lệ → hiển thị nguyên văn
  }
  return Object.entries(obj)
    .filter(([k, v]) => !/Ids?$/.test(k) && v !== null && v !== '' && typeof v !== 'object')
    .map(([k, v]) => {
      const value = AUDIT_META_MONEY.has(k) ? formatVND(v)
        : k === 'ketQua' && PB_RESULT[v] ? PB_RESULT[v]
        : (STATUS[v]?.label ?? String(v))
      const label = AUDIT_META_LABEL[k] ?? ''
      return label ? `${label}: ${value}` : value
    })
    .join(' · ')
}

/** Trạng thái kỳ NCKH (admin GĐ 0.2) — nhãn + lớp badge dùng chung. */
export const CYCLE_STATUS = Object.freeze({
  CHUAN_BI:    { label: 'Chuẩn bị',    badge: 'badge-secondary' },
  DANG_MO:     { label: 'Đang mở',     badge: 'badge-success' },
  DA_DONG:     { label: 'Đã đóng',     badge: 'badge-warning' },
  DA_KET_THUC: { label: 'Đã kết thúc', badge: 'badge-secondary' },
})

export function cycleStatusLabel(code) {
  return CYCLE_STATUS[code]?.label ?? code ?? ''
}

export function cycleStatusBadgeClass(code) {
  return CYCLE_STATUS[code]?.badge ?? 'badge-secondary'
}
