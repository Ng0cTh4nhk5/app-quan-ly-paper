<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { useNckhStore } from '@/stores/nckh.store'
import { useToast } from '@/composables/useToast'
import api from '@/api/axios'
import StatusBadge from '@/components/StatusBadge.vue'
import EmptyState from '@/components/EmptyState.vue'
import TaiLieuList from '@/components/detai/TaiLieuList.vue'
import PhanBienDeXuatPanel from '@/components/detai/PhanBienDeXuatPanel.vue'
import ConfirmEligiblePanel from '@/components/detai/ConfirmEligiblePanel.vue'
import { apiErrorMessage } from '@/utils/apiError'
import {
  todayIso, validateYeuCauBoSung, validateTuChoiHoSo, validateLapToPhanBien, validateXetDuyetPB,
  validateKyHopDong, validateLyDo,
} from '@/utils/formRules'
import { formatVND, formatDate, formatDateTime, statusLabel, statusBadgeClass, TERMINAL_TOPIC_STATES, auditActionLabel, auditNote } from '@/utils/statusConfig'
import {
  AlertCircle,
  ArrowLeft,
  Ban,
  Calendar,
  CheckCircle,
  ClipboardList,
  FileText,
  MessageSquareText,
  PauseCircle,
  Send,
  Upload,
  Users,
  X,
  XCircle,
} from '@lucide/vue'

const route = useRoute()
const router = useRouter()
const store = useNckhStore()
const toast = useToast()
const { chiTiet, loading, error, canActions, actionLoading } = storeToRefs(store)

const id = computed(() => route.params.id)
const today = todayIso()

// ── Hộp thoại ────────────────────────────────────────────────────────────────
const dialog = ref(null) // 'yeuCau' | 'tuChoi' | 'lapPB' | 'xetDuyet' | 'ky' | 'treo' | 'huy'
const formError = ref('')
const yeuCauForm = ref({ noiDung: '', deadlinePhanHoi: '' })
const tuChoiForm = ref({ lyDo: '' })
const pbForm = ref({ thanhVienIds: [], deadlineNop: '' })
const xetDuyetForm = ref({ quyetDinh: 'CHAP_NHAN', ghiChu: '', noiDungYeuCauSua: '', deadlineNopLai: '' })
const kyForm = ref({ fileScan: null, ngayKy: today })
const lyDoForm = ref({ lyDo: '' })

function openDialog(name) {
  formError.value = ''
  dialog.value = name
}
function closeDialog() {
  if (!dialogBusy.value) dialog.value = null
}
const DIALOG_ACTION = {
  yeuCau: 'yeuCauBoSung', tuChoi: 'tuChoiHoSo', lapPB: 'lapToPhanBien', xetDuyet: 'xetDuyetPB',
  ky: 'kyHopDong', treo: 'treoDeTai', huy: 'huyDeTai',
}
const dialogBusy = computed(() => !!actionLoading.value[DIALOG_ACTION[dialog.value]])

onMounted(async () => {
  try {
    await store.layChiTiet(id.value)
  } catch {
    // lỗi hiển thị qua store.error
  }
})

// ── Danh sách thành viên tổ phản biện (GĐ 1.4) ───────────────────────────────
const pbCandidates = ref([])
const pbCandidatesError = ref('')
watch(dialog, async (v) => {
  if (v !== 'lapPB' || pbCandidates.value.length) return
  pbCandidatesError.value = ''
  try {
    const res = await api.get('/users', { params: { role: 'TO_PHAN_BIEN' } })
    pbCandidates.value = Array.isArray(res.data) ? res.data : []
    if (!pbCandidates.value.length) pbCandidatesError.value = 'Chưa có tài khoản Tổ phản biện nào đang hoạt động.'
  } catch (e) {
    pbCandidatesError.value = apiErrorMessage(e, 'Không tải được danh sách thành viên phản biện.')
  }
})

// ── Dữ liệu hiển thị ─────────────────────────────────────────────────────────
const isTerminal = computed(() => TERMINAL_TOPIC_STATES.includes(chiTiet.value?.trangThai))
const chuNhiemName = computed(() => chiTiet.value?.giangVien?.hoTen ?? chiTiet.value?.chuNhiem ?? '—')
const pbResults = computed(() => chiTiet.value?.toPhanBien ?? [])
const pbSubmittedCount = computed(() => pbResults.value.filter(pb => pb.ketQua && pb.ketQua !== 'CHUA_NOP').length)
const allPbSubmitted = computed(() => pbResults.value.length > 0 && pbSubmittedCount.value === pbResults.value.length)
const hopDong = computed(() => chiTiet.value?.hopDong ?? null)
const showContract = computed(() => chiTiet.value?.trangThai === 'DANG_LAP_HOP_DONG' || !!hopDong.value)
const PB_KET_QUA = { CHUA_NOP: 'Chưa nộp', CHAP_NHAN: 'Chấp nhận', CAN_SUA: 'Cần sửa', TU_CHOI: 'Từ chối' }
const CONTRACT_NEXT_STEP = {
  CHO_PHAN_HOI: 'Dự thảo đã gửi giảng viên. Đang chờ giảng viên đồng ý hoặc yêu cầu chỉnh sửa.',
  YEU_CAU_SUA: 'Giảng viên yêu cầu chỉnh sửa. Cập nhật dự thảo hợp đồng và gửi lại.',
  CHO_KY: 'Giảng viên đã đồng ý. Tải bản scan hợp đồng đã ký để chuyển đề tài sang thực hiện.',
  DA_KY: 'Hợp đồng đã ký.',
}
const contractNextStep = computed(() => hopDong.value
  ? CONTRACT_NEXT_STEP[hopDong.value.trangThai] ?? ''
  : 'Kết quả phản biện đã được chấp nhận. Soạn dự thảo hợp đồng để gửi giảng viên xem xét.')
const pbReviewHint = computed(() => {
  if (chiTiet.value?.trangThai !== 'DANG_PHAN_BIEN') return ''
  if (!pbResults.value.length) return 'Chưa lập tổ phản biện cho đề tài này.'
  if (!allPbSubmitted.value) return 'Còn thành viên chưa nộp kết quả — chưa thể chấp nhận để lập hợp đồng.'
  return 'Tổ phản biện đã nộp đủ kết quả.'
})
const ACTION_KEYS = ['tiepNhan', 'yeuCauBoSung', 'tuChoiHoSo', 'lapToPhanBien', 'xetDuyetPB', 'soanHopDong',
  'kyHopDong', 'treoDeTai', 'huyDeTai']
const hasAnyAction = computed(() => ACTION_KEYS.some(k => canActions.value[k]))

// ── Thao tác ─────────────────────────────────────────────────────────────────
async function run(fn, okMsg, errMsg) {
  try {
    await fn()
    toast.add({ severity: 'success', summary: okMsg })
    dialog.value = null
  } catch (e) {
    formError.value = apiErrorMessage(e, errMsg)
    if (!dialog.value) toast.add({ severity: 'error', summary: errMsg, detail: formError.value })
  }
}

function check(message) {
  formError.value = message
  return !message
}

function tiepNhan() {
  return run(() => store.tiepNhan(id.value), 'Đã tiếp nhận hồ sơ', 'Tiếp nhận thất bại')
}

function submitYeuCau() {
  const body = { noiDung: yeuCauForm.value.noiDung.trim(), deadlinePhanHoi: yeuCauForm.value.deadlinePhanHoi }
  if (!check(validateYeuCauBoSung(body))) return
  return run(() => store.yeuCauBoSung(id.value, body), 'Đã gửi yêu cầu bổ sung', 'Gửi yêu cầu thất bại')
    .then(() => { if (!dialog.value) yeuCauForm.value = { noiDung: '', deadlinePhanHoi: '' } })
}

function submitTuChoi() {
  const body = { lyDo: tuChoiForm.value.lyDo.trim() }
  if (!check(validateTuChoiHoSo(body))) return
  return run(() => store.tuChoiHoSo(id.value, body), 'Đã từ chối hồ sơ', 'Từ chối hồ sơ thất bại')
}

function submitLapPB() {
  const body = { ...pbForm.value }
  if (!check(validateLapToPhanBien(body))) return
  return run(() => store.lapToPhanBien(id.value, body), 'Đã lập tổ phản biện', 'Lập tổ phản biện thất bại')
}

function submitXetDuyet() {
  const f = xetDuyetForm.value
  const body = {
    quyetDinh: f.quyetDinh,
    ghiChu: f.ghiChu.trim(),
    noiDungYeuCauSua: f.noiDungYeuCauSua.trim(),
    deadlineNopLai: f.deadlineNopLai,
  }
  if (!check(validateXetDuyetPB(body))) return
  const ok = {
    CHAP_NHAN: 'Đã chấp nhận kết quả phản biện, chuyển sang lập hợp đồng',
    YEU_CAU_SUA: 'Đã yêu cầu chỉnh sửa thuyết minh',
    TU_CHOI: 'Đã từ chối đề tài sau phản biện',
  }[f.quyetDinh]
  return run(() => store.xetDuyetPB(id.value, body), ok, 'Xét duyệt phản biện thất bại')
}

function onFileScanChange(event) {
  kyForm.value.fileScan = event.target.files?.[0] ?? null
}

function submitKy() {
  if (!check(validateKyHopDong(kyForm.value))) return
  return run(() => store.kyHopDong(id.value, kyForm.value), 'Đã xác nhận ký hợp đồng', 'Ký hợp đồng thất bại')
}

function submitLyDo() {
  const lyDo = lyDoForm.value.lyDo.trim()
  if (!check(validateLyDo(lyDo))) return
  const isTreo = dialog.value === 'treo'
  return run(
    () => (isTreo ? store.treoDeTai(id.value, { lyDo }) : store.huyDeTai(id.value, { lyDo })),
    isTreo ? 'Đã treo đề tài' : 'Đã huỷ đề tài',
    isTreo ? 'Treo đề tài thất bại' : 'Huỷ đề tài thất bại',
  ).then(() => { if (!dialog.value) lyDoForm.value = { lyDo: '' } })
}

function submitDialog() {
  const submit = { yeuCau: submitYeuCau, tuChoi: submitTuChoi, lapPB: submitLapPB, xetDuyet: submitXetDuyet,
    ky: submitKy, treo: submitLyDo, huy: submitLyDo }[dialog.value]
  return submit?.()
}

function onEligibleDone(msg) {
  toast.add({ severity: 'success', summary: msg })
}
</script>

<template>
  <div class="page-container">
    <button class="btn btn-ghost btn-sm mb-4 flex items-center gap-2" @click="router.back()">
      <ArrowLeft :size="16" /> Quay lại
    </button>

    <div v-if="loading && !chiTiet" class="detail-loading">
      <div class="skeleton" style="height:76px;border-radius:8px"></div>
      <div class="skeleton" style="height:220px;border-radius:8px"></div>
    </div>

    <div v-else-if="error" class="alert alert-danger" role="alert">
      <AlertCircle :size="18" /> {{ error }}
    </div>

    <template v-else-if="chiTiet">
      <div class="page-header">
        <div class="page-header-left">
          <div class="flex items-center gap-3 mb-2">
            <StatusBadge :status="chiTiet.trangThai" />
            <span class="mono text-muted text-sm">{{ chiTiet.maSo }}</span>
          </div>
          <h1 class="page-title">{{ chiTiet.tenDeTai }}</h1>
          <p class="page-subtitle">Chủ nhiệm: {{ chuNhiemName }}</p>
        </div>

        <div v-if="hasAnyAction" class="action-bar">
          <button v-if="canActions.tiepNhan" class="btn btn-primary" :disabled="actionLoading.tiepNhan" @click="tiepNhan">
            <span v-if="actionLoading.tiepNhan" class="spinner" style="width:14px;height:14px;border-width:2px"></span>
            <CheckCircle v-else :size="16" /> Tiếp nhận
          </button>
          <button v-if="canActions.yeuCauBoSung" class="btn btn-warning" @click="openDialog('yeuCau')">
            <ClipboardList :size="16" /> Yêu cầu bổ sung
          </button>
          <button v-if="canActions.tuChoiHoSo" class="btn btn-danger" @click="openDialog('tuChoi')">
            <XCircle :size="16" /> Từ chối
          </button>
          <button v-if="canActions.lapToPhanBien" class="btn btn-secondary" @click="openDialog('lapPB')">
            <Users :size="16" /> Lập tổ phản biện
          </button>
          <button v-if="canActions.xetDuyetPB" class="btn btn-primary" @click="openDialog('xetDuyet')">
            <ClipboardList :size="16" /> Xét duyệt phản biện
          </button>
          <button v-if="canActions.soanHopDong" class="btn btn-secondary" @click="router.push(`/nckh/de-tai/${chiTiet.id}/hop-dong`)">
            <FileText :size="16" /> {{ hopDong ? 'Sửa dự thảo HĐ' : 'Soạn hợp đồng' }}
          </button>
          <button v-if="canActions.kyHopDong" class="btn btn-success" @click="openDialog('ky')">
            <Upload :size="16" /> Xác nhận ký HĐ
          </button>
          <button v-if="canActions.treoDeTai" class="btn btn-ghost" @click="openDialog('treo')">
            <PauseCircle :size="16" /> Treo đề tài
          </button>
          <button v-if="canActions.huyDeTai" class="btn btn-ghost btn-danger-text" @click="openDialog('huy')">
            <Ban :size="16" /> Huỷ đề tài
          </button>
        </div>
      </div>

      <div v-if="isTerminal" class="alert alert-info mb-4">
        <AlertCircle :size="18" /> Đề tài đã kết thúc ({{ statusLabel(chiTiet.trangThai) }}). Màn hình chỉ hiển thị thông tin và lịch sử.
      </div>

      <section v-if="showContract" class="contract-status-card mb-4">
        <div class="contract-status-main">
          <span class="contract-status-icon"><FileText :size="18" /></span>
          <div>
            <h3 class="detail-card-title">Hợp đồng</h3>
            <p v-if="hopDong" class="detail-desc">
              Kinh phí {{ formatVND(hopDong.kinhPhi) }} · {{ formatDate(hopDong.ngayBatDau) }} – {{ formatDate(hopDong.ngayKetThuc) }}
              · tạm ứng tối đa {{ Math.round(Number(hopDong.tyLeTamUng) * 100) }}%
              <template v-if="hopDong.ngayKy"> · ký ngày {{ formatDate(hopDong.ngayKy) }}</template>
            </p>
            <p v-if="contractNextStep" class="contract-next-step">{{ contractNextStep }}</p>
          </div>
        </div>
        <div class="contract-status-actions">
          <span class="badge" :class="statusBadgeClass(hopDong?.trangThai)">
            {{ hopDong ? statusLabel(hopDong.trangThai) : 'Chưa soạn' }}
          </span>
        </div>
      </section>

      <section v-if="chiTiet.hopDongFeedback" class="detail-card feedback-panel mb-4">
        <h3 class="detail-card-title flex items-center gap-2">
          <MessageSquareText :size="18" /> Giảng viên yêu cầu sửa hợp đồng
        </h3>
        <p class="detail-desc">{{ chiTiet.hopDongFeedback.noiDung }}</p>
        <p class="text-muted text-sm mt-2">
          {{ chiTiet.hopDongFeedback.actor || 'Giảng viên' }} · {{ formatDateTime(chiTiet.hopDongFeedback.createdAt) }}
        </p>
      </section>

      <section v-if="chiTiet.withdrawRequest" class="detail-card feedback-panel mb-4">
        <h3 class="detail-card-title">Giảng viên đề nghị rút đề tài</h3>
        <p class="detail-desc">{{ chiTiet.withdrawRequest.reason }}</p>
        <p class="text-muted text-sm mt-2">
          Gửi lúc {{ formatDateTime(chiTiet.withdrawRequest.requestedAt) }} ·
          <RouterLink to="/nckh/rut-de-tai">Xử lý ở trang Rút đề tài →</RouterLink>
        </p>
      </section>

      <section v-if="canActions.xacNhanDuDkNt || chiTiet.yeuCauBoSungNghiemThu" class="detail-card mb-4">
        <h3 class="detail-card-title">Xác nhận đủ điều kiện nghiệm thu</h3>
        <p v-if="chiTiet.yeuCauBoSungNghiemThu" class="detail-desc mb-3">
          Đã yêu cầu bổ sung ({{ formatDateTime(chiTiet.yeuCauBoSungNghiemThu.createdAt) }}):
          {{ chiTiet.yeuCauBoSungNghiemThu.noiDung }}
        </p>
        <ConfirmEligiblePanel
          v-if="canActions.xacNhanDuDkNt"
          :topic="chiTiet"
          :show-title="false"
          @confirmed="onEligibleDone('Đã xác nhận đủ điều kiện nghiệm thu')"
          @supplement-requested="onEligibleDone('Đã gửi yêu cầu bổ sung hồ sơ nghiệm thu')"
        />
      </section>

      <div class="detail-grid">
        <section class="detail-card">
          <h3 class="detail-card-title">Thông tin đề tài</h3>
          <dl class="info-list">
            <dt>Chủ nhiệm</dt><dd>{{ chuNhiemName }}</dd>
            <dt>Đơn vị</dt><dd>{{ chiTiet.giangVien?.donVi || chiTiet.donVi || '—' }}</dd>
            <dt>Kỳ NCKH</dt><dd>{{ chiTiet.kyNckh || '—' }}</dd>
            <dt>Chương trình</dt><dd>{{ chiTiet.chuongTrinh || '—' }}</dd>
            <dt>Lĩnh vực</dt><dd>{{ chiTiet.linhVuc || '—' }}</dd>
            <template v-if="chiTiet.kinhPhi != null">
              <dt>Kinh phí</dt><dd class="mono">{{ formatVND(chiTiet.kinhPhi) }}</dd>
              <dt>Đã tạm ứng</dt><dd class="mono">{{ formatVND(chiTiet.tongTamUngDaGiaiNgan) }}</dd>
              <dt>Thời gian</dt><dd>{{ formatDate(chiTiet.ngayBatDau) }} – {{ formatDate(chiTiet.ngayKetThuc) }}</dd>
            </template>
            <dt>Cập nhật</dt><dd>{{ formatDateTime(chiTiet.updatedAt) }}</dd>
          </dl>
        </section>

        <section class="detail-card">
          <h3 class="detail-card-title">Mô tả</h3>
          <p class="detail-desc">{{ chiTiet.moTa || 'Chưa có mô tả.' }}</p>
        </section>
      </div>

      <section class="detail-card mt-4">
        <h3 class="detail-card-title">Hồ sơ và tài liệu</h3>
        <TaiLieuList :items="chiTiet.taiLieu ?? []" />
      </section>

      <section v-if="chiTiet.yeuCauBoSung" class="detail-card mt-4">
        <h3 class="detail-card-title">Yêu cầu bổ sung đang chờ giảng viên</h3>
        <p class="detail-desc">{{ chiTiet.yeuCauBoSung.noiDung }}</p>
        <p class="text-muted text-sm mt-2">
          <Calendar :size="14" class="inline-icon" /> Hạn phản hồi: {{ formatDate(chiTiet.yeuCauBoSung.deadlinePhanHoi) }}
        </p>
      </section>

      <section v-if="chiTiet.yeuCauSuaThuyetMinh" class="detail-card mt-4">
        <h3 class="detail-card-title">Yêu cầu chỉnh sửa thuyết minh đang chờ giảng viên</h3>
        <p class="detail-desc">{{ chiTiet.yeuCauSuaThuyetMinh.noiDung }}</p>
        <p class="text-muted text-sm mt-2">
          <Calendar :size="14" class="inline-icon" /> Hạn nộp lại: {{ formatDate(chiTiet.yeuCauSuaThuyetMinh.deadlinePhanHoi) }}
        </p>
      </section>

      <section v-if="chiTiet.phanBienDeXuat?.length" class="detail-card mt-4">
        <h3 class="detail-card-title">Người phản biện do giảng viên đề xuất</h3>
        <PhanBienDeXuatPanel :items="chiTiet.phanBienDeXuat" />
      </section>

      <section v-if="pbResults.length" class="detail-card mt-4">
        <h3 class="detail-card-title">Tổ phản biện và kết quả</h3>
        <div class="pb-review-status mb-4" :class="{ warning: !allPbSubmitted }">
          <span class="badge" :class="allPbSubmitted ? 'badge-success' : 'badge-warning'">
            Đã nộp: {{ pbSubmittedCount }}/{{ pbResults.length }}
          </span>
          <span>{{ pbReviewHint }}</span>
        </div>
        <div class="table-wrapper compact-table">
          <table class="data-table">
            <thead>
              <tr><th>Thành viên</th><th>Kết quả</th><th>Nhận xét</th></tr>
            </thead>
            <tbody>
              <tr v-for="pb in pbResults" :key="pb.id">
                <td>{{ pb.hoTen }}</td>
                <td>
                  <span class="badge" :class="pb.ketQua && pb.ketQua !== 'CHUA_NOP' ? 'badge-success' : 'badge-warning'">
                    {{ PB_KET_QUA[pb.ketQua] ?? pb.ketQua ?? 'Chưa nộp' }}
                  </span>
                </td>
                <td class="review-text">{{ pb.nhanXet || '—' }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <section class="detail-card mt-4">
        <h3 class="detail-card-title">Lịch sử xử lý</h3>
        <div v-if="chiTiet.auditLog?.length" class="timeline">
          <div v-for="(log, index) in chiTiet.auditLog" :key="`${log.createdAt}-${index}`" class="timeline-item">
            <div class="timeline-dot active">{{ index + 1 }}</div>
            <div class="timeline-body">
              <div class="timeline-title">{{ auditActionLabel(log.action) }}</div>
              <div class="timeline-time">
                {{ log.actor || 'Hệ thống' }} · {{ formatDateTime(log.createdAt) }}
                <template v-if="log.sangTrangThai && log.sangTrangThai !== log.tuTrangThai">
                  · {{ statusLabel(log.tuTrangThai) }} → {{ statusLabel(log.sangTrangThai) }}
                </template>
              </div>
              <div v-if="auditNote(log.ghiChu)" class="timeline-desc">{{ auditNote(log.ghiChu) }}</div>
            </div>
          </div>
        </div>
        <EmptyState v-else :icon="ClipboardList" title="Chưa có lịch sử xử lý" />
      </section>
    </template>

    <Teleport to="body">
      <div v-if="dialog" class="dialog-overlay" @click.self="closeDialog">
        <div class="dialog" :class="{ 'wide-dialog': dialog === 'xetDuyet' }" role="dialog" aria-modal="true">
          <!-- Yêu cầu bổ sung hồ sơ (F-NK-03) -->
          <template v-if="dialog === 'yeuCau'">
            <div class="dialog-header"><h3>Yêu cầu bổ sung hồ sơ</h3></div>
            <div class="dialog-body">
              <label class="form-group">
                <span class="form-label">Nội dung yêu cầu <span class="required">*</span></span>
                <textarea v-model="yeuCauForm.noiDung" class="form-textarea" rows="5" placeholder="Mô tả rõ tài liệu hoặc thông tin cần bổ sung..."></textarea>
              </label>
              <label class="form-group">
                <span class="form-label">Hạn phản hồi <span class="required">*</span></span>
                <input v-model="yeuCauForm.deadlinePhanHoi" type="date" class="form-input" :min="today" />
              </label>
            </div>
          </template>

          <!-- Từ chối hồ sơ (F-NK-04) -->
          <template v-else-if="dialog === 'tuChoi'">
            <div class="dialog-header"><h3>Từ chối hồ sơ</h3></div>
            <div class="dialog-body">
              <label class="form-group">
                <span class="form-label">Lý do từ chối <span class="required">*</span></span>
                <textarea v-model="tuChoiForm.lyDo" class="form-textarea" rows="4" placeholder="Lý do sẽ được gửi tới giảng viên..."></textarea>
              </label>
            </div>
          </template>

          <!-- Lập tổ phản biện (GĐ 1.4) -->
          <template v-else-if="dialog === 'lapPB'">
            <div class="dialog-header"><h3>Lập tổ phản biện</h3></div>
            <div class="dialog-body">
              <p class="text-muted text-sm mb-4">Chọn ít nhất 1 thành viên và đặt hạn nộp kết quả phản biện.</p>
              <div v-if="pbCandidatesError" class="alert alert-warning mb-3">{{ pbCandidatesError }}</div>
              <div class="pb-member-list">
                <label v-for="u in pbCandidates" :key="u.id" class="pb-member-item">
                  <input v-model="pbForm.thanhVienIds" type="checkbox" :value="u.id" />
                  <span class="pb-member-name">{{ u.hoTen }}</span>
                  <span class="text-muted text-sm">{{ u.donVi || u.email }}</span>
                </label>
              </div>
              <label class="form-group mt-4">
                <span class="form-label">Hạn nộp kết quả <span class="required">*</span></span>
                <input v-model="pbForm.deadlineNop" type="date" class="form-input" :min="today" />
              </label>
            </div>
          </template>

          <!-- Xét duyệt kết quả phản biện (GĐ 1.5) -->
          <template v-else-if="dialog === 'xetDuyet'">
            <div class="dialog-header"><h3>Xét duyệt kết quả phản biện</h3></div>
            <div class="dialog-body">
              <div class="pb-review-status mb-4" :class="{ warning: !allPbSubmitted }">
                <span class="badge" :class="allPbSubmitted ? 'badge-success' : 'badge-warning'">
                  Đã nộp: {{ pbSubmittedCount }}/{{ pbResults.length }}
                </span>
                <span>{{ pbReviewHint }}</span>
              </div>
              <label class="form-group">
                <span class="form-label">Quyết định <span class="required">*</span></span>
                <select v-model="xetDuyetForm.quyetDinh" class="form-select">
                  <option value="CHAP_NHAN">Chấp nhận — chuyển sang lập hợp đồng</option>
                  <option value="YEU_CAU_SUA">Yêu cầu chỉnh sửa thuyết minh</option>
                  <option value="TU_CHOI">Từ chối đề tài</option>
                </select>
              </label>
              <template v-if="xetDuyetForm.quyetDinh === 'YEU_CAU_SUA'">
                <label class="form-group">
                  <span class="form-label">Nội dung cần chỉnh sửa <span class="required">*</span></span>
                  <textarea v-model="xetDuyetForm.noiDungYeuCauSua" class="form-textarea" rows="4" placeholder="Nội dung giảng viên cần sửa trong thuyết minh..."></textarea>
                </label>
                <label class="form-group">
                  <span class="form-label">Hạn nộp lại thuyết minh <span class="required">*</span></span>
                  <input v-model="xetDuyetForm.deadlineNopLai" type="date" class="form-input" :min="today" />
                </label>
              </template>
              <label class="form-group">
                <span class="form-label">
                  {{ xetDuyetForm.quyetDinh === 'TU_CHOI' ? 'Lý do từ chối' : 'Ghi chú' }}
                  <span v-if="xetDuyetForm.quyetDinh === 'TU_CHOI'" class="required">*</span>
                </span>
                <textarea v-model="xetDuyetForm.ghiChu" class="form-textarea" rows="3"></textarea>
              </label>
            </div>
          </template>

          <!-- Ký hợp đồng (GĐ 1.6) -->
          <template v-else-if="dialog === 'ky'">
            <div class="dialog-header"><h3>Xác nhận ký hợp đồng</h3></div>
            <div class="dialog-body">
              <label class="form-group">
                <span class="form-label">Bản scan hợp đồng đã ký (PDF) <span class="required">*</span></span>
                <input type="file" class="form-input" accept="application/pdf,.pdf" @change="onFileScanChange" />
              </label>
              <label class="form-group">
                <span class="form-label">Ngày ký <span class="required">*</span></span>
                <input v-model="kyForm.ngayKy" type="date" class="form-input" :max="today" />
              </label>
            </div>
          </template>

          <!-- Treo / huỷ đề tài -->
          <template v-else-if="dialog === 'treo' || dialog === 'huy'">
            <div class="dialog-header"><h3>{{ dialog === 'treo' ? 'Treo đề tài' : 'Huỷ đề tài' }}</h3></div>
            <div class="dialog-body">
              <p class="text-muted text-sm mb-3">
                <template v-if="dialog === 'treo'">Đề tài chuyển sang <strong>Bị treo</strong> do giảng viên không phản hồi đúng hạn.</template>
                <template v-else>Đề tài chuyển sang <strong>Đã huỷ</strong>; nếu đã giải ngân tạm ứng, chuyển sang <strong>Chờ hoàn trả tạm ứng</strong>.</template>
                Thao tác không hoàn tác được.
              </p>
              <label class="form-group">
                <span class="form-label">Lý do <span class="required">*</span></span>
                <textarea v-model="lyDoForm.lyDo" class="form-textarea" rows="3" maxlength="2000"></textarea>
              </label>
            </div>
          </template>

          <div v-if="formError" class="form-error dialog-error" role="alert">{{ formError }}</div>
          <div class="dialog-footer">
            <button class="btn btn-secondary" :disabled="dialogBusy" @click="closeDialog">
              <X :size="16" /> Huỷ bỏ
            </button>
            <button
              class="btn"
              :class="['tuChoi', 'huy'].includes(dialog) ? 'btn-danger' : 'btn-primary'"
              :disabled="dialogBusy"
              @click="submitDialog"
            >
              <span v-if="dialogBusy" class="spinner" style="width:14px;height:14px;border-width:2px"></span>
              <Send v-else :size="16" /> Xác nhận
            </button>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.detail-loading {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.action-bar {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
  justify-content: flex-end;
}

.detail-grid {
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: var(--space-4);
}

.detail-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
}

.detail-card-title {
  font: var(--text-h4);
  color: var(--color-text-primary);
  margin-bottom: var(--space-4);
}

.contract-status-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-4) var(--space-5);
}

.contract-status-main {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  min-width: 0;
}

.contract-status-icon {
  width: 36px;
  height: 36px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-md);
  color: var(--color-accent);
  background: color-mix(in srgb, var(--color-accent) 10%, transparent);
  flex-shrink: 0;
}

.contract-next-step {
  margin-top: var(--space-1);
  font: var(--text-sm);
  color: var(--color-text-secondary);
  line-height: 1.5;
  max-width: 720px;
}

.contract-status-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--space-2);
  flex-wrap: wrap;
  flex-shrink: 0;
}

.feedback-panel {
  border-color: var(--color-warning-border);
  background: var(--color-warning-bg);
}

.info-list {
  display: grid;
  grid-template-columns: auto 1fr;
  row-gap: var(--space-3);
  column-gap: var(--space-4);
  align-items: start;
}

.info-list dt {
  font: var(--text-sm);
  color: var(--color-text-muted);
}

.info-list dd {
  font: var(--text-body);
  color: var(--color-text-primary);
  min-width: 0;
}

.detail-desc {
  font: var(--text-body);
  color: var(--color-text-secondary);
  white-space: pre-wrap;
  line-height: 1.6;
}



.review-text {
  min-width: 0;
  overflow-wrap: anywhere;
}


.compact-table {
  overflow-x: auto;
}

.pb-review-status {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-alt);
  color: var(--color-text-secondary);
  font: var(--text-sm);
}

.pb-review-status.warning {
  border-color: var(--color-warning-border);
  background: var(--color-warning-bg);
}

.btn-danger-text { color: var(--color-danger); }

.dialog-error { padding: 0 var(--space-6) var(--space-2); }

.pb-member-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.pb-member-item {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  cursor: pointer;
}

.pb-member-item:hover {
  background: var(--color-surface-alt);
}

.pb-member-name {
  flex: 1;
  color: var(--color-text-primary);
}



.wide-dialog {
  max-width: 720px;
}


.inline-icon {
  vertical-align: text-bottom;
}

@media (max-width: 768px) {
  .detail-grid {
    grid-template-columns: 1fr;
  }

  .action-bar,
  .action-bar .btn,
  .contract-status-card,
  .dialog-footer,
  .dialog-footer .btn {
    width: 100%;
    justify-content: center;
  }

  .contract-status-card,
  .pb-review-status {
    align-items: flex-start;
    flex-direction: column;
  }

  .contract-status-actions {
    width: 100%;
    justify-content: flex-start;
  }

}
</style>
