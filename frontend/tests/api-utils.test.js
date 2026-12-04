import test from 'node:test'
import assert from 'node:assert/strict'
import { apiErrorMessage, toPage } from '../src/utils/apiError.js'
import { validateThuyetMinhFile, validateHoSoFile, validateResultFile } from '../src/utils/uploadValidation.js'

test('apiErrorMessage: ưu tiên message của backend, rồi danh sách lỗi validate, rồi fallback', () => {
  assert.equal(apiErrorMessage({ response: { data: { message: 'Đề tài không ở trạng thái Draft.' } } }, 'x'),
    'Đề tài không ở trạng thái Draft.')
  assert.equal(apiErrorMessage({ response: { data: { errors: [{ message: 'A' }, 'B'] } } }, 'x'), 'A; B')
  assert.equal(apiErrorMessage({ response: { status: 500, data: '' } }, 'Lỗi chung'), 'Lỗi chung')
  assert.match(apiErrorMessage({ message: 'Network Error' }, 'x'), /Không kết nối được máy chủ/)
  assert.equal(apiErrorMessage(undefined, 'fb'), 'fb')
})

test('toPage: chuẩn hoá PageDeTaiResponse và mảng trần', () => {
  assert.deepEqual(toPage({ content: [{ id: 1 }], totalElements: 41, totalPages: 3, page: 2 }),
    { content: [{ id: 1 }], totalElements: 41, totalPages: 3, page: 2 })
  assert.deepEqual(toPage([{ id: 1 }, { id: 2 }]), { content: [{ id: 1 }, { id: 2 }], totalElements: 2, totalPages: 1, page: 0 })
  assert.deepEqual(toPage(null), { content: [], totalElements: 0, totalPages: 1, page: 0 })
})

const PDF = [0x25, 0x50, 0x44, 0x46, 0x2d, 0x31, 0x2e, 0x37]
const ZIP = [0x50, 0x4b, 0x03, 0x04, 0, 0, 0, 0]
const PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]
const file = (name, bytes, type = '') => new File([new Uint8Array(bytes)], name, { type })

test('thuyết minh: chỉ PDF/DOCX, kiểm chữ ký thật của tệp', async () => {
  assert.equal((await validateThuyetMinhFile(file('tm.pdf', PDF, 'application/pdf'))).valid, true)
  assert.equal((await validateThuyetMinhFile(file('tm.docx', ZIP))).valid, true)
  assert.equal((await validateThuyetMinhFile(file('tm.pdf', ZIP))).valid, false, 'đổi đuôi .pdf cho tệp zip')
  assert.equal((await validateThuyetMinhFile(file('tm.xlsx', ZIP))).valid, false)
  assert.equal((await validateThuyetMinhFile(file('tm.pdf', []))).valid, false, 'tệp rỗng')
  assert.equal((await validateThuyetMinhFile(null)).valid, false)
})

test('hồ sơ theo biểu mẫu: nhận thêm XLSX', async () => {
  assert.equal((await validateHoSoFile(file('du-toan.xlsx', ZIP))).valid, true)
  assert.equal((await validateHoSoFile(file('anh.png', PNG))).valid, false)
})

test('báo cáo kết quả: minh chứng được nhận ảnh, báo cáo chính thì không', async () => {
  assert.equal((await validateResultFile(file('anh.png', PNG), { evidence: true })).valid, true)
  assert.equal((await validateResultFile(file('anh.png', PNG))).valid, false)
  assert.equal((await validateResultFile(file('bao-cao.pdf', PDF))).valid, true)
})
