import test from 'node:test'
import assert from 'node:assert/strict'
import { useConfirm } from '../src/composables/useConfirm.js'

test('xác nhận: accept → true, cancel → false, đóng hộp sau khi trả lời', async () => {
  const { confirm, state, accept, cancel } = useConfirm()

  const p1 = confirm({ message: 'Xoá?', danger: true })
  assert.equal(state.value.message, 'Xoá?')
  assert.equal(state.value.danger, true)
  assert.equal(state.value.confirmLabel, 'Xác nhận')
  accept()
  assert.equal(await p1, true)
  assert.equal(state.value, null)

  const p2 = confirm({ message: 'Đóng kỳ?' })
  cancel()
  assert.equal(await p2, false)
})

test('mở hộp mới khi hộp cũ chưa trả lời → hộp cũ coi như huỷ', async () => {
  const { confirm, accept } = useConfirm()
  const first = confirm({ message: 'A' })
  const second = confirm({ message: 'B' })
  assert.equal(await first, false)
  accept()
  assert.equal(await second, true)
})
