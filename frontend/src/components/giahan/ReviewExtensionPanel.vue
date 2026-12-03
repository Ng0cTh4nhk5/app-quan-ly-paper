<script setup>
/**
 * Panel duyệt đề nghị gia hạn (P.NCKH).
 * Duyệt: chọn ngày kết thúc mới (mặc định = ngày GV đề xuất, phải sau ngày kết thúc hiện tại).
 * Từ chối: bắt buộc nhập lý do (BR-14).
 */
import { ref, computed } from 'vue'
import { formatDate } from '@/utils/statusConfig'
import { validateLyDo } from '@/utils/formRules'
import { CheckCircle, XCircle } from '@lucide/vue'

const props = defineProps({
  extension: { type: Object, required: true },
  loading: { type: Boolean, default: false },
})
const emit = defineEmits(['approve', 'reject'])

const newEndDate = ref(props.extension?.proposedEndDate ?? '')
const feedback = ref('')
const showReject = ref(false)
const localError = ref('')

/** Ngày sớm nhất được chọn: ngày sau ngày kết thúc hiện tại. */
const minDate = computed(() => {
  const prev = props.extension?.previousEndDate
  if (!prev) return ''
  const d = new Date(prev)
  d.setDate(d.getDate() + 1)
  return d.toISOString().slice(0, 10)
})

function onApprove() {
  localError.value = ''
  if (!newEndDate.value) {
    localError.value = 'Vui lòng chọn ngày kết thúc được duyệt.'
    return
  }
  if (minDate.value && newEndDate.value < minDate.value) {
    localError.value = 'Ngày kết thúc mới phải sau ngày kết thúc hiện tại.'
    return
  }
  emit('approve', { newEndDate: newEndDate.value })
}

function onReject() {
  localError.value = validateLyDo(feedback.value, 'Lý do từ chối')
  if (localError.value) return
  emit('reject', { feedback: feedback.value.trim() })
}
</script>

<template>
  <div class="review-panel">
    <dl class="info-grid">
      <div><dt>Ngày kết thúc hiện tại</dt><dd class="mono">{{ formatDate(extension.previousEndDate) }}</dd></div>
      <div><dt>Ngày GV đề xuất</dt><dd class="mono">{{ formatDate(extension.proposedEndDate) }}</dd></div>
      <div class="span-2"><dt>Lý do</dt><dd>{{ extension.reason || '—' }}</dd></div>
    </dl>

    <div class="form-group">
      <label class="form-label" :for="'nd-' + extension.id">
        Ngày kết thúc được duyệt <span class="required">*</span>
      </label>
      <input :id="'nd-' + extension.id" v-model="newEndDate" type="date" class="form-input" :min="minDate" />
      <p v-if="newEndDate && newEndDate !== extension.proposedEndDate" class="text-sm text-muted">
        Ngày duyệt khác ngày giảng viên đề xuất.
      </p>
    </div>

    <div v-if="localError" class="alert alert-danger" role="alert">{{ localError }}</div>

    <div class="action-row">
      <button class="btn btn-success" :disabled="loading" @click="onApprove">
        <CheckCircle :size="16" /> Duyệt
      </button>
      <button class="btn btn-secondary" :disabled="loading" @click="showReject = !showReject; localError = ''">
        <XCircle :size="16" /> Từ chối
      </button>
    </div>

    <div v-if="showReject" class="reject-panel">
      <div class="form-group">
        <label class="form-label" :for="'fb-' + extension.id">Lý do từ chối <span class="required">*</span></label>
        <textarea
          :id="'fb-' + extension.id"
          v-model="feedback"
          class="form-textarea"
          rows="3"
          maxlength="2000"
          placeholder="Nêu lý do từ chối đề nghị gia hạn..."
        ></textarea>
      </div>
      <button class="btn btn-danger" :disabled="loading" @click="onReject">Xác nhận từ chối</button>
    </div>
  </div>
</template>

<style scoped>
.review-panel {
  border-top: 1px solid var(--color-border);
  padding: var(--space-4);
  background: var(--color-surface-alt);
  display: flex; flex-direction: column; gap: var(--space-3);
}
.info-grid { display: grid; grid-template-columns: 1fr 1fr; gap: var(--space-3); margin: 0; }
.info-grid .span-2 { grid-column: span 2; }
.info-grid dt { font: var(--text-caption); color: var(--color-text-muted); }
.info-grid dd { font: var(--text-body); color: var(--color-text-primary); margin: 0; }
.action-row { display: flex; gap: var(--space-2); flex-wrap: wrap; }
.reject-panel { display: flex; flex-direction: column; align-items: flex-start; }
.reject-panel .form-group { width: 100%; }
.mono { font-family: var(--font-mono); }
</style>
