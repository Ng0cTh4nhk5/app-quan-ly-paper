import { defineStore } from 'pinia'
import { ref } from 'vue'
import { budgetApi } from '@/api/budget'
import { apiErrorMessage } from '@/utils/apiError'

export const useBudgetStore = defineStore('budget-adjustment', () => {
  const list          = ref([])
  const loading       = ref(false)
  const actionLoading = ref({})
  const error         = ref(null)

  async function layDanhSach(topicId) {
    loading.value = true; error.value = null
    try {
      const res = await budgetApi.listAdjustments(topicId)
      list.value = Array.isArray(res.data) ? res.data : []
    } catch (e) {
      error.value = apiErrorMessage(e, 'Không thể tải danh sách điều chỉnh dự toán.')
    } finally { loading.value = false }
  }

  async function taoDeNghi(topicId, payload) {
    actionLoading.value = { ...actionLoading.value, create: true }
    try {
      const res = await budgetApi.createAdjustment(topicId, payload)
      list.value.unshift(res.data)
      return { ok: true, data: res.data }
    } catch (e) {
      return { ok: false, message: apiErrorMessage(e, 'Không thể gửi yêu cầu điều chỉnh.') }
    } finally { actionLoading.value = { ...actionLoading.value, create: false } }
  }

  async function rutDeNghi(adjId) {
    actionLoading.value = { ...actionLoading.value, [adjId]: true }
    try {
      const res = await budgetApi.withdrawAdjustment(adjId)
      const idx = list.value.findIndex(a => String(a.id) === String(adjId))
      if (idx !== -1) list.value[idx] = res.data
      return { ok: true, data: res.data }
    } catch (e) {
      return { ok: false, message: apiErrorMessage(e, 'Không thể rút yêu cầu điều chỉnh.') }
    } finally { actionLoading.value = { ...actionLoading.value, [adjId]: false } }
  }

  function reset() {
    list.value = []; loading.value = false; actionLoading.value = {}; error.value = null
  }

  return { list, loading, actionLoading, error, layDanhSach, taoDeNghi, rutDeNghi, reset }
})
