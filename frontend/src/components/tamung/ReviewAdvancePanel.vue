<script setup>
/**
 * ReviewAdvancePanel.vue — Panel Kế toán duyệt/từ chối đề nghị tạm ứng.
 *
 * Design System: QLNCKH Profile 2 (Slate & Teal)
 * Finance module tone: Neon Cyan #06B6D4 (per module-color-mapping)
 * BR-14: Feedback bắt buộc khi từ chối — dialog không được đóng nếu trống.
 */
import { ref, computed } from 'vue'
import { useTamUngStore } from '@/stores/tamung.store'
import { formatVND, formatDateTime } from '@/utils/statusConfig'
import { CheckCircle, XCircle, AlertCircle, Clock, User } from '@lucide/vue'

const props = defineProps({
  advance: { type: Object, required: true },  // AdvanceResponse
})
const emit = defineEmits(['done'])

const store    = useTamUngStore()
const feedback = ref('')
const mode     = ref(null)   // null | 'APPROVE' | 'REJECT'
const error    = ref(null)

const isLoading = computed(() => store.actionLoading[props.advance.id])

function startApprove() { mode.value = 'APPROVE'; feedback.value = ''; error.value = null }
function startReject()  { mode.value = 'REJECT';  feedback.value = ''; error.value = null }
function cancel()       { mode.value = null; error.value = null }

async function confirm() {
  error.value = null

  if (mode.value === 'REJECT' && !feedback.value.trim()) {
    error.value = 'Vui lòng nhập lý do từ chối. (BR-14)' // BR-14: rejection must have reason
    return
  }

  const result = await store.duyetDeNghi(props.advance.id, {
    decision: mode.value === 'APPROVE' ? 'APPROVED' : 'REJECTED',
    feedback: feedback.value.trim() || undefined,
  })

  if (result.ok) {
    emit('done', result.data)
  } else {
    error.value = result.message
  }
}
</script>

<template>
  <div class="review-panel">

    <!-- Advance info header -->
    <div class="advance-header">
      <div class="advance-meta">
        <span class="overline">ĐỢT {{ advance.dotThu }}</span>
        <span class="amount mono">{{ formatVND(advance.amount) }}</span>
      </div>
      <div class="advance-detail">
        <span v-if="advance.purpose" class="purpose">{{ advance.purpose }}</span>
        <span class="date-row">
          <Clock :size="12" style="stroke-width:1.75" />
          {{ formatDateTime(advance.createdAt) }}
        </span>
      </div>
    </div>

    <!-- Action buttons — initial state -->
    <div v-if="!mode" class="action-row">
      <button class="btn-approve" @click="startApprove">
        <CheckCircle :size="16" style="stroke-width:1.75" />
        Duyệt giải ngân
      </button>
      <button class="btn-reject" @click="startReject">
        <XCircle :size="16" style="stroke-width:1.75" />
        Từ chối
      </button>
    </div>

    <!-- Confirm approve -->
    <div v-else-if="mode === 'APPROVE'" class="confirm-box confirm-approve">
      <div class="confirm-msg">
        <CheckCircle :size="16" style="stroke-width:1.75; color: var(--color-success-text)" />
        <span>Xác nhận giải ngân <strong class="mono">{{ formatVND(advance.amount) }}</strong>?</span>
      </div>
      <div class="confirm-actions">
        <button class="btn-ghost-sm" @click="cancel">Hủy</button>
        <button class="btn-approve-confirm" :disabled="isLoading" @click="confirm">
          <span v-if="isLoading" class="spinner-sm" />
          <span v-else>Xác nhận duyệt</span>
        </button>
      </div>
    </div>

    <!-- Confirm reject + feedback -->
    <div v-else-if="mode === 'REJECT'" class="confirm-box confirm-reject">
      <label class="field-label">
        Lý do từ chối <span class="required">*</span>
      </label>
      <textarea
        v-model="feedback"
        class="field-textarea"
        rows="3"
        placeholder="Nhập lý do từ chối rõ ràng (bắt buộc)..."
        :class="{ 'input-error': error }"
      />
      <p v-if="error" class="err-hint">
        <AlertCircle :size="12" style="stroke-width:1.75; display:inline; vertical-align:middle" />
        {{ error }}
      </p>
      <div class="confirm-actions">
        <button class="btn-ghost-sm" @click="cancel">Hủy</button>
        <button class="btn-reject-confirm" :disabled="isLoading" @click="confirm">
          <span v-if="isLoading" class="spinner-sm" />
          <span v-else>Xác nhận từ chối</span>
        </button>
      </div>
    </div>

  </div>
</template>

<style scoped>
/* Finance module tone: Cyan per module-color-mapping */
.review-panel {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  overflow: hidden;
}

.advance-header {
  padding: var(--sp-4);
  border-bottom: 1px solid var(--color-border);
  background: oklch(0.97 0.02 210 / 0.4); /* Cyan tint — Finance module */
  display: flex; flex-direction: column; gap: var(--sp-2);
}
.advance-meta { display: flex; align-items: baseline; gap: var(--sp-3); }
.overline {
  font-size: 10px; font-weight: 700; letter-spacing: 0.1em;
  text-transform: uppercase; color: var(--color-text-muted);
}
.amount { font-family: var(--font-mono); font-size: 18px; font-weight: 600; color: var(--color-text-primary); }
.advance-detail { display: flex; flex-direction: column; gap: var(--sp-1); }
.purpose { font: var(--text-body); color: var(--color-text-secondary); }
.date-row { display: flex; align-items: center; gap: 4px; font: var(--text-sm); color: var(--color-text-muted); }

/* Action row */
.action-row { display: flex; gap: var(--sp-3); padding: var(--sp-4); }

.btn-approve {
  flex: 1; display: flex; align-items: center; justify-content: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-4);
  background: var(--color-success-bg);
  color: var(--color-success-text);
  border: 1px solid var(--color-success-border);
  border-radius: var(--radius-md);
  font: var(--text-body); font-weight: 500;
  cursor: pointer; min-height: 40px;
  transition: filter var(--transition-fast), transform 150ms ease;
}
.btn-approve:hover { filter: brightness(0.96); }
.btn-approve:active { transform: scale(0.98); }

.btn-reject {
  flex: 1; display: flex; align-items: center; justify-content: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-4);
  background: var(--color-error-bg);
  color: var(--color-error-text);
  border: 1px solid var(--color-error-border);
  border-radius: var(--radius-md);
  font: var(--text-body); font-weight: 500;
  cursor: pointer; min-height: 40px;
  transition: filter var(--transition-fast), transform 150ms ease;
}
.btn-reject:hover { filter: brightness(0.96); }
.btn-reject:active { transform: scale(0.98); }

/* Confirm boxes */
.confirm-box {
  padding: var(--sp-4);
  display: flex; flex-direction: column; gap: var(--sp-3);
}
.confirm-approve { background: var(--color-success-bg); }
.confirm-reject  { background: var(--color-error-bg); }

.confirm-msg {
  display: flex; align-items: center; gap: var(--sp-2);
  font: var(--text-body); color: var(--color-text-primary);
}

.field-label { font: var(--text-body); font-weight: 500; color: var(--color-text-primary); }
.required { color: var(--color-error-text); }

.field-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--sp-3); font: var(--text-body); color: var(--color-text-primary);
  background: var(--color-surface); resize: vertical;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.field-textarea:focus { outline: none; border-color: var(--color-accent); box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15); }
.field-textarea.input-error { border-color: var(--color-error-text); }

.err-hint { font: var(--text-sm); color: var(--color-error-text); display: flex; align-items: center; gap: 4px; }

.confirm-actions { display: flex; justify-content: flex-end; gap: var(--sp-2); }

.btn-ghost-sm {
  padding: var(--sp-1) var(--sp-3);
  background: transparent; border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font: var(--text-sm); color: var(--color-text-secondary);
  cursor: pointer; min-height: 32px;
}

.btn-approve-confirm {
  padding: var(--sp-1) var(--sp-3);
  background: var(--color-success-text); color: var(--color-text-inverse);
  border: none; border-radius: var(--radius-md);
  font: var(--text-sm); font-weight: 500;
  cursor: pointer; min-height: 32px;
  transition: filter var(--transition-fast), transform 150ms ease;
}
.btn-approve-confirm:active { transform: scale(0.98); }
.btn-approve-confirm:disabled { opacity: 0.6; cursor: not-allowed; }

.btn-reject-confirm {
  padding: var(--sp-1) var(--sp-3);
  background: var(--color-error-text); color: var(--color-text-inverse);
  border: none; border-radius: var(--radius-md);
  font: var(--text-sm); font-weight: 500;
  cursor: pointer; min-height: 32px;
  transition: filter var(--transition-fast), transform 150ms ease;
}
.btn-reject-confirm:active { transform: scale(0.98); }
.btn-reject-confirm:disabled { opacity: 0.6; cursor: not-allowed; }

.mono { font-family: var(--font-mono); }

.spinner-sm {
  width: 12px; height: 12px;
  border: 2px solid rgba(255,255,255,0.3);
  border-top-color: var(--color-text-inverse);
  border-radius: 50%;
  animation: spin 0.6s linear infinite;
  display: inline-block;
}
@keyframes spin { to { transform: rotate(360deg); } }

@media (max-width: 768px) {
  .btn-approve, .btn-reject { min-height: 44px; }
}
</style>
