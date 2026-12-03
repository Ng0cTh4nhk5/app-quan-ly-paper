/**
 * Store Phòng NCKH — tiếp nhận, phản biện, hợp đồng, treo/huỷ đề tài (Luồng 1).
 * Quyền thao tác lấy nguyên từ GET /de-tai/{id}/can-actions; sau mỗi thao tác tải lại chi tiết.
 */
import { defineStore } from 'pinia'
import { ref } from 'vue'
import api from '@/api/axios'
import { apiErrorMessage, toPage } from '@/utils/apiError'
import { DEFAULT_ADVANCE_RATE } from '@/utils/formRules'

export const PAGE_SIZE = 20

export const useNckhStore = defineStore('nckh', () => {
  const danhSach = ref([])
  const trang = ref({ page: 0, totalPages: 1, totalElements: 0 })
  const chiTiet = ref(null)
  const canActions = ref({})
  const loading = ref(false)
  const error = ref(null)
  const actionLoading = ref({})

  /** trangThai: một mã hoặc nhiều mã phân tách bằng dấu phẩy. */
  async function layDanhSach({ trangThai, baoCaoDaNop, page = 0, size = PAGE_SIZE } = {}) {
    loading.value = true; error.value = null
    try {
      const res = await api.get('/de-tai', { params: { trangThai, baoCaoDaNop, page, size } })
      const p = toPage(res.data)
      danhSach.value = p.content
      trang.value = { page: p.page, totalPages: p.totalPages, totalElements: p.totalElements }
    } catch (e) {
      danhSach.value = []
      error.value = apiErrorMessage(e, 'Không thể tải danh sách đề tài.')
    } finally { loading.value = false }
  }

  /** Số đề tài theo trạng thái (badge / thẻ thống kê) — chỉ đọc totalElements. */
  async function demTheoTrangThai(trangThai, extra = {}) {
    const res = await api.get('/de-tai', { params: { trangThai, ...extra, page: 0, size: 1 } })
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

  async function runAction(key, id, fn) {
    actionLoading.value = { ...actionLoading.value, [key]: true }
    try {
      const result = await fn()
      await taiLai(id)
      return result
    } finally {
      actionLoading.value = { ...actionLoading.value, [key]: false }
    }
  }

  const post = (id, path, body) => api.post(`/de-tai/${id}/${path}`, body)

  function tiepNhan(id) {
    return runAction('tiepNhan', id, () => post(id, 'tiep-nhan'))
  }

  /** F-NK-03: { noiDung, deadlinePhanHoi } */
  function yeuCauBoSung(id, { noiDung, deadlinePhanHoi }) {
    return runAction('yeuCauBoSung', id, () => post(id, 'yeu-cau-bo-sung', { noiDung, deadlinePhanHoi }))
  }

  /** F-NK-04: { lyDo } */
  function tuChoiHoSo(id, { lyDo }) {
    return runAction('tuChoiHoSo', id, () => post(id, 'tu-choi-ho-so', { lyDo }))
  }

  /** GĐ 1.4: { thanhVienIds, deadlineNop } */
  function lapToPhanBien(id, { thanhVienIds, deadlineNop }) {
    return runAction('lapToPhanBien', id, () => post(id, 'lap-to-phan-bien', { thanhVienIds, deadlineNop }))
  }

  /** GĐ 1.5: quyetDinh CHAP_NHAN | YEU_CAU_SUA (kèm nội dung + hạn nộp lại) | TU_CHOI (kèm lý do ở ghiChu). */
  function xetDuyetPB(id, { quyetDinh, ghiChu, noiDungYeuCauSua, deadlineNopLai }) {
    const body = { quyetDinh, ghiChu: ghiChu || undefined }
    if (quyetDinh === 'YEU_CAU_SUA') Object.assign(body, { noiDungYeuCauSua, deadlineNopLai })
    return runAction('xetDuyetPB', id, () => post(id, 'xet-duyet-pb', body))
  }

  /** GĐ 1.6: soạn mới hoặc sửa dự thảo hợp đồng khi GV yêu cầu sửa. */
  function soanHopDong(id, { kinhPhi, ngayBatDau, ngayKetThuc, tyLeTamUng }) {
    const body = {
      kinhPhi: Number(kinhPhi),
      ngayBatDau,
      ngayKetThuc,
      tyLeTamUng: tyLeTamUng === '' || tyLeTamUng == null ? DEFAULT_ADVANCE_RATE : Number(tyLeTamUng),
    }
    return runAction('soanHopDong', id, () => post(id, 'soan-hop-dong', body))
  }

  function kyHopDong(id, { fileScan, ngayKy }) {
    const data = new FormData()
    data.append('fileScan', fileScan)
    return runAction('kyHopDong', id, () => api.post(`/de-tai/${id}/ky-hop-dong`, data, { params: { ngayKy } }))
  }

  /** E06 thủ công: Phòng NCKH treo đề tài quá hạn — { lyDo }. */
  function treoDeTai(id, { lyDo }) {
    return runAction('treoDeTai', id, () => post(id, 'treo', { lyDo }))
  }

  /** E07/E08: Phòng NCKH huỷ đề tài — { lyDo }. */
  function huyDeTai(id, { lyDo }) {
    return runAction('huyDeTai', id, () => post(id, 'huy', { lyDo }))
  }

  /** GĐ 1.7 → T11: xác nhận đủ điều kiện nghiệm thu hoặc yêu cầu bổ sung hồ sơ nghiệm thu. */
  function xacNhanDuDkNt(id, { action, feedback }) {
    return runAction('xacNhanDuDkNt', id,
      () => api.patch(`/topics/${id}/confirm-eligible`, { action, feedback: feedback || undefined }))
  }

  return {
    danhSach, trang, chiTiet, canActions, loading, error, actionLoading,
    layDanhSach, demTheoTrangThai, layChiTiet, taiLai,
    tiepNhan, yeuCauBoSung, tuChoiHoSo, lapToPhanBien, xetDuyetPB, soanHopDong, kyHopDong,
    treoDeTai, huyDeTai, xacNhanDuDkNt,
  }
})
