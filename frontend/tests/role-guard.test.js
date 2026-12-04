import test from 'node:test'
import assert from 'node:assert/strict'
import { hasRequiredRole, CONFIG_AREA_ROLES, CONFIG_WRITE_ROLES } from '../src/utils/roleGuard.js'

test('route không yêu cầu role thì luôn cho qua', () => {
  assert.equal(hasRequiredRole(undefined, null), true)
})

test('role đơn: chỉ đúng role mới qua', () => {
  assert.equal(hasRequiredRole('GIANG_VIEN', 'GIANG_VIEN'), true)
  assert.equal(hasRequiredRole('GIANG_VIEN', 'NCKH'), false)
})

test('chưa đăng nhập (role null) bị chặn khi route yêu cầu role', () => {
  assert.equal(hasRequiredRole('ADMIN', null), false)
})

test('A7: NCKH và ADMIN vào được khu cấu hình, role khác thì không', () => {
  assert.equal(hasRequiredRole(CONFIG_AREA_ROLES, 'ADMIN'), true)
  assert.equal(hasRequiredRole(CONFIG_AREA_ROLES, 'NCKH'), true)
  assert.equal(hasRequiredRole(CONFIG_AREA_ROLES, 'GIANG_VIEN'), false)
  assert.equal(hasRequiredRole(CONFIG_AREA_ROLES, 'KE_TOAN'), false)
})

test('A7: chỉ ADMIN có quyền ghi biểu mẫu / tham số', () => {
  assert.equal(hasRequiredRole(CONFIG_WRITE_ROLES, 'ADMIN'), true)
  assert.equal(hasRequiredRole(CONFIG_WRITE_ROLES, 'NCKH'), false)
})
