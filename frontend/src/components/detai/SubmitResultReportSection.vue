<script setup>
/**
 * GĐ 1.7 — GV nộp báo cáo kết quả: file báo cáo (bắt buộc) + minh chứng (tuỳ chọn), multipart tới
 * POST /topics/{id}/result-reports. Phòng NCKH sau đó xác nhận đủ điều kiện nghiệm thu hoặc yêu cầu bổ sung.
 */
import { ref } from 'vue'
import { FileCheck2, Upload, CheckCircle, AlertTriangle } from '@lucide/vue'
import { useDetaiStore } from '@/stores/detai.store'
import { validateResultFile } from '@/utils/uploadValidation'
import { apiErrorMessage } from '@/utils/apiError'
import { formatDateTime } from '@/utils/statusConfig'

const props = defineProps({
  topicId: { type: [Number, String], required: true },
  canSubmit: { type: Boolean, default: false },
  daNop: { type: Boolean, default: false },
  /** Yêu cầu bổ sung hồ sơ nghiệm thu đang mở (FeedbackInfo) — null nếu không có. */
  yeuCauBoSung: { type: Object, default: null },
})
const emit = defineEmits(['submitted'])
const store = useDetaiStore()

const reportFile = ref(null)
const evidenceFiles = ref([])
const loading = ref(false)
const error = ref(null)
const reportInput = ref(null)
const evidenceInput = ref(null)

async function onReport(e) {
  const f = e.target.files?.[0] ?? null
  error.value = null
  if (f) {
    const r = await validateResultFile(f)
    if (!r.valid) { error.value = r.message; e.target.value = ''; return }
  }
  reportFile.value = f
}

async function onEvidence(e) {
  const files = Array.from(e.target.files ?? [])
  error.value = null
  for (const f of files) {
    const r = await validateResultFile(f, { evidence: true })
    if (!r.valid) { error.value = r.message; e.target.value = ''; return }
  }
  evidenceFiles.value = files
}

async function submit() {
  if (!reportFile.value) { error.value = 'Vui lòng chọn file báo cáo kết quả.'; return }
  loading.value = true; error.value = null
  try {
    await store.nopBaoCao(props.topicId, { reportFile: reportFile.value, evidenceFiles: evidenceFiles.value })
    reportFile.value = null
    evidenceFiles.value = []
    if (reportInput.value) reportInput.value.value = ''
    if (evidenceInput.value) evidenceInput.value.value = ''
    emit('submitted')
  } catch (e) {
    error.value = apiErrorMessage(e, 'Không thể nộp báo cáo kết quả.')
  } finally { loading.value = false }
}
</script>

<template>
  <div class="rr-section">
    <div v-if="yeuCauBoSung" class="alert alert-warning rr-alert">
      <AlertTriangle :size="18" class="shrink-0" />
      <div>
        <strong>P.NCKH yêu cầu bổ sung hồ sơ nghiệm thu</strong>
        <span class="rr-time">({{ formatDateTime(yeuCauBoSung.createdAt) }})</span>
        <p class="rr-feedback">{{ yeuCauBoSung.noiDung }}</p>
      </div>
    </div>

    <div v-if="daNop && !yeuCauBoSung" class="alert alert-success rr-alert">
      <CheckCircle :size="18" class="shrink-0" />
      <div>
        <strong>Đã nộp báo cáo kết quả.</strong>
        P.NCKH đang xem xét và xác nhận đủ điều kiện nghiệm thu. Bạn có thể nộp lại bản cập nhật nếu cần.
      </div>
    </div>

    <form v-if="canSubmit" class="rr-form" @submit.prevent="submit">
      <div class="rr-header">
        <FileCheck2 :size="18" />
        <span class="rr-title">{{ daNop ? 'Nộp lại báo cáo kết quả' : 'Nộp báo cáo kết quả' }}</span>
      </div>
      <label class="form-group">
        <span class="form-label">File báo cáo (PDF/DOCX, ≤ 20MB) <span class="required">*</span></span>
        <input ref="reportInput" type="file" accept=".pdf,.docx" class="form-input" @change="onReport" />
      </label>
      <label class="form-group">
        <span class="form-label">Minh chứng (tuỳ chọn, nhiều file: PDF/DOCX/XLSX/JPG/PNG)</span>
        <input ref="evidenceInput" type="file" multiple accept=".pdf,.docx,.xlsx,.jpg,.jpeg,.png" class="form-input" @change="onEvidence" />
      </label>
      <div v-if="error" class="form-error" role="alert">{{ error }}</div>
      <div class="rr-actions">
        <button type="submit" class="btn btn-primary flex items-center gap-2" :disabled="loading || !reportFile">
          <span v-if="loading" class="spinner" style="width:14px;height:14px;border-width:2px" />
          <Upload v-else :size="16" />
          {{ loading ? 'Đang nộp...' : 'Nộp báo cáo' }}
        </button>
      </div>
    </form>

    <p v-else-if="!daNop" class="rr-inactive">Chỉ nộp báo cáo khi đề tài đang thực hiện.</p>
  </div>
</template>

<style scoped>
.rr-section { display: flex; flex-direction: column; gap: var(--space-3); }
.rr-alert { display: flex; gap: var(--space-2); align-items: flex-start; }
.rr-time { font: var(--text-caption); margin-left: var(--space-1); }
.rr-feedback { margin: var(--space-1) 0 0; white-space: pre-wrap; }
.rr-form { display: flex; flex-direction: column; gap: var(--space-2); }
.rr-header { display: flex; align-items: center; gap: var(--space-2); color: var(--color-accent); }
.rr-title { font: var(--text-body); font-weight: 600; color: var(--color-text-primary); }
.rr-actions { display: flex; justify-content: flex-end; }
.rr-inactive { font: var(--text-sm); color: var(--color-text-muted); margin: 0; }
</style>
