<script setup>
/**
 * CreateExtensionModal.vue - Modal tao de nghi gia han.
 *
 * Design System: QLNCKH Profile 2 (Slate & Teal)
 * - OKLCH color tokens tu design-tokens.css
 * - Lucide icons, stroke-width 1.75, size 16/20/24 only
 * - Inter font, Geist Mono cho date
 * - BR-14: ly do bat buoc
 * - Touch targets >= 44px tren mobile
 */
import { ref, computed } from "vue";
import { useGiaHanStore } from "@/stores/giahan.store";
import { X, CalendarClock, AlertCircle } from "lucide-vue-next";

const props = defineProps({
  topicId:          { type: Number, required: true },
  ngayKetThucHopDong: { type: String, default: null }, // ISO date string
  dangCoPending:    { type: Boolean, default: false },
});

const emit = defineEmits(["close", "success"]);
const store = useGiaHanStore();

const proposedEndDate = ref("");
const reason          = ref("");
const error           = ref(null);

const minDate = computed(() => {
  if (!props.ngayKetThucHopDong) return "";
  // ngay de xuat phai > ngay ket thuc HĐ hien tai
  const d = new Date(props.ngayKetThucHopDong);
  d.setDate(d.getDate() + 1);
  return d.toISOString().split("T")[0];
});

const isLoading = computed(() => store.actionLoading?.["create"] ?? false);

async function submit() {
  error.value = null;

  if (!proposedEndDate.value) {
    error.value = "Vui long chon ngay ket thuc de xuat.";
    return;
  }
  if (!reason.value.trim()) {
    error.value = "Vui long nhap ly do gia han.";
    return;
  }
  if (props.ngayKetThucHopDong && proposedEndDate.value <= props.ngayKetThucHopDong) {
    error.value = "Ngay de xuat phai sau ngay ket thuc hop dong hien tai.";
    return;
  }

  const result = await store.taoDeNghi(props.topicId, {
    proposedEndDate: proposedEndDate.value,
    reason: reason.value.trim(),
  });

  if (result?.ok) {
    emit("success", result.data);
  } else {
    error.value = result?.message ?? "Loi gui de nghi gia han.";
  }
}
</script>

<template>
  <div class="modal-backdrop" @click.self="emit('close')">
    <div class="modal-card" role="dialog" aria-modal="true" aria-labelledby="ext-modal-title">

      <!-- Header -->
      <div class="modal-header">
        <div class="modal-title-row">
          <CalendarClock :size="20" style="stroke-width: 1.75; color: var(--color-accent)" />
          <h2 id="ext-modal-title" class="modal-title">Tao de nghi gia han</h2>
        </div>
        <button class="btn-icon" @click="emit('close')" aria-label="Dong modal">
          <X :size="20" style="stroke-width: 1.75" />
        </button>
      </div>

      <!-- Warning neu dang co PENDING -->
      <div v-if="dangCoPending" class="warn-banner" role="alert">
        <AlertCircle :size="16" style="stroke-width: 1.75; flex-shrink: 0" />
        Dang co yeu cau gia han cho duyet. Ban khong the tao yeu cau moi.
      </div>

      <!-- Form -->
      <form v-else class="modal-form" @submit.prevent="submit">

        <!-- Ngay ket thuc hien tai -->
        <div v-if="ngayKetThucHopDong" class="info-row">
          <span class="info-label">Ngay ket thuc hop dong hien tai</span>
          <span class="info-value mono">{{ ngayKetThucHopDong }}</span>
        </div>

        <!-- Ngay de xuat -->
        <div class="field-group">
          <label class="field-label" for="ext-proposed-date">
            Ngay ket thuc de xuat <span class="required">*</span>
          </label>
          <input
            id="ext-proposed-date"
            v-model="proposedEndDate"
            type="date"
            class="field-input mono"
            :min="minDate"
            required
          />
          <p class="field-hint">Phai sau ngay ket thuc hop dong hien tai.</p>
        </div>

        <!-- Ly do -->
        <div class="field-group">
          <label class="field-label" for="ext-reason">
            Ly do gia han <span class="required">*</span>
          </label>
          <textarea
            id="ext-reason"
            v-model="reason"
            class="field-textarea"
            rows="3"
            placeholder="Mo ta ly do can gia han thoi gian thuc hien..."
            required
          />
        </div>

        <!-- Error banner -->
        <div v-if="error" class="error-banner" role="alert">
          <AlertCircle :size="16" style="stroke-width: 1.75; flex-shrink: 0" />
          {{ error }}
        </div>

        <!-- Actions -->
        <div class="modal-actions">
          <button type="button" class="btn-ghost" @click="emit('close')">Huy</button>
          <button type="submit" class="btn-primary" :disabled="isLoading">
            <span v-if="isLoading" class="spinner" />
            <span v-else>Gui de nghi</span>
          </button>
        </div>
      </form>

      <div v-if="dangCoPending" class="modal-actions" style="padding: var(--sp-4) var(--sp-6)">
        <button class="btn-ghost" style="width:100%" @click="emit('close')">Dong</button>
      </div>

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
.modal-title {
  font: var(--text-h3); color: var(--color-text-primary);
  letter-spacing: var(--letter-h2); margin: 0;
}
.btn-icon {
  background: transparent; border: none; cursor: pointer;
  color: var(--color-text-muted); padding: var(--sp-1);
  border-radius: var(--radius-md);
  display: flex; align-items: center;
  transition: color var(--transition-fast), background var(--transition-fast);
}
.btn-icon:hover { background: var(--color-surface-alt); color: var(--color-text-primary); }

.warn-banner {
  display: flex; align-items: flex-start; gap: var(--sp-2);
  margin: var(--sp-4) var(--sp-6);
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-warning-bg);
  border: 1px solid var(--color-warning-border);
  border-radius: var(--radius-md);
  font: var(--text-body-sm); color: var(--color-warning-text);
}

.info-row {
  display: flex; justify-content: space-between; align-items: center;
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-surface-alt);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
}
.info-label { font: var(--text-body); color: var(--color-text-secondary); }
.info-value { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; }
.info-value.mono { font-family: var(--font-mono); font-size: 12px; }

.modal-form { padding: var(--sp-5) var(--sp-6) var(--sp-6); display: flex; flex-direction: column; gap: var(--sp-5); }
.field-group { display: flex; flex-direction: column; gap: var(--sp-2); }
.field-label { font: var(--text-body); font-weight: 500; color: var(--color-text-primary); }
.required { color: var(--color-error-text); margin-left: 2px; }
.field-hint { font: var(--text-body-sm); color: var(--color-text-muted); margin: 0; }

.field-input {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  padding: var(--sp-3) var(--sp-4);
  font: var(--text-body); color: var(--color-text-primary);
  background: var(--color-surface, #fff);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
  min-height: 40px;
}
.field-input.mono { font-family: var(--font-mono); }
.field-input:focus {
  outline: none;
  border-color: var(--color-accent);
  box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15);
}

.field-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--sp-3) var(--sp-4);
  font: var(--text-body); color: var(--color-text-primary);
  background: var(--color-surface, #fff);
  resize: vertical; min-height: 80px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.field-textarea:focus {
  outline: none;
  border-color: var(--color-accent);
  box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15);
}

.error-banner {
  display: flex; align-items: flex-start; gap: var(--sp-2);
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-error-bg);
  border: 1px solid var(--color-error-border);
  border-radius: var(--radius-md);
  font: var(--text-body-sm); color: var(--color-error-text);
}

.modal-actions { display: flex; justify-content: flex-end; gap: var(--sp-3); }

.btn-primary {
  padding: var(--sp-2) var(--sp-5); background: var(--color-accent); color: #fff;
  border: none; border-radius: var(--radius-md);
  font: var(--text-body); font-weight: 500; cursor: pointer;
  display: flex; align-items: center; gap: var(--sp-2);
  box-shadow: 0 1px 2px oklch(0.60 0.12 180 / 0.2);
  transition: background var(--transition-fast), box-shadow var(--transition-fast), transform 150ms ease;
  min-height: 36px;
}
.btn-primary:hover:not(:disabled) { background: var(--color-accent-hover); box-shadow: 0 4px 10px oklch(0.60 0.12 180 / 0.15); }
.btn-primary:active:not(:disabled) { background: var(--color-accent-active); box-shadow: none; transform: scale(0.98); }
.btn-primary:disabled { background: var(--color-border); color: var(--color-text-muted); cursor: not-allowed; }

.btn-ghost {
  padding: var(--sp-2) var(--sp-4); background: transparent;
  color: var(--color-text-secondary); border: 1px solid var(--color-border);
  border-radius: var(--radius-md); font: var(--text-body); cursor: pointer;
  transition: background var(--transition-fast), color var(--transition-fast);
  min-height: 36px;
}
.btn-ghost:hover { background: var(--color-surface-alt); color: var(--color-text-primary); }

.spinner {
  width: 14px; height: 14px;
  border: 2px solid rgba(255,255,255,0.35); border-top-color: #fff;
  border-radius: 50%; animation: spin 0.6s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

@media (max-width: 768px) {
  .btn-primary, .btn-ghost { min-height: 44px; }
  .modal-card { max-width: 100%; border-radius: var(--radius-lg) var(--radius-lg) 0 0; align-self: flex-end; }
}
</style>
