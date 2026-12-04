<script setup>
/**
 * CreateAdvanceModal.vue — Modal tạo đề nghị tạm ứng kinh phí.
 *
 * Design System: QLNCKH Profile 2 (Slate & Teal)
 * - Inter font, Geist Mono cho số tiền
 * - OKLCH color tokens từ design-tokens.css
 * - Teal CTA button, fine borders (1px), no heavy shadows
 * - BR-14: Lý do từ chối bắt buộc (áp dụng feedback khi REJECTED ở panel)
 * - Loading state trên button submit
 */
import { ref, computed } from 'vue'
import { useTamUngStore } from '@/stores/tamung.store'
import { formatVND } from '@/utils/statusConfig'
import { X, CircleDollarSign, AlertCircle } from '@lucide/vue'

const props = defineProps({
  topicId:     { type: Number, required: true },
  kinhPhi:     { type: Number, default: 0 },     // Tổng kinh phí hợp đồng
  daGiaiNgan:  { type: Number, default: 0 },     // Đã giải ngân trước
  maxRate:     { type: Number, required: true }, // hop_dong.ty_le_tam_ung (BR-05)
})

const emit = defineEmits(['close', 'success'])

const store = useTamUngStore()

// Form state
const amount  = ref('')
const purpose = ref('')
const error   = ref(null)

// Computed
const hanMucToiDa = computed(() => props.kinhPhi * props.maxRate)
const conLai      = computed(() => Math.max(0, hanMucToiDa.value - props.daGiaiNgan))
const phanTramDung = computed(() => {
  if (!props.kinhPhi) return 0
  return Math.round((props.daGiaiNgan / props.kinhPhi) * 100)
})

const amountNum   = computed(() => Number(amount.value) || 0) // input type=number → v-model trả số
const vuotHanMuc  = computed(() => amountNum.value > conLai.value)
const isLoading   = computed(() => store.actionLoading['create'])

async function submit() {
  error.value = null

  if (!amountNum.value || amountNum.value <= 0) {
    error.value = 'Vui lòng nhập số tiền tạm ứng hợp lệ.'
    return
  }
  if (vuotHanMuc.value) {
    error.value = `Số tiền vượt hạn mức còn lại (${formatVND(conLai.value)}).`
    return
  }

  const result = await store.taoDeNghi(props.topicId, {
    amount:  amountNum.value,
    purpose: purpose.value.trim() || undefined,
  })

  if (result.ok) {
    emit('success', result.data)
  } else {
    error.value = result.message
  }
}
</script>

<template>
  <!-- Backdrop -->
  <div class="modal-backdrop" @click.self="emit('close')">
    <div class="modal-card" role="dialog" aria-modal="true" aria-labelledby="modal-title">

      <!-- Header -->
      <div class="modal-header">
        <div class="modal-title-row">
          <CircleDollarSign :size="20" style="stroke-width: 1.75; color: var(--color-accent)" />
          <h2 id="modal-title" class="modal-title">Tạo đề nghị tạm ứng</h2>
        </div>
        <button type="button" class="btn-icon" @click="emit('close')" aria-label="Đóng modal">
          <X :size="20" style="stroke-width: 1.75" />
        </button>
      </div>

      <!-- Hạn mức info -->
      <div class="limit-card">
        <div class="limit-row">
          <span class="limit-label">Kinh phí hợp đồng</span>
          <span class="limit-value mono">{{ formatVND(kinhPhi) }}</span>
        </div>
        <div class="limit-row">
          <span class="limit-label">Hạn mức tạm ứng ({{ Math.round(maxRate * 100) }}%)</span>
          <span class="limit-value mono">{{ formatVND(hanMucToiDa) }}</span>
        </div>
        <div class="limit-row">
          <span class="limit-label">Đã giải ngân</span>
          <span class="limit-value mono warn">{{ formatVND(daGiaiNgan) }}</span>
        </div>
        <!-- Progress bar -->
        <div class="progress-bar-wrap">
          <div
            class="progress-bar-fill"
            :style="{ width: phanTramDung + '%' }"
          />
        </div>
        <div class="limit-row highlight">
          <span class="limit-label"><strong>Hạn mức còn lại</strong></span>
          <span class="limit-value mono success">{{ formatVND(conLai) }}</span>
        </div>
      </div>

      <!-- Form -->
      <form class="modal-form" @submit.prevent="submit">

        <!-- Số tiền -->
        <div class="field-group">
          <label class="field-label" for="advance-amount">
            Số tiền đề nghị <span class="required">*</span>
          </label>
          <div class="input-wrap" :class="{ 'input-error': vuotHanMuc }">
            <input
              id="advance-amount"
              v-model="amount"
              type="number"
              min="1"
              step="1"
              class="field-input mono"
              placeholder="0"
              required
            />
            <span class="input-suffix">VNĐ</span>
          </div>
          <p v-if="vuotHanMuc" class="field-hint error">
            <AlertCircle :size="12" style="stroke-width: 1.75; display:inline; vertical-align:middle" />
            Số tiền vượt hạn mức còn lại {{ formatVND(conLai) }}.
          </p>
        </div>

        <!-- Mục đích -->
        <div class="field-group">
          <label class="field-label" for="advance-purpose">Mục đích sử dụng</label>
          <textarea
            id="advance-purpose"
            v-model="purpose"
            class="field-textarea"
            rows="3"
            placeholder="Mô tả ngắn mục đích tạm ứng (tuỳ chọn)..."
          />
        </div>

        <!-- Error banner -->
        <div v-if="error" class="error-banner" role="alert">
          <AlertCircle :size="16" style="stroke-width: 1.75; flex-shrink: 0" />
          {{ error }}
        </div>

        <!-- Actions -->
        <div class="modal-actions">
          <button type="button" class="btn-ghost" @click="emit('close')">Hủy</button>
          <button
            type="submit"
            class="btn-primary"
            :disabled="isLoading || vuotHanMuc"
          >
            <span v-if="isLoading" class="spinner" />
            <span v-else>Gửi đề nghị</span>
          </button>
        </div>
      </form>

    </div>
  </div>
</template>

<style scoped>
/* ── Backdrop & Card ─────────────────────────────────────────────────────── */
.modal-backdrop {
  position: fixed; inset: 0; z-index: 50;
  background: oklch(0.15 0.02 250 / 0.45);
  display: flex; align-items: center; justify-content: center;
  padding: var(--sp-4);
}
.modal-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  width: 100%; max-width: 480px;
  box-shadow: var(--shadow-lg);
  display: flex; flex-direction: column;
  max-height: 92vh; overflow-y: auto;
}

/* ── Header ──────────────────────────────────────────────────────────────── */
.modal-header {
  display: flex; align-items: center; justify-content: space-between;
  padding: var(--sp-5) var(--sp-6);
  border-bottom: 1px solid var(--color-border);
}
.modal-title-row { display: flex; align-items: center; gap: var(--sp-2); }
.modal-title {
  font: var(--text-h3);
  color: var(--color-text-primary);
  letter-spacing: var(--letter-h2);
  margin: 0;
}
.btn-icon {
  background: transparent; border: none; cursor: pointer;
  color: var(--color-text-muted);
  padding: var(--sp-1); border-radius: var(--radius-md);
  display: flex; align-items: center; justify-content: center;
  transition: color var(--transition-fast), background var(--transition-fast);
}
.btn-icon:hover { background: var(--color-surface-alt); color: var(--color-text-primary); }

/* ── Limit Card ──────────────────────────────────────────────────────────── */
.limit-card {
  margin: var(--sp-4) var(--sp-6);
  padding: var(--sp-4);
  background: var(--color-surface-alt);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  display: flex; flex-direction: column; gap: var(--sp-2);
}
.limit-row { display: flex; justify-content: space-between; align-items: center; }
.limit-label { font: var(--text-body); color: var(--color-text-secondary); }
.limit-value {
  font: var(--text-body); color: var(--color-text-primary); font-weight: 500;
}
.limit-value.mono { font-family: var(--font-mono); font-size: 12px; }
.limit-value.warn { color: var(--color-warning-text); }
.limit-value.success { color: var(--color-success-text); }
.limit-row.highlight .limit-label { color: var(--color-text-primary); }

/* Progress bar */
.progress-bar-wrap {
  height: 4px; background: var(--color-border);
  border-radius: 2px; overflow: hidden;
  margin: var(--sp-1) 0;
}
.progress-bar-fill {
  height: 100%; background: var(--color-warning-text);
  border-radius: 2px;
  transition: width var(--transition-base);
}

/* ── Form ────────────────────────────────────────────────────────────────── */
.modal-form { padding: var(--sp-4) var(--sp-6) var(--sp-6); display: flex; flex-direction: column; gap: var(--sp-5); }
.field-group { display: flex; flex-direction: column; gap: var(--sp-2); }
.field-label {
  font: var(--text-body);
  font-weight: 500;
  color: var(--color-text-primary);
}
.required { color: var(--color-error-text); margin-left: 2px; }

.input-wrap {
  display: flex; align-items: stretch;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
  overflow: hidden;
}
.input-wrap:focus-within {
  border-color: var(--color-accent);
  box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15);
}
.input-wrap.input-error { border-color: var(--color-error-text); background: var(--color-error-bg); }

.field-input {
  flex: 1; border: none; outline: none;
  padding: var(--sp-3) var(--sp-4);
  font: var(--text-body); color: var(--color-text-primary);
  background: transparent;
}
.field-input.mono { font-family: var(--font-mono); font-size: 13px; }
.input-suffix {
  padding: var(--sp-3) var(--sp-4);
  font: var(--text-caption); color: var(--color-text-muted);
  border-left: 1px solid var(--color-border);
  background: var(--color-surface-alt);
  display: flex; align-items: center;
}

.field-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--sp-3) var(--sp-4);
  font: var(--text-body); color: var(--color-text-primary);
  background: var(--color-surface);
  resize: vertical; min-height: 80px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.field-textarea:focus {
  outline: none;
  border-color: var(--color-accent);
  box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15);
}
.field-hint { font: var(--text-sm); display: flex; align-items: center; gap: 4px; }
.field-hint.error { color: var(--color-error-text); }

/* Error banner */
.error-banner {
  display: flex; align-items: flex-start; gap: var(--sp-2);
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-error-bg);
  border: 1px solid var(--color-error-border);
  border-radius: var(--radius-md);
  font: var(--text-sm); color: var(--color-error-text);
}

/* ── Actions ─────────────────────────────────────────────────────────────── */
.modal-actions { display: flex; justify-content: flex-end; gap: var(--sp-3); margin-top: var(--sp-2); }

.btn-primary {
  padding: var(--sp-2) var(--sp-5);
  background: var(--color-accent);
  color: var(--color-text-inverse);
  border: none; border-radius: var(--radius-md);
  font: var(--text-body); font-weight: 500;
  cursor: pointer;
  display: flex; align-items: center; gap: var(--sp-2);
  box-shadow: 0 1px 2px oklch(0.60 0.12 180 / 0.2);
  transition: background var(--transition-fast), box-shadow var(--transition-fast), transform 150ms ease;
  min-height: 36px;
}
.btn-primary:hover:not(:disabled) {
  background: var(--color-accent-hover);
  box-shadow: 0 4px 10px oklch(0.60 0.12 180 / 0.15);
}
.btn-primary:active:not(:disabled) {
  background: var(--color-accent-active);
  box-shadow: none;
  transform: scale(0.98);
}
.btn-primary:disabled {
  background: var(--color-border);
  color: var(--color-text-muted);
  cursor: not-allowed;
  box-shadow: none;
}

.btn-ghost {
  padding: var(--sp-2) var(--sp-4);
  background: transparent;
  color: var(--color-text-secondary);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font: var(--text-body);
  cursor: pointer;
  transition: background var(--transition-fast), color var(--transition-fast);
  min-height: 36px;
}
.btn-ghost:hover {
  background: var(--color-surface-alt);
  color: var(--color-text-primary);
}

/* Spinner */
.spinner {
  width: 14px; height: 14px;
  border: 2px solid rgba(255,255,255,0.35);
  border-top-color: var(--color-text-inverse);
  border-radius: 50%;
  animation: spin 0.6s linear infinite;
  display: inline-block;
}
@keyframes spin { to { transform: rotate(360deg); } }

/* Mobile touch targets */
@media (max-width: 768px) {
  .btn-primary, .btn-ghost { min-height: 44px; }
  .modal-card { max-width: 100%; border-radius: var(--radius-lg) var(--radius-lg) 0 0; }
}
</style>
