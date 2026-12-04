<script setup>
import { onMounted, ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { useDetaiStore } from '@/stores/detai.store'
import { useTamUngStore } from '@/stores/tamung.store'
import { useGiaHanStore } from '@/stores/giahan.store'
import { useToast } from '@/composables/useToast'
import { useConfirm } from '@/composables/useConfirm'
import { validateThuyetMinhFile, validateHoSoFile } from '@/utils/uploadValidation'
import { apiErrorMessage } from '@/utils/apiError'
import { formatVND, formatDate, formatDateTime, statusLabel, statusBadgeClass, auditActionLabel, auditNote } from '@/utils/statusConfig'
import StatusBadge from '@/components/StatusBadge.vue'
import SubmitChecklist from '@/components/SubmitChecklist.vue'
import TaiLieuList from '@/components/detai/TaiLieuList.vue'
import PhanBienDeXuatPanel from '@/components/detai/PhanBienDeXuatPanel.vue'
import CreateAdvanceModal from '@/components/tamung/CreateAdvanceModal.vue'
import CreateExtensionModal from '@/components/giahan/CreateExtensionModal.vue'
import SubmitResultReportSection from '@/components/detai/SubmitResultReportSection.vue'
import WithdrawRequestSection from '@/components/detai/WithdrawRequestSection.vue'
import CreateAdjustmentForm from '@/components/budget/CreateAdjustmentForm.vue'
import { useBudgetStore } from '@/stores/budget.store'
import {
  AlertTriangle,
  CheckCircle,
  Clock,
  Edit3,
  FileSignature,
  FileText,
  FlaskConical,
  Paperclip,
  PartyPopper,
  RotateCcw,
  Search,
  Send,
  XCircle,
} from '@lucide/vue'

const route = useRoute()
const router = useRouter()
const store = useDetaiStore()
const tamUngStore = useTamUngStore()
const giaHanStore = useGiaHanStore()
const budgetStore = useBudgetStore()
const toast = useToast()
const { confirm } = useConfirm()
const { chiTiet, loading, error, canActions, actionLoading, checklist, checklistLoading, checklistError } = storeToRefs(store)
const { list: tamUngList } = storeToRefs(tamUngStore)
const { list: giaHanList } = storeToRefs(giaHanStore)
const { list: dieuChinhList } = storeToRefs(budgetStore)

const uploading = ref(false)
const uploadingMa = ref('')
const showAdvanceModal = ref(false)
const showExtensionModal = ref(false)
const showAdjustmentForm = ref(false)

const id = computed(() => route.params.id)

onMounted(async () => {
  try {
    await store.layChiTiet(id.value)
  } catch {
    return // lỗi đã hiển thị qua store.error
  }
  // F-AD-03: checklist hồ sơ đăng ký theo Quy định hồ sơ của chương trình
  await store.layChecklist(id.value)
  if (chiTiet.value?.trangThai === 'DANG_THUC_HIEN') await taiYeuCauThucHien()
})

async function taiYeuCauThucHien() {
  await Promise.all([tamUngStore.layDanhSach(id.value), giaHanStore.layDanhSach(id.value),
    budgetStore.layDanhSach(id.value)])
}

const isDraft = computed(() => chiTiet.value?.trangThai === 'DRAFT')
const isDangThucHien = computed(() => chiTiet.value?.trangThai === 'DANG_THUC_HIEN')
const taiLieu = computed(() => chiTiet.value?.taiLieu ?? [])
const auditItems = computed(() => chiTiet.value?.auditLog ?? [])
// DRAFT: nộp theo từng biểu mẫu của checklist; sau khi nộp: hiển thị snapshot chỉ-đọc (BR-02)
const showChecklist = computed(() => isDraft.value || checklist.value?.nguonQuyDinh === 'SNAPSHOT')
// Tải thuyết minh rời: khi sửa thuyết minh theo yêu cầu, hoặc bản nháp không có checklist
const showUploadThuyetMinh = computed(() =>
  canActions.value.taiThuyetMinhDaSua || (isDraft.value && !checklist.value && !checklistLoading.value)
)
const tenBieuMau = computed(() => {
  const map = {}
  for (const item of checklist.value?.taiLieu ?? []) map[item.maBieuMau] = item.tenBieuMau
  return map
})
const yeuCauSuaTM = computed(() => chiTiet.value?.yeuCauSuaThuyetMinh ?? null)
const yeuCauBoSung = computed(() => chiTiet.value?.yeuCauBoSung ?? null)

const STEPS = [
  { key: 'DRAFT', label: 'Bản nháp', icon: Edit3 },
  { key: 'CHO_PNCKH_XEM_XET', label: 'Chờ P.NCKH', icon: Send },
  { key: 'DANG_PHAN_BIEN', label: 'Phản biện', icon: Search },
  { key: 'DANG_LAP_HOP_DONG', label: 'Hợp đồng', icon: FileSignature },
  { key: 'DANG_THUC_HIEN', label: 'Thực hiện', icon: FlaskConical },
  { key: 'HOAN_TAT', label: 'Hoàn thành', icon: CheckCircle },
]
// Trạng thái trung gian hiển thị như bước gần nhất của thanh tiến trình
const STEP_OF = {
  DANG_XEM_XET_BOI_PNCKH: 'CHO_PNCKH_XEM_XET',
  CHO_BO_SUNG_HO_SO: 'CHO_PNCKH_XEM_XET',
  CHO_CHINH_SUA_THUYET_MINH: 'DANG_PHAN_BIEN',
  CHO_NGHIEM_THU: 'DANG_THUC_HIEN',
  CHO_CHINH_SUA_SAU_NGHIEM_THU: 'DANG_THUC_HIEN',
  CHO_QUYET_TOAN: 'DANG_THUC_HIEN',
  DANG_QUYET_TOAN: 'DANG_THUC_HIEN',
}
const STATUS_ORDER = STEPS.map(s => s.key)

function getStepState(stepKey, currentStatus) {
  const stepIdx = STATUS_ORDER.indexOf(stepKey)
  const currentIdx = STATUS_ORDER.indexOf(STEP_OF[currentStatus] ?? currentStatus)
  if (currentIdx === -1 || stepIdx === -1) return ''
  if (stepIdx < currentIdx) return 'done'
  if (stepIdx === currentIdx) return 'active'
  return ''
}

function showToast(type, msg) {
  toast.add({
    severity: type === 'success' ? 'success' : 'error',
    summary: type === 'success' ? 'Thành công' : 'Lỗi',
    detail: msg,
  })
}

async function thucHien(fn, okMsg, errMsg) {
  try {
    await fn()
    if (okMsg) showToast('success', okMsg)
    return true
  } catch (e) {
    showToast('error', apiErrorMessage(e, errMsg))
    return false
  }
}

function guiHoSo() {
  return thucHien(() => store.guiHoSo(id.value), 'Hồ sơ đã được gửi tới P.NCKH để xét duyệt.', 'Không thể gửi hồ sơ.')
}

function nopLaiThuyetMinh() {
  return thucHien(() => store.nopLaiThuyetMinh(id.value),
    'Đã nộp lại thuyết minh. Đề tài quay lại vòng phản biện.', 'Không thể nộp lại thuyết minh.')
}

function themPhanBien(payload, done) {
  return thucHien(() => store.themPhanBienDeXuat(id.value, payload), 'Đã thêm người phản biện đề xuất.',
    'Không thể thêm người phản biện.').then(ok => ok && done())
}

function xoaPhanBien(pb) {
  return thucHien(() => store.xoaPhanBienDeXuat(id.value, pb.id), 'Đã xoá người phản biện đề xuất.',
    'Không thể xoá người phản biện.')
}

async function onUploadThuyetMinh(event) {
  const files = Array.from(event.target.files ?? [])
  event.target.value = ''
  if (!files.length) return
  for (const file of files) {
    const result = await validateThuyetMinhFile(file)
    if (!result.valid) { showToast('error', result.message); return }
  }
  uploading.value = true
  try {
    for (const file of files) await store.uploadFile(id.value, file, 'THUYET_MINH')
    showToast('success', 'Đã tải lên bản thuyết minh.')
  } catch (e) {
    showToast('error', apiErrorMessage(e, 'Không thể tải lên tài liệu.'))
  } finally {
    uploading.value = false
  }
}

async function onUploadBieuMau({ maBieuMau, tenBieuMau: ten, files }) {
  for (const file of files) {
    const result = await validateHoSoFile(file, ten)
    if (!result.valid) { showToast('error', result.message); return }
  }
  uploadingMa.value = maBieuMau
  try {
    for (const file of files) await store.uploadFile(id.value, file, maBieuMau)
    showToast('success', `Đã tải lên ${ten}.`)
  } catch (e) {
    showToast('error', apiErrorMessage(e, 'Không thể tải lên tài liệu.'))
  } finally {
    uploadingMa.value = ''
  }
}

function xoaTaiLieu(tl) {
  return thucHien(() => store.xoaTaiLieu(id.value, tl.id), 'Đã xoá tài liệu khỏi bản nháp.', 'Không thể xoá tài liệu.')
}

async function onAdvanceCreated(data) {
  showAdvanceModal.value = false
  showToast('success', `Đã gửi đề nghị tạm ứng đợt ${data.dotThu}.`)
  await Promise.all([store.taiLai(id.value), tamUngStore.layDanhSach(id.value)])
}

async function onExtensionCreated() {
  showExtensionModal.value = false
  showToast('success', 'Đã gửi đề nghị gia hạn tới P.NCKH.')
  await Promise.all([store.taiLai(id.value), giaHanStore.layDanhSach(id.value)])
}

async function onAdjustmentCreated() {
  showAdjustmentForm.value = false
  showToast('success', 'Đã gửi yêu cầu điều chỉnh dự toán.')
  await Promise.all([store.taiLai(id.value), budgetStore.layDanhSach(id.value)])
}

async function rutDieuChinh(adj) {
  if (!(await confirm({ title: 'Rút yêu cầu điều chỉnh', message: 'Rút yêu cầu điều chỉnh dự toán này?', confirmLabel: 'Rút yêu cầu', danger: true }))) return
  const result = await budgetStore.rutDeNghi(adj.id)
  if (!result.ok) { showToast('error', result.message); return }
  showToast('success', 'Đã rút yêu cầu điều chỉnh dự toán.')
  await store.taiLai(id.value)
}
</script>

<template>
  <div>
    <button class="btn btn-ghost btn-sm mb-4" @click="router.push('/gv/de-tai')">← Quay lại danh sách</button>

    <div v-if="loading && !chiTiet" class="detail-loading">
      <div class="skeleton" style="height: 48px; border-radius: 8px"></div>
      <div class="skeleton" style="height: 200px; border-radius: 8px"></div>
      <div class="skeleton" style="height: 120px; border-radius: 8px"></div>
    </div>

    <div v-else-if="error" class="alert alert-danger flex items-center gap-2" role="alert">
      <XCircle :size="16" /> {{ error }}
    </div>

    <template v-else-if="chiTiet">
      <div class="page-header mb-4">
        <div class="page-header-left">
          <div class="flex items-center gap-3 mb-2">
            <StatusBadge :status="chiTiet.trangThai" />
            <span class="mono text-sm text-muted">{{ chiTiet.maSo || 'Chưa có mã số' }}</span>
          </div>
          <h1 class="page-title">{{ chiTiet.tenDeTai }}</h1>
          <p v-if="chiTiet.kyNckh || chiTiet.chuongTrinh" class="page-subtitle">
            <template v-if="chiTiet.chuongTrinh">Chương trình: {{ chiTiet.chuongTrinh }}</template>
            <template v-if="chiTiet.chuongTrinh && chiTiet.kyNckh"> · </template>
            <template v-if="chiTiet.kyNckh">Kỳ NCKH: {{ chiTiet.kyNckh }}</template>
          </p>
        </div>
        <div class="action-bar">
          <button
            v-if="canActions.boSungHoSo"
            class="btn btn-secondary flex items-center gap-2"
            @click="router.push(`/gv/de-tai/${chiTiet.id}/bo-sung`)"
          >
            <Paperclip :size="16" /> Bổ sung hồ sơ
          </button>
          <button
            v-if="canActions.xemHopDong"
            class="btn btn-secondary flex items-center gap-2"
            @click="router.push(`/gv/de-tai/${chiTiet.id}/hop-dong`)"
          >
            <FileText :size="16" /> Xem hợp đồng
          </button>
          <button
            v-if="isDraft"
            class="btn btn-primary flex items-center gap-2"
            :disabled="actionLoading.guiHoSo || !canActions.guiHoSo"
            :title="canActions.guiHoSo ? '' : 'Hoàn thành các mục trong Điều kiện nộp hồ sơ trước khi gửi'"
            @click="guiHoSo"
          >
            <span v-if="actionLoading.guiHoSo" class="spinner" style="width:14px;height:14px;border-width:2px"></span>
            <Send v-else :size="16" /> Gửi hồ sơ tới P.NCKH
          </button>
          <button
            v-if="chiTiet.trangThai === 'CHO_CHINH_SUA_THUYET_MINH'"
            class="btn btn-primary flex items-center gap-2"
            :disabled="actionLoading.nopLaiThuyetMinh || !canActions.nopLaiThuyetMinh"
            :title="canActions.nopLaiThuyetMinh ? '' : 'Tải lên thuyết minh đã chỉnh sửa trước khi nộp lại'"
            @click="nopLaiThuyetMinh"
          >
            <span v-if="actionLoading.nopLaiThuyetMinh" class="spinner" style="width:14px;height:14px;border-width:2px"></span>
            <RotateCcw v-else :size="16" /> Nộp lại thuyết minh
          </button>
        </div>
      </div>

      <div v-if="isDraft && checklist && !checklist.daDuDieuKien" class="warning-banner mb-4 flex gap-3">
        <AlertTriangle class="shrink-0" :size="20" />
        <div>
          <strong>Hồ sơ chưa đủ điều kiện:</strong> Hoàn thành các mục trong "Điều kiện nộp hồ sơ" trước khi gửi.
        </div>
      </div>

      <div v-if="yeuCauBoSung" class="warning-banner mb-4 flex gap-3">
        <AlertTriangle class="shrink-0" :size="20" />
        <div>
          <strong>P.NCKH yêu cầu bổ sung hồ sơ</strong>
          <template v-if="yeuCauBoSung.deadlinePhanHoi"> — hạn {{ formatDate(yeuCauBoSung.deadlinePhanHoi) }}</template>
          <p class="feedback-text">{{ yeuCauBoSung.noiDung }}</p>
          <button
            v-if="canActions.boSungHoSo"
            class="btn-link"
            @click="router.push(`/gv/de-tai/${chiTiet.id}/bo-sung`)"
          >
            Bổ sung ngay →
          </button>
        </div>
      </div>

      <div v-if="yeuCauSuaTM" class="warning-banner mb-4 flex gap-3">
        <AlertTriangle class="shrink-0" :size="20" />
        <div>
          <strong>P.NCKH yêu cầu chỉnh sửa thuyết minh</strong>
          <template v-if="yeuCauSuaTM.deadlinePhanHoi"> — hạn nộp lại {{ formatDate(yeuCauSuaTM.deadlinePhanHoi) }}</template>
          <p class="feedback-text">{{ yeuCauSuaTM.noiDung }}</p>
          <p class="feedback-text">Tải lên bản thuyết minh đã sửa ở mục bên dưới rồi bấm "Nộp lại thuyết minh".</p>
        </div>
      </div>

      <div v-if="chiTiet.trangThai === 'DANG_LAP_HOP_DONG' && canActions.dongYHopDong" class="info-banner mb-4 flex gap-3">
        <PartyPopper class="shrink-0" :size="20" />
        <div>
          <strong>Dự thảo hợp đồng đã sẵn sàng.</strong> Vui lòng xem và phản hồi hợp đồng.
          <button class="btn-link ml-1" @click="router.push(`/gv/de-tai/${chiTiet.id}/hop-dong`)">
            Xem hợp đồng →
          </button>
        </div>
      </div>

      <div class="status-stepper mb-6">
        <div
          v-for="step in STEPS"
          :key="step.key"
          class="stepper-step"
          :class="getStepState(step.key, chiTiet.trangThai)"
        >
          <div class="stepper-dot"><component :is="step.icon" :size="16" /></div>
          <div class="stepper-label">{{ step.label }}</div>
        </div>
      </div>

      <div class="detail-layout">
        <div class="detail-main">
          <div class="card mb-4">
            <div class="card-header">
              <h3 class="card-title">Mô tả & tóm tắt</h3>
            </div>
            <div class="card-body">
              <p v-if="chiTiet.moTa" class="detail-text">{{ chiTiet.moTa }}</p>
              <p v-else class="text-muted" style="font-style:italic">Chưa có mô tả.</p>
            </div>
          </div>

          <div class="card mb-4">
            <div class="card-header">
              <h3 class="card-title">Thuyết minh & tài liệu</h3>
            </div>
            <div class="card-body">
              <div v-if="checklistError && isDraft" class="alert alert-danger mb-4" role="alert">{{ checklistError }}</div>
              <SubmitChecklist
                v-if="showChecklist && (checklist || checklistLoading)"
                class="mb-4"
                :checklist="checklist"
                :loading="checklistLoading && !checklist"
                :editable="isDraft"
                :uploading-ma="uploadingMa"
                @upload="onUploadBieuMau"
              />
              <div v-if="showUploadThuyetMinh" class="upload-panel mb-4">
                <div>
                  <div class="upload-title">{{ isDraft ? 'Bản thuyết minh đề tài' : 'Thuyết minh đã chỉnh sửa' }}</div>
                  <p class="upload-desc">Tải lên file PDF hoặc DOCX, tối đa 20MB/file.</p>
                </div>
                <label class="btn btn-secondary flex items-center gap-2" :class="{ disabled: uploading }">
                  <span v-if="uploading" class="spinner" style="width:14px;height:14px;border-width:2px"></span>
                  <Paperclip v-else :size="16" />
                  {{ uploading ? 'Đang tải...' : 'Chọn file' }}
                  <input type="file" accept=".pdf,.docx" multiple hidden :disabled="uploading" @change="onUploadThuyetMinh" />
                </label>
              </div>

              <TaiLieuList
                :items="taiLieu"
                :ten-loai="tenBieuMau"
                :can-delete="!!canActions.xoaTaiLieu"
                @delete="xoaTaiLieu"
              />
            </div>
          </div>

          <div v-if="isDraft || chiTiet.phanBienDeXuat?.length" class="card mb-4">
            <div class="card-header">
              <h3 class="card-title">Người phản biện đề xuất</h3>
            </div>
            <div class="card-body">
              <PhanBienDeXuatPanel
                :items="chiTiet.phanBienDeXuat ?? []"
                :editable="isDraft"
                :busy="!!actionLoading.phanBienDeXuat"
                :toi-thieu="isDraft ? (checklist?.phanBienDeXuatToiThieu ?? null) : null"
                @add="themPhanBien"
                @remove="xoaPhanBien"
              />
            </div>
          </div>

          <!-- ── GĐ 1.7: Tạm ứng ───────────────────────────────── -->
          <div v-if="isDangThucHien" class="card mb-4">
            <div class="card-header">
              <h3 class="card-title">Tạm ứng kinh phí</h3>
              <button
                v-if="canActions.taoTamUng"
                class="btn btn-primary btn-sm flex items-center gap-2"
                @click="showAdvanceModal = true"
              >
                + Tạo đề nghị
              </button>
              <span v-else class="reason-hint">Đang có đề nghị chờ Kế toán duyệt.</span>
            </div>
            <div class="card-body">
              <div v-if="tamUngStore.error" class="alert alert-danger" role="alert">{{ tamUngStore.error }}</div>
              <div v-else-if="tamUngStore.loading" class="skeleton" style="height:48px;border-radius:6px" />
              <div v-else-if="!tamUngList.length" class="empty-docs">
                <span>Chưa có đề nghị tạm ứng nào.</span>
              </div>
              <div v-else>
                <div v-for="a in tamUngList" :key="a.id" class="advance-row">
                  <div class="advance-row-left">
                    <span class="advance-dot">Đợt {{ a.dotThu }}</span>
                    <span class="advance-amount mono">{{ formatVND(a.amount) }}</span>
                    <span v-if="a.purpose" class="advance-purpose">{{ a.purpose }}</span>
                    <span v-if="a.feedback" class="advance-purpose muted">Phản hồi: {{ a.feedback }}</span>
                  </div>
                  <div class="advance-row-right">
                    <span class="badge" :class="statusBadgeClass(a.status)">{{ statusLabel(a.status) }}</span>
                    <span class="advance-date mono">{{ formatDateTime(a.createdAt) }}</span>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- ── GĐ 1.7: Gia hạn ───────────────────────────────── -->
          <div v-if="isDangThucHien" class="card mb-4">
            <div class="card-header">
              <h3 class="card-title">Gia hạn thực hiện</h3>
              <button
                v-if="canActions.taoGiaHan"
                class="btn btn-secondary btn-sm"
                @click="showExtensionModal = true"
              >
                + Tạo đề nghị
              </button>
              <span v-else class="reason-hint">Đang có đề nghị gia hạn chờ P.NCKH duyệt.</span>
            </div>
            <div class="card-body">
              <div v-if="giaHanStore.error" class="alert alert-danger" role="alert">{{ giaHanStore.error }}</div>
              <div v-else-if="giaHanStore.loading" class="skeleton" style="height:48px;border-radius:6px" />
              <div v-else-if="!giaHanList.length" class="empty-docs">
                <span>Chưa có yêu cầu gia hạn nào.</span>
              </div>
              <div v-else>
                <div v-for="e in giaHanList" :key="e.id" class="advance-row">
                  <div class="advance-row-left">
                    <span class="advance-purpose">
                      {{ formatDate(e.previousEndDate) }} → {{ formatDate(e.approvedEndDate ?? e.proposedEndDate) }}
                    </span>
                    <span v-if="e.reason" class="advance-purpose muted">{{ e.reason }}</span>
                    <span v-if="e.feedback" class="advance-purpose muted">Phản hồi: {{ e.feedback }}</span>
                  </div>
                  <div class="advance-row-right">
                    <span class="badge" :class="statusBadgeClass(e.status)">{{ statusLabel(e.status) }}</span>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- ── GĐ 1.7b: Điều chỉnh dự toán ───────────────────── -->
          <div v-if="isDangThucHien" class="card mb-4">
            <div class="card-header">
              <h3 class="card-title">Điều chỉnh dự toán</h3>
              <button
                v-if="canActions.dieuChinhDuToan && !showAdjustmentForm"
                class="btn btn-secondary btn-sm"
                @click="showAdjustmentForm = true"
              >
                + Tạo yêu cầu
              </button>
              <span v-else-if="!canActions.dieuChinhDuToan" class="reason-hint">Đang có yêu cầu điều chỉnh chờ P.NCKH duyệt.</span>
            </div>
            <div class="card-body">
              <p class="text-muted text-sm">
                Dự toán hiện hành: phiên bản {{ chiTiet.budgetProposalVersion ?? '—' }}
                · tổng {{ formatVND(chiTiet.budgetTotal) }}
              </p>
              <Transition name="slide-down">
                <CreateAdjustmentForm
                  v-if="showAdjustmentForm"
                  :topic-id="chiTiet.id"
                  :based-on-version="chiTiet.budgetProposalVersion ?? 0"
                  @success="onAdjustmentCreated"
                  @cancel="showAdjustmentForm = false"
                />
              </Transition>
              <div v-if="budgetStore.error" class="alert alert-danger mt-3" role="alert">{{ budgetStore.error }}</div>
              <div v-else-if="dieuChinhList.length" class="mt-3">
                <div v-for="adj in dieuChinhList" :key="adj.id" class="advance-row">
                  <div class="advance-row-left">
                    <span class="advance-purpose">
                      Dựa trên phiên bản {{ adj.basedOnVersion }} · chênh lệch
                      {{ Number(adj.chenhLech) >= 0 ? '+' : '' }}{{ formatVND(adj.chenhLech) }}
                    </span>
                    <span class="advance-purpose muted">{{ adj.reason }}</span>
                    <span v-if="adj.feedback" class="advance-purpose muted">Phản hồi: {{ adj.feedback }}</span>
                  </div>
                  <div class="advance-row-right">
                    <span class="badge" :class="statusBadgeClass(adj.status)">{{ statusLabel(adj.status) }}</span>
                    <button
                      v-if="adj.status === 'PENDING'"
                      class="btn btn-ghost btn-sm"
                      :disabled="!!budgetStore.actionLoading[adj.id]"
                      @click="rutDieuChinh(adj)"
                    >Rút</button>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- ── GĐ 1.7: Báo cáo kết quả ──────────────────────── -->
          <div v-if="isDangThucHien" class="card mb-4">
            <div class="card-header">
              <h3 class="card-title">Báo cáo kết quả</h3>
            </div>
            <div class="card-body">
              <SubmitResultReportSection
                :topic-id="chiTiet.id"
                :can-submit="!!canActions.nopBaoCao"
                :da-nop="!!chiTiet.baoCaoDaNop"
                :yeu-cau-bo-sung="chiTiet.yeuCauBoSungNghiemThu"
                @submitted="showToast('success', 'Đã nộp báo cáo. P.NCKH sẽ xem xét đủ điều kiện nghiệm thu.')"
              />
            </div>
          </div>

          <!-- ── F-GV-13: Rút đề tài ───────────────────────────── -->
          <div v-if="canActions.rutDeTai || chiTiet.withdrawRequest" class="card mb-4">
            <div class="card-header">
              <h3 class="card-title" style="color: var(--color-error-text)">Rút đề tài</h3>
            </div>
            <div class="card-body">
              <WithdrawRequestSection
                :topic-id="chiTiet.id"
                :can-request="!!canActions.rutDeTai"
                :existing-withdraw="chiTiet.withdrawRequest ?? null"
                @created="store.taiLai(chiTiet.id)"
              />
            </div>
          </div>

          <div class="card">
            <div class="card-header">
              <h3 class="card-title">Lịch sử xử lý</h3>
            </div>
            <div class="card-body">
              <div v-if="auditItems.length" class="timeline">
                <div v-for="(ev, i) in auditItems" :key="i" class="timeline-item">
                  <div class="timeline-dot active">{{ i === 0 ? '●' : '○' }}</div>
                  <div class="timeline-body">
                    <div class="timeline-title">{{ auditActionLabel(ev.action) }}</div>
                    <div class="timeline-time">
                      {{ ev.actor || 'Hệ thống' }} · {{ formatDateTime(ev.createdAt) }}
                      <template v-if="ev.sangTrangThai && ev.sangTrangThai !== ev.tuTrangThai">
                        · {{ statusLabel(ev.tuTrangThai) }} → {{ statusLabel(ev.sangTrangThai) }}
                      </template>
                    </div>
                    <div v-if="auditNote(ev.ghiChu)" class="timeline-note">{{ auditNote(ev.ghiChu) }}</div>
                  </div>
                </div>
              </div>
              <div v-else class="empty-docs">
                <Clock :size="24" />
                <span>Chưa có lịch sử xử lý.</span>
              </div>
            </div>
          </div>
        </div>

        <div class="detail-sidebar">
          <div class="card mb-4">
            <div class="card-header">
              <h3 class="card-title">Thông tin đề tài</h3>
            </div>
            <div class="card-body" style="padding: 0">
              <dl class="info-dl">
                <div class="info-row"><dt>Mã số</dt><dd class="mono">{{ chiTiet.maSo || '—' }}</dd></div>
                <div class="info-row"><dt>Kỳ NCKH</dt><dd>{{ chiTiet.kyNckh || '—' }}</dd></div>
                <div class="info-row"><dt>Lĩnh vực</dt><dd>{{ chiTiet.linhVuc || '—' }}</dd></div>
                <div class="info-row"><dt>Đơn vị</dt><dd>{{ chiTiet.donVi || '—' }}</dd></div>
                <template v-if="chiTiet.ngayBatDau">
                  <div class="info-row">
                    <dt>Thời gian</dt>
                    <dd>{{ formatDate(chiTiet.ngayBatDau) }} – {{ formatDate(chiTiet.ngayKetThuc) }}
                      <template v-if="chiTiet.thoiGianThucHien"> ({{ chiTiet.thoiGianThucHien }} tháng)</template>
                    </dd>
                  </div>
                  <div class="info-row"><dt>Kinh phí</dt><dd class="mono">{{ formatVND(chiTiet.kinhPhi) }}</dd></div>
                  <div class="info-row"><dt>Đã tạm ứng</dt><dd class="mono">{{ formatVND(chiTiet.tongTamUngDaGiaiNgan) }}</dd></div>
                </template>
                <div class="info-row"><dt>Ngày tạo</dt><dd>{{ formatDate(chiTiet.createdAt) }}</dd></div>
                <div class="info-row"><dt>Cập nhật</dt><dd>{{ formatDate(chiTiet.updatedAt) }}</dd></div>
              </dl>
            </div>
          </div>
        </div>
      </div>
    </template>

    <Teleport to="body">
      <CreateAdvanceModal
        v-if="showAdvanceModal && chiTiet"
        :topic-id="Number(chiTiet.id)"
        :kinh-phi="Number(chiTiet.kinhPhi ?? 0)"
        :da-giai-ngan="Number(chiTiet.tongTamUngDaGiaiNgan ?? 0)"
        :max-rate="Number(chiTiet.hopDong?.tyLeTamUng ?? 0)"
        @close="showAdvanceModal = false"
        @success="onAdvanceCreated"
      />
      <CreateExtensionModal
        v-if="showExtensionModal && chiTiet"
        :topic-id="Number(chiTiet.id)"
        :ngay-ket-thuc-hop-dong="chiTiet.ngayKetThuc"
        @close="showExtensionModal = false"
        @success="onExtensionCreated"
      />
    </Teleport>
  </div>
</template>

<style scoped>
.action-bar {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.detail-loading {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.detail-main,
.detail-sidebar {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.detail-text {
  font: var(--text-body-lg);
  color: var(--color-text-secondary);
  white-space: pre-wrap;
  line-height: 1.7;
}

.upload-panel {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface-alt);
}

.upload-title {
  font: var(--text-h4);
  color: var(--color-text-primary);
}

.upload-desc {
  font: var(--text-sm);
  color: var(--color-text-muted);
  margin-top: 2px;
}








.empty-docs {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  min-height: 88px;
  color: var(--color-text-muted);
  font: var(--text-body);
  text-align: center;
}

.info-dl {
  display: flex;
  flex-direction: column;
}

.info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--space-3) var(--space-5);
  border-bottom: 1px solid var(--color-border);
  gap: var(--space-3);
}

.info-row:last-child {
  border-bottom: none;
}

.info-row dt {
  font: var(--text-sm);
  color: var(--color-text-muted);
  white-space: nowrap;
}

.info-row dd {
  font: var(--text-body);
  color: var(--color-text-primary);
  text-align: right;
}

.sidebar-actions {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.btn-link {
  background: none;
  border: none;
  cursor: pointer;
  color: var(--color-accent);
  font: inherit;
  font-weight: 600;
  padding: 0;
}

.btn-link:hover {
  color: var(--color-accent-hover);
}

.disabled {
  opacity: 0.7;
  pointer-events: none;
}



@media (max-width: 768px) {
  .upload-panel {
    align-items: stretch;
    flex-direction: column;
  }

  .action-bar {
    width: 100%;
  }

  .action-bar .btn {
    width: 100%;
    justify-content: center;
  }
}
.advance-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-3) 0;
  border-bottom: 1px solid var(--color-border);
}
.advance-row:last-child { border-bottom: none; }
.advance-row-left { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.advance-row-right { display: flex; align-items: center; gap: var(--space-2); flex-shrink: 0; }
.advance-dot { font-size: 11px; font-weight: 700; color: var(--color-accent); }
.advance-amount { font-family: var(--font-mono); font-size: 14px; font-weight: 600; color: var(--color-text-primary); }
.advance-purpose { font: var(--text-sm); color: var(--color-text-secondary); }
.advance-purpose.muted { color: var(--color-text-muted); }
.advance-date { font-size: 11px; color: var(--color-text-muted); }
.reason-hint { font: var(--text-sm); color: var(--color-text-muted); font-style: italic; }
.feedback-text { margin: var(--space-1) 0 0; white-space: pre-wrap; }
.timeline-note { font: var(--text-sm); color: var(--color-text-secondary); margin-top: 2px; white-space: pre-wrap; }

</style>
