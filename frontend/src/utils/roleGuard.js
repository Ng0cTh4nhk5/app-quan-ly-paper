/**
 * roleGuard.js — kiểm tra role cho router và UI.
 *
 * `required` có thể là 1 mã role ('ADMIN') hoặc mảng (['ADMIN', 'NCKH']).
 * Không yêu cầu role (null/undefined) → luôn cho qua.
 */
export function hasRequiredRole(required, role) {
  if (required == null) return true
  if (!role) return false
  return [].concat(required).includes(role)
}

/** Role được ghi (upload biểu mẫu, sửa tham số hệ thống) — khớp @PreAuthorize("hasRole('ADMIN')") ở backend. */
export const CONFIG_WRITE_ROLES = ['ADMIN']

/** Role được vào khu vực cấu hình /admin/* — khớp hasAnyRole('ADMIN','NCKH') ở backend. */
export const CONFIG_AREA_ROLES = ['ADMIN', 'NCKH']
