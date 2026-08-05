/**
 * actionGuards.js — Guards hiển thị action trên FE.
 *
 * Nguyên tắc (từ 00-dev-guide.md section 6):
 *   - Mọi nút action phải pass 2 lớp: role VÀ status.
 *   - Không im lặng ẩn nút — giải thích ngắn tại sao bị khóa.
 *   - Guard tập trung ở đây, KHÔNG rải trong component.
 */

export const TERMINAL_STATUSES = [
  'HOAN_TAT', 'DA_HUY', 'DA_RUT', 'BI_TREO', 'BI_THU_HOI', 'KHONG_NGHIEM_THU',
]

// ─── 1A: Tạm ứng ─────────────────────────────────────────────────────────────

/**
 * GV tạo đề nghị tạm ứng.
 * Trả về { allowed: boolean, reason: string | null }
 */
export function canCreateAdvance(topic, existingAdvances, actor) {
  if (!topic) return { allowed: false, reason: 'Không tải được thông tin đề tài.' }
  if (actor?.role !== 'GIANG_VIEN') return { allowed: false, reason: null }

  if (topic.trangThai !== 'DANG_THUC_HIEN') {
    return { allowed: false, reason: 'Chỉ tạm ứng được khi đề tài đang thực hiện.' }
  }
  if (topic.chuNhiemId && actor?.id && String(topic.chuNhiemId) !== String(actor.id)) {
    return { allowed: false, reason: null } // ẩn nút nếu không phải chủ nhiệm
  }
  const hasPending = existingAdvances?.some(a => a.status === 'CHO_DUYET')
  if (hasPending) {
    return { allowed: false, reason: 'Đang có đề nghị tạm ứng chờ Kế toán duyệt.' }
  }
  return { allowed: true, reason: null }
}

// ─── 1B: Gia hạn ─────────────────────────────────────────────────────────────

/**
 * GV tạo đề nghị gia hạn.
 */
export function canCreateExtension(topic, existingExtensions, actor) {
  if (!topic) return { allowed: false, reason: 'Không tải được thông tin đề tài.' }
  if (actor?.role !== 'GIANG_VIEN') return { allowed: false, reason: null }

  if (topic.trangThai !== 'DANG_THUC_HIEN') {
    return { allowed: false, reason: 'Chỉ gia hạn được khi đề tài đang thực hiện.' }
  }
  if (topic.chuNhiemId && actor?.id && String(topic.chuNhiemId) !== String(actor.id)) {
    return { allowed: false, reason: null }
  }
  const hasPending = existingExtensions?.some(e => e.status === 'PENDING')
  if (hasPending) {
    return { allowed: false, reason: 'Đang có yêu cầu gia hạn chờ P.NCKH duyệt.' }
  }
  return { allowed: true, reason: null }
}

// ─── 1C: Nộp báo cáo ─────────────────────────────────────────────────────────

export function canSubmitReport(topic, actor) {
  if (!topic) return { allowed: false, reason: null }
  if (actor?.role !== 'GIANG_VIEN') return { allowed: false, reason: null }
  if (topic.trangThai !== 'DANG_THUC_HIEN') {
    return { allowed: false, reason: 'Chỉ nộp báo cáo được khi đề tài đang thực hiện.' }
  }
  if (topic.chuNhiemId && actor?.id && String(topic.chuNhiemId) !== String(actor.id)) {
    return { allowed: false, reason: null }
  }
  return { allowed: true, reason: null }
}

// ─── 1D: Rút đề tài ──────────────────────────────────────────────────────────

export function canWithdraw(topic, actor) {
  if (!topic) return { allowed: false, reason: null }
  if (actor?.role !== 'GIANG_VIEN') return { allowed: false, reason: null }
  if (TERMINAL_STATUSES.includes(topic.trangThai)) {
    return { allowed: false, reason: 'Không thể rút đề tài ở trạng thái hiện tại.' }
  }
  if (topic.chuNhiemId && actor?.id && String(topic.chuNhiemId) !== String(actor.id)) {
    return { allowed: false, reason: null }
  }
  return { allowed: true, reason: null }
}

// ─── 1E: Điều chỉnh dự toán ──────────────────────────────────────────────────

export function canCreateAdjustment(topic, existingAdjustments, actor) {
  if (!topic) return { allowed: false, reason: null }
  if (actor?.role !== 'GIANG_VIEN') return { allowed: false, reason: null }

  if (topic.trangThai !== 'DANG_THUC_HIEN') {
    return { allowed: false, reason: 'Chỉ điều chỉnh dự toán được khi đề tài đang thực hiện.' }
  }
  if (topic.chuNhiemId && actor?.id && String(topic.chuNhiemId) !== String(actor.id)) {
    return { allowed: false, reason: null }
  }
  const hasPending = existingAdjustments?.some(a => a.status === 'PENDING')
  if (hasPending) {
    return { allowed: false, reason: 'Đang có yêu cầu điều chỉnh chờ P.NCKH duyệt.' }
  }
  return { allowed: true, reason: null }
}
