/**
 * Hộp xác nhận dùng chung (thay window.confirm): giao diện đồng bộ, có tiêu đề/nút rõ nghĩa.
 * Một trạng thái toàn cục, hiển thị bởi <ConfirmDialog /> gắn ở App.vue.
 *
 *   const { confirm } = useConfirm()
 *   if (!(await confirm({ message: 'Xoá quy định này?', confirmLabel: 'Xoá', danger: true }))) return
 */
import { ref } from 'vue'

const state = ref(null) // { title, message, confirmLabel, cancelLabel, danger, resolve }

function settle(result) {
  const current = state.value
  state.value = null
  current?.resolve(result)
}

export function useConfirm() {
  function confirm({ title = 'Xác nhận', message = '', confirmLabel = 'Xác nhận', cancelLabel = 'Huỷ', danger = false } = {}) {
    if (state.value) settle(false) // chỉ một hộp tại một thời điểm
    return new Promise(resolve => {
      state.value = { title, message, confirmLabel, cancelLabel, danger, resolve }
    })
  }
  return { confirm, state, accept: () => settle(true), cancel: () => settle(false) }
}
