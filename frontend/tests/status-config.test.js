import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import {
  STATUS, TERMINAL_TOPIC_STATES, statusLabel, statusBadgeClass, formatVND, formatDate,
} from '../src/utils/statusConfig.js'

const BACKEND = new URL('../../backend/src/main/java/com/rgms/', import.meta.url)

/** Đọc tên hằng của một enum Java (đủ cho enum đơn giản `A, B, C;` hoặc `A("x"), ...`). */
function javaEnumConstants(relPath) {
  const src = readFileSync(fileURLToPath(new URL(relPath, BACKEND)), 'utf8')
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/\/\/.*$/gm, '')
  const body = src.slice(src.indexOf('{', src.indexOf('enum ')) + 1)
  const constants = body.slice(0, body.search(/;|}/))
  return constants.split(',').map(s => s.trim().replace(/\(.*$/s, '').trim()).filter(Boolean)
}

test('mọi trạng thái đề tài của backend (TopicState) đều có nhãn tiếng Việt', () => {
  const states = javaEnumConstants('shared/enums/TopicState.java')
  assert.ok(states.length >= 15, `đọc được ${states.length} trạng thái`)
  for (const s of states) assert.ok(STATUS[s], `thiếu nhãn cho ${s}`)
})

test('mọi trạng thái yêu cầu tạm ứng/gia hạn/dự toán/rút của backend đều có nhãn', () => {
  for (const file of ['tamung/entity/AdvanceStatus.java', 'giahan/entity/ExtensionStatus.java',
    'budget/entity/AdjustmentStatus.java', 'detai/entity/WithdrawStatus.java']) {
    for (const s of javaEnumConstants(`modules/${file}`)) assert.ok(STATUS[s], `${file}: thiếu nhãn cho ${s}`)
  }
})

test('trạng thái kết thúc nằm trong TopicState và có BI_TU_CHOI', () => {
  const states = new Set(javaEnumConstants('shared/enums/TopicState.java'))
  for (const s of TERMINAL_TOPIC_STATES) assert.ok(states.has(s), `${s} không có trong TopicState`)
  assert.ok(TERMINAL_TOPIC_STATES.includes('BI_TU_CHOI'))
})

test('nhãn và lớp badge: mã lạ thì hiện nguyên mã + badge trung tính', () => {
  assert.equal(statusLabel('DANG_THUC_HIEN'), 'Đang thực hiện')
  assert.equal(statusBadgeClass('DANG_THUC_HIEN'), 'badge-success')
  assert.equal(statusLabel('KHONG_CO'), 'KHONG_CO')
  assert.equal(statusBadgeClass('KHONG_CO'), 'badge-secondary')
  assert.equal(statusLabel(null), '—')
  for (const { tone } of Object.values(STATUS)) {
    assert.ok(['secondary', 'info', 'success', 'warning', 'danger'].includes(tone), `tone lạ: ${tone}`)
  }
})

test('định dạng tiền/ngày: giá trị rỗng hiện —', () => {
  assert.equal(formatVND(null), '—')
  assert.equal(formatVND(''), '—')
  assert.match(formatVND(1500000), /1\.500\.000/)
  assert.equal(formatDate(null), '—')
  assert.equal(formatDate('2026-03-05'), '05/03/2026')
})

test('lịch sử xử lý: nhãn hành động + ghi chú JSON hiển thị giá trị, không hiện JSON thô', async () => {
  const { auditActionLabel, auditNote } = await import('../src/utils/statusConfig.js')
  assert.equal(auditActionLabel('GUI_HO_SO'), 'Gửi hồ sơ')
  assert.equal(auditActionLabel('MOT_MA_MOI'), 'Mot ma moi')
  assert.equal(auditNote('{"hoTen":"TS Lê Minh Quân"}'), 'TS Lê Minh Quân')
  assert.equal(auditNote('{"ketQua":"DANG_THUC_HIEN","soNgay":30}'), 'Kết quả: Đang thực hiện · Số ngày: 30')
  assert.equal(auditNote('{"ghiChu":"Đã bổ sung CV","taiLieuIds":[5],"feedbackId":3}'), 'Đã bổ sung CV')
  assert.match(auditNote('{"dotThu":1,"soTien":5000000,"tamUngId":9}'), /^Đợt: 1 · Số tiền: 5\.000\.000/)
  assert.equal(auditNote('Thiếu CV chủ nhiệm'), 'Thiếu CV chủ nhiệm')
  assert.equal(auditNote('{hỏng'), '{hỏng')
  assert.equal(auditNote(null), '')
})

/** Mọi mã audit backend có thể ghi: tham số đầu của TopicEvent + chuỗi hằng truyền vào AuditLogWriter. */
function backendAuditCodes() {
  const codes = new Set()
  const events = readFileSync(new URL('shared/enums/TopicEvent.java', BACKEND), 'utf8')
  for (const m of events.matchAll(/^\s+[A-Z_]+\(([^)]*)\)/gm)) {
    for (const s of m[1].matchAll(/"([A-Z_]+)"/g)) if (!['INFO', 'WARNING', 'CRITICAL'].includes(s[1])) codes.add(s[1])
  }
  const walk = dir => readdirSync(dir, { withFileTypes: true }).flatMap(e =>
    e.isDirectory() ? walk(new URL(e.name + '/', dir)) : e.name.endsWith('.java') ? [new URL(e.name, dir)] : [])
  for (const file of walk(BACKEND)) {
    const src = readFileSync(file, 'utf8')
    for (const m of src.matchAll(/\.(?:writeSystem|writeNoTransition|write)\(([^;]*?)"([A-Z][A-Z_]{3,})"/gs)) codes.add(m[2])
  }
  return codes
}

test('mọi mã audit backend ghi ra đều có nhãn tiếng Việt (lịch sử xử lý không hiện mã thô)', async () => {
  const { AUDIT_ACTION } = await import('../src/utils/statusConfig.js')
  const codes = backendAuditCodes()
  assert.ok(codes.size > 40, `chỉ tìm thấy ${codes.size} mã — regex hỏng?`)
  const missing = [...codes].filter(c => !AUDIT_ACTION[c]).sort()
  assert.deepEqual(missing, [])
})

test('ghi chú audit: kết quả phản biện hiện nhãn, không hiện mã', async () => {
  const { auditNote } = await import('../src/utils/statusConfig.js')
  assert.equal(auditNote('{"ketQua":"CHAP_NHAN"}'), 'Kết quả: Chấp nhận')
  assert.equal(auditNote('{"ketQua":"CAN_SUA"}'), 'Kết quả: Cần sửa')
})
