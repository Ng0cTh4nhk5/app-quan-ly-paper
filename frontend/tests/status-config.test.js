import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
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
