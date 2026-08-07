<script setup>
/**
 * BulkExtendModal.vue - Modal gia han hang loat cho NCKH.
 * Cong them additionalDays cho tat ca de tai DANG_THUC_HIEN.
 *
 * Design System: QLNCKH Profile 2 (Slate & Teal)
 * - Confirm dialog voi so luong de tai bi anh huong
 * - BR-14: ly do bat buoc
 */
import { ref, computed } from "vue";
import api from "@/api/axios";
import { Layers, AlertCircle, X } from "lucide-vue-next";

const props = defineProps({
  soLuongDeTai: { type: Number, default: 0 }, // so de tai Dang_Thuc_Hien
});

const emit = defineEmits(["close", "success"]);

const additionalDays = ref("");
const reason         = ref("");
const confirmed      = ref(false);
const loading        = ref(false);
const error          = ref(null);

const daysNum = computed(() => parseInt(additionalDays.value) || 0);
const isValid = computed(() => daysNum.value > 0 && reason.value.trim());

async function submit() {
  error.value = null;
  if (!confirmed.value) {
    confirmed.value = true;
    return;
  }
  loading.value = true;
  try {
    await api.post("/extensions/bulk", {
      additionalDays: daysNum.value,
      reason: reason.value.trim(),
    });
    emit("success");
  } catch (e) {
    error.value = e.response?.data?.message ?? "Loi gia han hang loat.";
    confirmed.value = false;
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="modal-backdrop" @click.self="emit('close')">
    <div class="modal-card" role="dialog" aria-modal="true" aria-labelledby="bulk-modal-title">

      <!-- Header -->
      <div class="modal-header">
        <div class="modal-title-row">
          <Layers :size="20" style="stroke-width: 1.75; color: var(--color-accent)" />
          <h2 id="bulk-modal-title" class="modal-title">Gia han hang loat</h2>
        </div>
        <button class="btn-icon" @click="emit('close')" aria-label="Dong modal">
          <X :size="20" style="stroke-width: 1.75" />
        </button>
      </div>

      <!-- Info banner -->
      <div class="info-banner">
        <AlertCircle :size="16" style="stroke-width: 1.75; flex-shrink: 0; color: var(--color-info-text)" />
        Thao tac nay se cong them so ngay vao <strong class="mono">{{ soLuongDeTai }}</strong> de tai dang thuc hien.
      </div>

      <!-- Form -->
      <form class="modal-form" @submit.prevent="submit">

        <!-- So ngay -->
        <div class="field-group">
          <label class="field-label" for="bulk-days">
            So ngay cong them <span class="required">*</span>
          </label>
          <div class="input-wrap" :class="{ 'input-error': daysNum < 0 }">
            <input
              id="bulk-days"
              v-model="additionalDays"
              type="number"
              min="1"
              max="365"
              class="field-input mono"
              placeholder="30"
              required
            />
            <span class="input-suffix">ngay</span>
          </div>
        </div>

        <!-- Ly do -->
        <div class="field-group">
          <label class="field-label" for="bulk-reason">
            Ly do gia han hang loat <span class="required">*</span>
          </label>
          <textarea
            id="bulk-reason"
            v-model="reason"
            class="field-textarea"
            rows="3"
            placeholder="Vi du: Do anh huong dich benh, Hoi dong cho phep gia han..."
            required
          />
        </div>

        <!-- Confirm warning -->
        <Transition name="fade">
          <div v-if="confirmed" class="confirm-banner" role="alert">
            <AlertCircle :size="16" style="stroke-width: 1.75; flex-shrink: 0" />
            <span>
              Ban sap cong them <strong class="mono">{{ daysNum }} ngay</strong> cho
              <strong class="mono">{{ soLuongDeTai }} de tai</strong>. Hanh dong nay khong the hoan tac.
              Bam "Xac nhan" de tiep tuc.
            </span>
          </div>
        </Transition>

        <!-- Error -->
        <div v-if="error" class="error-banner" role="alert">
          <AlertCircle :size="14" style="stroke-width: 1.75; flex-shrink: 0" />
          {{ error }}
        </div>

        <!-- Actions -->
        <div class="modal-actions">
          <button type="button" class="btn-ghost" @click="emit('close')">Huy</button>
          <button type="submit" class="btn-primary" :disabled="!isValid || loading">
            <span v-if="loading" class="spinner" />
            <span v-else>{{ confirmed ? "Xac nhan gia han" : "Tiep tuc" }}</span>
          </button>
        </div>
      </form>

    </div>
  </div>
</template>

<style scoped>
.modal-backdrop {
  position: fixed; inset: 0; z-index: 50;
  background: oklch(0.15 0.02 250 / 0.45);
  display: flex; align-items: center; justify-content: center;
  padding: var(--sp-4);
}
.modal-card {
  background: var(--color-surface, #fff);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  width: 100%; max-width: 460px;
  box-shadow: var(--shadow-lg);
  display: flex; flex-direction: column;
  max-height: 92vh; overflow-y: auto;
}
.modal-header {
  display: flex; align-items: center; justify-content: space-between;
  padding: var(--sp-5) var(--sp-6);
  border-bottom: 1px solid var(--color-border);
}
.modal-title-row { display: flex; align-items: center; gap: var(--sp-2); }
.modal-title { font: var(--text-h3); color: var(--color-text-primary); letter-spacing: var(--letter-h2); margin: 0; }
.btn-icon {
  background: transparent; border: none; cursor: pointer;
  color: var(--color-text-muted); padding: var(--sp-1); border-radius: var(--radius-md);
  display: flex; align-items: center;
  transition: color var(--transition-fast), background var(--transition-fast);
}
.btn-icon:hover { background: var(--color-surface-alt); color: var(--color-text-primary); }

.info-banner {
  display: flex; align-items: flex-start; gap: var(--sp-2);
  margin: var(--sp-4) var(--sp-6);
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-info-bg); border: 1px solid var(--color-info-border);
  border-radius: var(--radius-md);
  font: var(--text-body-sm); color: var(--color-info-text);
}

.modal-form { padding: var(--sp-4) var(--sp-6) var(--sp-6); display: flex; flex-direction: column; gap: var(--sp-5); }
.field-group { display: flex; flex-direction: column; gap: var(--sp-2); }
.field-label { font: var(--text-body); font-weight: 500; color: var(--color-text-primary); }
.required { color: var(--color-error-text); }

.input-wrap {
  display: flex; align-items: stretch;
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  background: var(--color-surface, #fff); overflow: hidden;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.input-wrap:focus-within { border-color: var(--color-accent); box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15); }
.input-wrap.input-error { border-color: var(--color-error-text); }
.field-input {
  flex: 1; border: none; outline: none;
  padding: var(--sp-3) var(--sp-4); font: var(--text-body); color: var(--color-text-primary);
  background: transparent;
}
.field-input.mono { font-family: var(--font-mono); }
.input-suffix {
  padding: var(--sp-3) var(--sp-4); font: var(--text-caption); color: var(--color-text-muted);
  border-left: 1px solid var(--color-border); background: var(--color-surface-alt);
  display: flex; align-items: center;
}

.field-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--sp-3) var(--sp-4); font: var(--text-body); color: var(--color-text-primary);
  background: var(--color-surface, #fff); resize: vertical; min-height: 80px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.field-textarea:focus { outline: none; border-color: var(--color-accent); box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15); }

.confirm-banner {
  display: flex; align-items: flex-start; gap: var(--sp-2);
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-warning-bg); border: 1px solid var(--color-warning-border);
  border-radius: var(--radius-md); font: var(--text-body-sm); color: var(--color-warning-text);
}
.error-banner {
  display: flex; align-items: flex-start; gap: var(--sp-2);
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-error-bg); border: 1px solid var(--color-error-border);
  border-radius: var(--radius-md); font: var(--text-body-sm); color: var(--color-error-text);
}

.modal-actions { display: flex; justify-content: flex-end; gap: var(--sp-3); }
.btn-primary {
  padding: var(--sp-2) var(--sp-5); background: var(--color-accent); color: #fff;
  border: none; border-radius: var(--radius-md); font: var(--text-body); font-weight: 500;
  cursor: pointer; display: flex; align-items: center; gap: var(--sp-2);
  transition: background var(--transition-fast), transform 150ms ease;
  min-height: 36px;
}
.btn-primary:hover:not(:disabled) { background: var(--color-accent-hover); }
.btn-primary:active:not(:disabled) { transform: scale(0.98); }
.btn-primary:disabled { background: var(--color-border); color: var(--color-text-muted); cursor: not-allowed; }
.btn-ghost {
  padding: var(--sp-2) var(--sp-4); background: transparent;
  color: var(--color-text-secondary); border: 1px solid var(--color-border);
  border-radius: var(--radius-md); font: var(--text-body); cursor: pointer;
  transition: background var(--transition-fast), color var(--transition-fast); min-height: 36px;
}
.btn-ghost:hover { background: var(--color-surface-alt); color: var(--color-text-primary); }

.spinner {
  width: 14px; height: 14px;
  border: 2px solid rgba(255,255,255,0.35); border-top-color: #fff;
  border-radius: 50%; animation: spin 0.6s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
.mono { font-family: var(--font-mono); font-size: 13px; }

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

@media (max-width: 768px) {
  .btn-primary, .btn-ghost { min-height: 44px; }
  .modal-card { max-width: 100%; border-radius: var(--radius-lg) var(--radius-lg) 0 0; align-self: flex-end; }
}
</style>
