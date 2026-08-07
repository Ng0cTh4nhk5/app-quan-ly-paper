<script setup>
/**
 * ReviewExtensionPanel.vue - Panel duyet gia han cho NCKH.
 *
 * Design System: QLNCKH Profile 2 (Slate & Teal)
 * - BR-14: Tu choi bat buoc nhap ly do, dialog khong close neu empty
 * - NCKH co the nhap newEndDate khac ngay GV de xuat
 */
import { ref, computed } from "vue";
import { CheckCircle, XCircle, CalendarCheck, AlertCircle } from "lucide-vue-next";

const props = defineProps({
  extension:    { type: Object, required: true },
  loading:      { type: Boolean, default: false },
});

const emit = defineEmits(["approve", "reject"]);

const feedback    = ref("");
const newEndDate  = ref(props.extension?.proposedEndDate ?? "");
const showReject  = ref(false);
const localError  = ref(null);

const minDate = computed(() => {
  const d = props.extension?.previousEndDate ?? props.extension?.proposedEndDate;
  return d ?? "";
});

function onApprove() {
  localError.value = null;
  if (!newEndDate.value) {
    localError.value = "Vui long nhap ngay ket thuc duoc duyet.";
    return;
  }
  emit("approve", { newEndDate: newEndDate.value });
}

function onReject() {
  localError.value = null;
  if (!feedback.value.trim()) {
    localError.value = "Vui long nhap ly do tu choi. (BR-14)";
    return;
  }
  emit("reject", { feedback: feedback.value.trim() });
}
</script>

<template>
  <div class="review-panel">
    <!-- Thong tin de xuat -->
    <div class="info-grid">
      <div class="info-item">
        <span class="info-label">Ngay de xuat</span>
        <span class="info-value mono">{{ extension.proposedEndDate }}</span>
      </div>
      <div class="info-item">
        <span class="info-label">Ly do</span>
        <span class="info-value">{{ extension.reason ?? "—" }}</span>
      </div>
    </div>

    <!-- NCKH nhap ngay duyet (co the khac de xuat) -->
    <div class="field-group">
      <label class="field-label" :for="'nd-' + extension.id">
        <CalendarCheck :size="16" style="stroke-width: 1.75; display:inline; vertical-align:middle; margin-right:4px; color: var(--color-accent)" />
        Ngay ket thuc duoc duyet <span class="required">*</span>
      </label>
      <input
        :id="'nd-' + extension.id"
        v-model="newEndDate"
        type="date"
        class="field-input mono"
        :min="minDate"
      />
      <p v-if="newEndDate && newEndDate !== extension.proposedEndDate" class="field-hint warn">
        Ngay duyet khac ngay de xuat cua GV.
      </p>
    </div>

    <!-- Error -->
    <div v-if="localError" class="error-banner" role="alert">
      <AlertCircle :size="14" style="stroke-width: 1.75; flex-shrink: 0" />
      {{ localError }}
    </div>

    <!-- Buttons -->
    <div class="action-row">
      <button class="btn-approve" :disabled="loading" @click="onApprove">
        <CheckCircle :size="16" style="stroke-width: 1.75" />
        Duyet
      </button>
      <button
        class="btn-reject-toggle"
        :class="{ active: showReject }"
        @click="showReject = !showReject; localError = null"
      >
        <XCircle :size="16" style="stroke-width: 1.75" />
        Tu choi
      </button>
    </div>

    <!-- Tu choi panel (BR-14) -->
    <Transition name="slide-down">
      <div v-if="showReject" class="reject-panel">
        <label class="field-label" :for="'fb-' + extension.id">
          Ly do tu choi <span class="required">*</span>
        </label>
        <textarea
          :id="'fb-' + extension.id"
          v-model="feedback"
          class="field-textarea"
          rows="2"
          placeholder="Ly do tu choi yeu cau gia han..."
        />
        <button class="btn-danger" :disabled="loading" @click="onReject">
          <span v-if="loading" class="spinner" />
          <span v-else>Xac nhan tu choi</span>
        </button>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.review-panel {
  border-top: 1px solid var(--color-border);
  padding: var(--sp-4);
  background: var(--color-bg, #F8FAFC);
  display: flex; flex-direction: column; gap: var(--sp-3);
}

.info-grid {
  display: grid; grid-template-columns: 1fr 1fr; gap: var(--sp-3);
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-surface-alt);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
}
.info-item { display: flex; flex-direction: column; gap: 2px; }
.info-label { font: var(--text-caption); color: var(--color-text-muted); text-transform: uppercase; letter-spacing: 0.05em; }
.info-value { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; }
.info-value.mono { font-family: var(--font-mono); font-size: 12px; }

.field-group { display: flex; flex-direction: column; gap: var(--sp-1); }
.field-label { font: var(--text-body); font-weight: 500; color: var(--color-text-primary); }
.required { color: var(--color-error-text); }
.field-hint { font: var(--text-body-sm); color: var(--color-text-muted); margin: 0; }
.field-hint.warn { color: var(--color-warning-text); }

.field-input {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--sp-2) var(--sp-3); font: var(--text-body);
  color: var(--color-text-primary); background: var(--color-surface, #fff);
  min-height: 36px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.field-input.mono { font-family: var(--font-mono); }
.field-input:focus { outline: none; border-color: var(--color-accent); box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15); }

.field-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--sp-2) var(--sp-3); font: var(--text-body);
  color: var(--color-text-primary); background: var(--color-surface, #fff);
  resize: vertical; min-height: 64px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.field-textarea:focus { outline: none; border-color: var(--color-accent); box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15); }

.error-banner {
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-3);
  background: var(--color-error-bg); border: 1px solid var(--color-error-border);
  border-radius: var(--radius-md);
  font: var(--text-body-sm); color: var(--color-error-text);
}

.action-row { display: flex; gap: var(--sp-2); }

.btn-approve {
  display: flex; align-items: center; gap: var(--sp-1);
  padding: var(--sp-2) var(--sp-4);
  background: var(--color-success-bg); color: var(--color-success-text);
  border: 1px solid var(--color-success-border);
  border-radius: var(--radius-md); font: var(--text-body); font-weight: 500;
  cursor: pointer; transition: opacity var(--transition-fast);
  min-height: 36px;
}
.btn-approve:disabled { opacity: 0.6; cursor: not-allowed; }

.btn-reject-toggle {
  display: flex; align-items: center; gap: var(--sp-1);
  padding: var(--sp-2) var(--sp-4);
  background: transparent; color: var(--color-error-text);
  border: 1px solid var(--color-error-border);
  border-radius: var(--radius-md); font: var(--text-body); font-weight: 500;
  cursor: pointer; transition: background var(--transition-fast);
  min-height: 36px;
}
.btn-reject-toggle:hover, .btn-reject-toggle.active {
  background: var(--color-error-bg);
}

.reject-panel {
  display: flex; flex-direction: column; gap: var(--sp-2);
  padding: var(--sp-3) var(--sp-4);
  background: var(--color-error-bg); border: 1px solid var(--color-error-border);
  border-radius: var(--radius-md);
}

.btn-danger {
  align-self: flex-end;
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-4);
  background: var(--color-danger); color: #fff;
  border: none; border-radius: var(--radius-md);
  font: var(--text-body); font-weight: 500; cursor: pointer;
  transition: background var(--transition-fast), transform 150ms ease;
  min-height: 36px;
}
.btn-danger:hover:not(:disabled) { background: var(--color-danger-hover); }
.btn-danger:active:not(:disabled) { transform: scale(0.98); }
.btn-danger:disabled { opacity: 0.6; cursor: not-allowed; }

.spinner {
  width: 12px; height: 12px;
  border: 2px solid rgba(255,255,255,0.35); border-top-color: #fff;
  border-radius: 50%; animation: spin 0.6s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

.slide-down-enter-active, .slide-down-leave-active { transition: all 0.2s ease; }
.slide-down-enter-from, .slide-down-leave-to { opacity: 0; transform: translateY(-6px); }

@media (max-width: 768px) {
  .btn-approve, .btn-reject-toggle, .btn-danger { min-height: 44px; }
  .info-grid { grid-template-columns: 1fr; }
}
</style>
