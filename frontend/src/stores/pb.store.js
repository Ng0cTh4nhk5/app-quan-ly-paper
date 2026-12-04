import { defineStore } from 'pinia'
import { ref } from 'vue'
import api from '@/api/axios'
import { apiErrorMessage, toPage } from '@/utils/apiError'

export const PB_PAGE_SIZE = 20

/**
 * Store tổ phản biện (F-PB-01/02). Server chỉ trả đề tài mà người dùng được phân công (TopicAccessPolicy);
 * quyền nộp kết quả lấy từ can-actions (nopKetQuaPB), không tự suy ra ở FE.
 */
export const usePBStore = defineStore('pb', () => {
  const danhSachAssigned = ref([])
  const trang = ref({ page: 0, totalPages: 0, totalElements: 0 })
  const chiTiet = ref(null)
  const canActions = ref({})
  const loading = ref(false)
  const submitting = ref(false)
  const error = ref(null)

  async function layDanhSachAssigned({ page = 0, size = PB_PAGE_SIZE } = {}) {
    loading.value = true
    error.value = null
    try {
      const res = await api.get('/de-tai', { params: { trangThai: 'DANG_PHAN_BIEN', page, size } })
      const p = toPage(res.data)
      danhSachAssigned.value = p.content
      trang.value = { page: p.page, totalPages: p.totalPages, totalElements: p.totalElements }
    } catch (e) {
      danhSachAssigned.value = []
      error.value = apiErrorMessage(e, 'Không thể tải danh sách đề tài được phân công.')
    } finally {
      loading.value = false
    }
  }

  async function layChiTiet(id) {
    loading.value = true
    error.value = null
    try {
      const [detail, actions] = await Promise.all([
        api.get(`/de-tai/${id}`),
        api.get(`/de-tai/${id}/can-actions`),
      ])
      chiTiet.value = detail.data
      canActions.value = actions.data ?? {}
    } catch (e) {
      chiTiet.value = null
      canActions.value = {}
      error.value = apiErrorMessage(e, 'Không thể tải chi tiết đề tài.')
      throw e
    } finally {
      loading.value = false
    }
  }

  /** F-PB-02 — body đúng KetQuaPBRequest: { ketQua: CHAP_NHAN|CAN_SUA|TU_CHOI, nhanXet }. */
  async function nopKetQua(id, { ketQua, nhanXet }) {
    submitting.value = true
    try {
      await api.post(`/de-tai/${id}/nop-ket-qua-pb`, { ketQua, nhanXet: nhanXet.trim() })
      danhSachAssigned.value = danhSachAssigned.value.filter(d => String(d.id) !== String(id))
    } finally {
      submitting.value = false
    }
  }

  return {
    danhSachAssigned, trang, chiTiet, canActions, loading, submitting, error,
    layDanhSachAssigned, layChiTiet, nopKetQua,
  }
})
