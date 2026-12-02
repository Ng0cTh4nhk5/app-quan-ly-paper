/**
 * statusConfig.js — Chuẩn hóa badge config cho mọi status.
 *
 * Dùng CSS variable theo QLNCKH Design System (Skill: qlnckh-ui-design):
 *   - Semantic colors: oklch với L=0.96 bg, L=0.45 text, L=0.85 border
 *   - Only change Hue, keep L and C fixed
 *
 * Import trong component: import { getStatusConfig } from '@/utils/statusConfig'
 */

export const STATUS_CONFIG = {
  // ── Tạm ứng (1A) ──────────────────────────────────────────────────────────
  CHO_DUYET:      { label: 'Chờ duyệt',    bg: 'var(--color-warning-bg)',  text: 'var(--color-warning-text)',  border: 'var(--color-warning-border)' },
  DA_GIAI_NGAN:   { label: 'Đã giải ngân', bg: 'var(--color-success-bg)',  text: 'var(--color-success-text)',  border: 'var(--color-success-border)' },
  BI_TU_CHOI:     { label: 'Bị từ chối',   bg: 'var(--color-error-bg)',    text: 'var(--color-error-text)',    border: 'var(--color-error-border)'   },

  // ── Gia hạn / Điều chỉnh dự toán (1B, 1E) ─────────────────────────────────
  PENDING:        { label: 'Chờ duyệt',    bg: 'var(--color-warning-bg)',  text: 'var(--color-warning-text)',  border: 'var(--color-warning-border)' },
  APPROVED:       { label: 'Đã duyệt',     bg: 'var(--color-success-bg)',  text: 'var(--color-success-text)',  border: 'var(--color-success-border)' },
  REJECTED:       { label: 'Từ chối',      bg: 'var(--color-error-bg)',    text: 'var(--color-error-text)',    border: 'var(--color-error-border)'   },
  WITHDRAWN:      { label: 'Đã rút',       bg: 'var(--color-bg-surface, #F1F5F9)',  text: 'var(--color-text-muted)',    border: 'var(--color-border)'         },

  // ── Rút đề tài (1D) ───────────────────────────────────────────────────────
  // (PENDING, APPROVED, REJECTED đã cover)

  // ── Trạng thái đề tài (đã có trong StatusBadge.vue — để tham chiếu) ───────
  DANG_THUC_HIEN: { label: 'Đang thực hiện', bg: 'var(--color-info-bg)',   text: 'var(--color-info-text)',     border: 'var(--color-info-border)'    },
  CHO_NGHIEM_THU: { label: 'Chờ nghiệm thu', bg: 'var(--color-warning-bg)',text: 'var(--color-warning-text)',  border: 'var(--color-warning-border)' },
  HOAN_TAT:       { label: 'Hoàn tất',       bg: 'var(--color-success-bg)',text: 'var(--color-success-text)',  border: 'var(--color-success-border)' },
  CHO_CHINH_SUA_SAU_NGHIEM_THU: { label: 'Chờ sửa sau NT', bg: 'var(--color-warning-bg)', text: 'var(--color-warning-text)', border: 'var(--color-warning-border)' },
  CHO_QUYET_TOAN:       { label: 'Chờ quyết toán',       bg: 'var(--color-warning-bg)', text: 'var(--color-warning-text)', border: 'var(--color-warning-border)' },
  DANG_QUYET_TOAN:      { label: 'Đang quyết toán',      bg: 'var(--color-info-bg)',    text: 'var(--color-info-text)',    border: 'var(--color-info-border)'    },
  CHO_HOAN_TRA_TAM_UNG: { label: 'Chờ hoàn trả tạm ứng', bg: 'var(--color-warning-bg)', text: 'var(--color-warning-text)', border: 'var(--color-warning-border)' },
  KHONG_NGHIEM_THU:     { label: 'Không nghiệm thu',     bg: 'var(--color-error-bg)',   text: 'var(--color-error-text)',   border: 'var(--color-error-border)'   },
  BI_THU_HOI:           { label: 'Bị thu hồi',           bg: 'var(--color-error-bg)',   text: 'var(--color-error-text)',   border: 'var(--color-error-border)'   },
  DA_RUT:         { label: 'Đã rút',         bg: 'var(--color-bg-surface, #F1F5F9)', text: 'var(--color-text-muted)', border: 'var(--color-border)' },
}

/**
 * Lấy config cho 1 status.
 * Fallback về secondary nếu không tìm thấy.
 */
export function getStatusConfig(status) {
  return STATUS_CONFIG[status] ?? {
    label: status,
    bg:     'var(--color-bg-surface, #F1F5F9)',
    text:   'var(--color-text-muted)',
    border: 'var(--color-border)',
  }
}

/**
 * Format số tiền VNĐ theo chuẩn QLNCKH (Geist Mono font — áp dụng trong component).
 */
export function formatVND(amount) {
  if (amount == null) return '—'
  return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(amount)
}

/**
 * Format datetime theo chuẩn QLNCKH (Geist Mono font trong component).
 */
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
