/**
 * tamung.store.js — Pinia store cho module Tạm ứng kinh phí (1A).
 *
 * Pattern: Composition API (giống detai.store.js).
 * Luôn có đủ 3 state: data + loading + error.
 * actionLoading map để track từng action riêng.
 */
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { tamungApi } from '@/api/tamung'
import { apiErrorMessage } from '@/utils/apiError'

export const useTamUngStore = defineStore('tam-ung', () => {
  // ── State ─────────────────────────────────────────────────────────────────
  const list          = ref([])   // AdvanceResponse[]
  const loading       = ref(false)
  const actionLoading = ref({})   // { 'create': bool, [advanceId]: bool }
  const error         = ref(null)

  // ── Computed ──────────────────────────────────────────────────────────────

  /** Đang có đề nghị chờ duyệt không */
  const haveChoDuyet = computed(() =>
    list.value.some(a => a.status === 'CHO_DUYET')
  )

  /** Tổng đã giải ngân */
  const tongDaGiaiNgan = computed(() =>
    list.value
      .filter(a => a.status === 'DA_GIAI_NGAN')
      .reduce((sum, a) => sum + (a.amount ?? 0), 0)
  )

  // ── Actions ───────────────────────────────────────────────────────────────

  async function layDanhSach(topicId) {
    loading.value = true
    error.value = null
    try {
      const res = await tamungApi.list(topicId)
      list.value = Array.isArray(res.data) ? res.data : []
    } catch (e) {
      error.value = apiErrorMessage(e, 'Không thể tải danh sách tạm ứng.')
    } finally {
      loading.value = false
    }
  }

  async function taoDeNghi(topicId, payload) {
    actionLoading.value = { ...actionLoading.value, create: true }
    try {
      const res = await tamungApi.create(topicId, payload)
      list.value.unshift(res.data)
      return { ok: true, data: res.data }
    } catch (e) {
      return { ok: false, message: apiErrorMessage(e, 'Lỗi tạo đề nghị tạm ứng.') }
    } finally {
      actionLoading.value = { ...actionLoading.value, create: false }
    }
  }

  async function duyetDeNghi(advanceId, payload) {
    actionLoading.value = { ...actionLoading.value, [advanceId]: true }
    try {
      const res = await tamungApi.review(advanceId, payload)
      // Sync lại item đã duyệt trong list
      const idx = list.value.findIndex(a => String(a.id) === String(advanceId))
      if (idx !== -1) list.value[idx] = res.data
      return { ok: true, data: res.data }
    } catch (e) {
      return { ok: false, message: apiErrorMessage(e, 'Lỗi duyệt tạm ứng.') }
    } finally {
      actionLoading.value = { ...actionLoading.value, [advanceId]: false }
    }
  }

  function reset() {
    list.value = []
    loading.value = false
    actionLoading.value = {}
    error.value = null
  }

  return {
    list, loading, actionLoading, error,
    haveChoDuyet, tongDaGiaiNgan,
    layDanhSach, taoDeNghi, duyetDeNghi, reset,
  }
})
