import test from 'node:test'
import assert from 'node:assert/strict'
import {
  REVIEW_DECISIONS, todayIso, validateYeuCauBoSung, validateTuChoiHoSo, validateLapToPhanBien,
  validatePbKetQua, validateXetDuyetPB, validateSoanHopDong, validateKyHopDong, validateLyDo,
} from '../src/utils/formRules.js'

function addDays(n) {
  const d = new Date()
  d.setDate(d.getDate() + n)
  const pad = x => String(x).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

test('todayIso trả về yyyy-mm-dd theo giờ máy', () => {
  assert.match(todayIso(), /^\d{4}-\d{2}-\d{2}$/)
  assert.equal(todayIso(), addDays(0))
})

test('quyết định xét duyệt PB khớp enum backend (YEU_CAU_SUA, không phải CAN_SUA)', () => {
  assert.deepEqual([...REVIEW_DECISIONS], ['CHAP_NHAN', 'YEU_CAU_SUA', 'TU_CHOI'])
})

test('yêu cầu bổ sung: bắt buộc nội dung, hạn không ở quá khứ', () => {
  assert.notEqual(validateYeuCauBoSung({ noiDung: '  ', deadlinePhanHoi: addDays(3) }), '')
  assert.notEqual(validateYeuCauBoSung({ noiDung: 'Bổ sung CV', deadlinePhanHoi: '' }), '')
  assert.notEqual(validateYeuCauBoSung({ noiDung: 'Bổ sung CV', deadlinePhanHoi: addDays(-1) }), '')
  assert.equal(validateYeuCauBoSung({ noiDung: 'Bổ sung CV', deadlinePhanHoi: addDays(0) }), '')
  assert.equal(validateYeuCauBoSung({ noiDung: 'Bổ sung CV', deadlinePhanHoi: `${addDays(5)}T17:00` }), '')
})

test('từ chối hồ sơ và lý do chung: không chấp nhận chuỗi rỗng/khoảng trắng', () => {
  assert.notEqual(validateTuChoiHoSo({ lyDo: '   ' }), '')
  assert.equal(validateTuChoiHoSo({ lyDo: 'Sai lĩnh vực' }), '')
  assert.equal(validateLyDo('   ', 'lý do treo'), 'Vui lòng nhập lý do treo.')
  assert.equal(validateLyDo('Quá hạn'), '')
})

test('lập tổ phản biện: tối thiểu 1 thành viên (BR-07), có hạn nộp hợp lệ', () => {
  assert.notEqual(validateLapToPhanBien({ thanhVienIds: [], deadlineNop: addDays(7) }), '')
  assert.notEqual(validateLapToPhanBien({ thanhVienIds: [3], deadlineNop: addDays(-1) }), '')
  assert.equal(validateLapToPhanBien({ thanhVienIds: [3], deadlineNop: addDays(7) }), '')
})

test('PB nộp kết quả: cần kết quả và nhận xét', () => {
  assert.notEqual(validatePbKetQua({ ketQua: '', nhanXet: 'ok' }), '')
  assert.notEqual(validatePbKetQua({ ketQua: 'CHAP_NHAN', nhanXet: ' ' }), '')
  assert.equal(validatePbKetQua({ ketQua: 'CAN_SUA', nhanXet: 'Sửa mục 3' }), '')
})

test('xét duyệt PB: YEU_CAU_SUA cần nội dung + hạn nộp lại; TU_CHOI cần lý do', () => {
  assert.notEqual(validateXetDuyetPB({ quyetDinh: 'CAN_SUA' }), '')
  assert.equal(validateXetDuyetPB({ quyetDinh: 'CHAP_NHAN' }), '')
  assert.notEqual(validateXetDuyetPB({ quyetDinh: 'YEU_CAU_SUA', noiDungYeuCauSua: 'x' }), '')
  assert.notEqual(validateXetDuyetPB({ quyetDinh: 'YEU_CAU_SUA', noiDungYeuCauSua: 'x', deadlineNopLai: addDays(-2) }), '')
  assert.equal(validateXetDuyetPB({ quyetDinh: 'YEU_CAU_SUA', noiDungYeuCauSua: 'x', deadlineNopLai: addDays(7) }), '')
  assert.notEqual(validateXetDuyetPB({ quyetDinh: 'TU_CHOI', ghiChu: '' }), '')
  assert.equal(validateXetDuyetPB({ quyetDinh: 'TU_CHOI', ghiChu: 'Không khả thi' }), '')
})

test('soạn hợp đồng: kinh phí > 0, ngày kết thúc >= ngày bắt đầu, tỷ lệ tạm ứng 0–1 (không bắt buộc)', () => {
  const ok = { kinhPhi: 100000000, ngayBatDau: '2026-01-01', ngayKetThuc: '2026-12-31' }
  assert.equal(validateSoanHopDong(ok), '')
  assert.equal(validateSoanHopDong({ ...ok, tyLeTamUng: 0.7 }), '')
  assert.equal(validateSoanHopDong({ ...ok, tyLeTamUng: '' }), '')
  assert.notEqual(validateSoanHopDong({ ...ok, kinhPhi: 0 }), '')
  assert.notEqual(validateSoanHopDong({ ...ok, ngayKetThuc: '2025-12-31' }), '')
  assert.notEqual(validateSoanHopDong({ ...ok, tyLeTamUng: 1.2 }), '')
  assert.notEqual(validateSoanHopDong({ ...ok, tyLeTamUng: -0.1 }), '')
})

test('ký hợp đồng: bản scan PDF, ngày ký không ở tương lai', () => {
  const pdf = { name: 'hop-dong.PDF' }
  assert.notEqual(validateKyHopDong({ ngayKy: addDays(0) }), '')
  assert.notEqual(validateKyHopDong({ fileScan: { name: 'hd.docx' }, ngayKy: addDays(0) }), '')
  assert.notEqual(validateKyHopDong({ fileScan: pdf, ngayKy: addDays(1) }), '')
  assert.equal(validateKyHopDong({ fileScan: pdf, ngayKy: addDays(0) }), '')
})
