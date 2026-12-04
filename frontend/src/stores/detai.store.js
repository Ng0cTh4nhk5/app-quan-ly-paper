/**
 * Store Giảng viên — đề tài của tôi (Luồng 1).
 * Quyền thao tác lấy nguyên từ GET /de-tai/{id}/can-actions (server dẫn xuất từ máy trạng thái);
 * sau mỗi thao tác tải lại chi tiết + can-actions để màn hình luôn khớp server.
 */
import { defineStore } from 'pinia'
import { ref } from 'vue'
import api from '@/api/axios'
import { apiErrorMessage, toPage } from '@/utils/apiError'

export const PAGE_SIZE = 20

export const useDetaiStore = defineStore('detai', () => {
  const danhSach = ref([])
  const trang = ref({ page: 0, totalPages: 1, totalElements: 0 })
  const chiTiet = ref(null)
  const canActions = ref({})
  const loading = ref(false)
  const error = ref(null)
  const actionLoading = ref({})
  // F-AD-03 BR-01/BR-02: checklist hồ sơ đăng ký theo Quy định hồ sơ của chương trình
  const checklist = ref(null)
  const checklistLoading = ref(false)
  const checklistError = ref(null)

  async function layDanhSach({ trangThai, page = 0, size = PAGE_SIZE } = {}) {
    loading.value = true; error.value = null
    try {
      const res = await api.get('/de-tai', { params: { trangThai, page, size } })
      const p = toPage(res.data)
      danhSach.value = p.content
      trang.value = { page: p.page, totalPages: p.totalPages, totalElements: p.totalElements }
    } catch (e) {
      error.value = apiErrorMessage(e, 'Không thể tải danh sách đề tài.')
    } finally { loading.value = false }
  }

  /** Đếm số đề tài theo trạng thái (dùng cho thẻ thống kê / badge) — chỉ đọc totalElements. */
  async function demTheoTrangThai(trangThai) {
    const res = await api.get('/de-tai', { params: { trangThai, page: 0, size: 1 } })
    return toPage(res.data).totalElements
  }

  async function taiLai(id) {
    const [detail, actions] = await Promise.all([
      api.get(`/de-tai/${id}`),
      api.get(`/de-tai/${id}/can-actions`),
    ])
    chiTiet.value = detail.data
    canActions.value = actions.data ?? {}
  }

  async function layChiTiet(id) {
    loading.value = true; error.value = null
    try {
      await taiLai(id)
    } catch (e) {
      chiTiet.value = null
      canActions.value = {}
      error.value = apiErrorMessage(e, 'Không thể tải chi tiết đề tài.')
      throw e
    } finally { loading.value = false }
  }

  async function layChecklist(id) {
    checklistLoading.value = true; checklistError.value = null
    try {
      const res = await api.get(`/de-tai/${id}/ho-so-checklist`)
      checklist.value = res.data
    } catch (e) {
      checklist.value = null
      checklistError.value = apiErrorMessage(e, 'Không thể tải điều kiện nộp hồ sơ.')
    } finally {
      checklistLoading.value = false
    }
    return checklist.value
  }

  /** Chạy một thao tác rồi tải lại chi tiết; lỗi được ném lên để trang hiển thị. */
  async function runAction(key, id, fn, { reloadChecklist = false } = {}) {
    actionLoading.value = { ...actionLoading.value, [key]: true }
    try {
      const result = await fn()
      await taiLai(id)
      if (reloadChecklist) await layChecklist(id)
      return result
    } finally {
      actionLoading.value = { ...actionLoading.value, [key]: false }
    }
  }

  async function taoDeTai(payload) {
    const res = await api.post('/de-tai', payload)
    return res.data
  }

  function capNhatDeTai(id, payload) {
    return runAction('capNhat', id, () => api.put(`/de-tai/${id}`, payload).then(r => r.data))
  }

  function guiHoSo(id) {
    return runAction('guiHoSo', id, () => api.post(`/de-tai/${id}/gui-ho-so`), { reloadChecklist: true })
  }

  /** F-GV-05: nộp bổ sung hồ sơ, kèm ghi chú gửi Phòng NCKH. */
  function boSungHoSo(id, { ghiChu } = {}) {
    return runAction('boSungHoSo', id, () => api.post(`/de-tai/${id}/nop-bo-sung`, { ghiChu }))
  }

  /** T08 → nộp lại thuyết minh đã sửa theo yêu cầu của Phòng NCKH. */
  function nopLaiThuyetMinh(id) {
    return runAction('nopLaiThuyetMinh', id, () => api.post(`/de-tai/${id}/nop-lai-thuyet-minh`))
  }

  function dongYHopDong(id, { noiDungGhiChu } = {}) {
    return runAction('phanHoiHopDong', id, () =>
      api.post(`/de-tai/${id}/phan-hoi-hop-dong`, { dongY: true, noiDungGhiChu }))
  }

  function yeuCauChinhSuaHopDong(id, { noiDungGhiChu }) {
    return runAction('phanHoiHopDong', id, () =>
      api.post(`/de-tai/${id}/phan-hoi-hop-dong`, { dongY: false, noiDungGhiChu }))
  }

  /** GĐ 1.2: phản biện đề xuất (ứng viên phản biện GV khai khi đăng ký). */
  function themPhanBienDeXuat(id, { hoTen, email, coQuan }) {
    return runAction('phanBienDeXuat', id,
      () => api.post(`/de-tai/${id}/phan-bien-de-xuat`, { hoTen, email, coQuan }), { reloadChecklist: true })
  }

  function xoaPhanBienDeXuat(id, pbId) {
    return runAction('phanBienDeXuat', id,
      () => api.delete(`/de-tai/${id}/phan-bien-de-xuat/${pbId}`), { reloadChecklist: true })
  }

  function uploadFile(id, file, loai) {
    const formData = new FormData()
    formData.append('file', file)
    return runAction('upload', id,
      () => api.post('/files/upload', formData, { params: { deTaiId: id, loai } }), { reloadChecklist: true })
  }

  function xoaTaiLieu(id, taiLieuId) {
    return runAction('xoaTaiLieu', id, () => api.delete(`/files/${taiLieuId}`), { reloadChecklist: true })
  }

  /** GĐ 1.7: nộp báo cáo kết quả (file báo cáo bắt buộc + minh chứng tuỳ chọn). */
  function nopBaoCao(id, { reportFile, evidenceFiles = [] }) {
    const data = new FormData()
    data.append('reportFile', reportFile)
    for (const f of evidenceFiles) data.append('evidenceFiles', f)
    return runAction('nopBaoCao', id, () => api.post(`/topics/${id}/result-reports`, data).then(r => r.data))
  }

  return {
    danhSach, trang, chiTiet, canActions, loading, error, actionLoading,
    checklist, checklistLoading, checklistError,
    layDanhSach, demTheoTrangThai, layChiTiet, taiLai, layChecklist, taoDeTai, capNhatDeTai,
    guiHoSo, boSungHoSo, nopLaiThuyetMinh, dongYHopDong, yeuCauChinhSuaHopDong,
    themPhanBienDeXuat, xoaPhanBienDeXuat, uploadFile, xoaTaiLieu, nopBaoCao,
  }
})
