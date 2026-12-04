import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { giahanApi } from '@/api/giahan'
import { apiErrorMessage } from '@/utils/apiError'

export const useGiaHanStore = defineStore('gia-han', () => {
  const list          = ref([])
  const loading       = ref(false)
  const actionLoading = ref({})
  const error         = ref(null)

  const havePending = computed(() => list.value.some(e => e.status === 'PENDING'))

  async function layDanhSach(topicId) {
    loading.value = true; error.value = null
    try {
      const res = await giahanApi.list(topicId)
      list.value = Array.isArray(res.data) ? res.data : []
    } catch (e) {
      error.value = apiErrorMessage(e, 'Không thể tải danh sách gia hạn.')
    } finally { loading.value = false }
  }

  async function taoDeNghi(topicId, payload) {
    actionLoading.value = { ...actionLoading.value, create: true }
    try {
      const res = await giahanApi.create(topicId, payload)
      list.value.unshift(res.data)
      return { ok: true, data: res.data }
    } catch (e) {
      return { ok: false, message: apiErrorMessage(e, 'Lỗi tạo đề nghị gia hạn.') }
    } finally { actionLoading.value = { ...actionLoading.value, create: false } }
  }

  async function duyetDeNghi(extId, payload) {
    actionLoading.value = { ...actionLoading.value, [extId]: true }
    try {
      const res = await giahanApi.review(extId, payload)
      const idx = list.value.findIndex(e => String(e.id) === String(extId))
      if (idx !== -1) list.value[idx] = res.data
      return { ok: true, data: res.data }
    } catch (e) {
      return { ok: false, message: apiErrorMessage(e, 'Lỗi duyệt gia hạn.') }
    } finally { actionLoading.value = { ...actionLoading.value, [extId]: false } }
  }

  function reset() {
    list.value = []; loading.value = false; actionLoading.value = {}; error.value = null
  }

  return { list, loading, actionLoading, error, havePending, layDanhSach, taoDeNghi, duyetDeNghi, reset }
})
