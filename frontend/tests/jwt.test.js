import test from 'node:test'
import assert from 'node:assert/strict'
import { b64ToUtf8 } from '../src/utils/jwt.js'

const toB64Url = (str) => Buffer.from(str, 'utf8').toString('base64url')

test('giải mã payload JWT base64url có dấu tiếng Việt, không padding', () => {
  for (const hoTen of ['Nguyễn Văn A', 'TS. Lê Minh Quân', 'Phòng NCKH ~?>>']) {
    const json = JSON.stringify({ sub: '7', hoTen })
    const enc = toB64Url(json)
    assert.ok(!enc.includes('='), 'base64url không có padding')
    assert.deepEqual(JSON.parse(b64ToUtf8(enc)), { sub: '7', hoTen })
  }
})

test('chuỗi có ký tự - và _ của base64url vẫn giải mã được', () => {
  const json = JSON.stringify({ x: 'ûÿþ>>>???' })
  const enc = toB64Url(json)
  assert.match(enc, /[-_]/)
  assert.equal(b64ToUtf8(enc), json)
})
