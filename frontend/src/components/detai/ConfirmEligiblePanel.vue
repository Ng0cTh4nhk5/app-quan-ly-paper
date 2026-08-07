<script setup>
/**
 * ConfirmEligiblePanel.vue - Panel NCKH xac nhan du dieu kien nghiem thu.
 *
 * Design System: QLNCKH Profile 2 (Slate & Teal)
 * - Module "Approval/Acceptance" -> Teal accent
 * - BR-14: Request supplement phai co feedback bat buoc
 * - Hien thi trang thai bao cao da nop chua
 * - Lucide icons, stroke-width 1.75
 */
import { ref, computed } from "vue";
import api from "@/api/axios";
import { CheckCircle2, MessageSquareWarning, FileCheck, AlertCircle } from "lucide-vue-next";

const props = defineProps({
  topic: { type: Object, required: true },
});

const emit = defineEmits(["confirmed", "supplementRequested"]);

const feedback   = ref("");
const showSupplement = ref(false);
const loading    = ref(false);
const error      = ref(null);

const baoCaoDaNop = computed(() => props.topic?.baoCaoDaNop === true);

async function confirmEligible() {
  error.value = null;
  loading.value = true;
  try {
    await api.patch(`/topics/${props.topic.id}/confirm-eligible`, {
      action: "CONFIRM_ELIGIBLE",
    });
    emit("confirmed");
  } catch (e) {
    error.value = e.response?.data?.message ?? "Loi xac nhan du dieu kien nghiem thu.";
  } finally {
    loading.value = false;
  }
}

async function requestSupplement() {
  error.value = null;
  if (!feedback.value.trim()) {
    error.value = "Vui long nhap noi dung can bo sung. (BR-14)";
    return;
  }
  loading.value = true;
  try {
    await api.patch(`/topics/${props.topic.id}/confirm-eligible`, {
      action: "REQUEST_SUPPLEMENT",
      feedback: feedback.value.trim(),
    });
    emit("supplementRequested");
  } catch (e) {
    error.value = e.response?.data?.message ?? "Loi gui yeu cau bo sung.";
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="panel">
    <!-- De tai info -->
    <div class="topic-header">
      <div class="topic-meta">
        <span class="topic-code mono">{{ topic.maSo }}</span>
        <h3 class="topic-title">{{ topic.tenDeTai }}</h3>
      </div>
    </div>

    <!-- Trang thai bao cao -->
    <div class="status-row" :class="baoCaoDaNop ? 'status-ok' : 'status-warn'">
      <component
        :is="baoCaoDaNop ? CheckCircle2 : AlertCircle"
        :size="16"
        style="stroke-width: 1.75; flex-shrink: 0"
      />
      <span v-if="baoCaoDaNop">Da nop bao cao ket qua — du dieu kien xac nhan.</span>
      <span v-else>Chua co bao cao ket qua. GV can nop bao cao truoc.</span>
    </div>

    <!-- Actions -->
    <div class="action-section">
      <!-- Nut xac nhan (chi hien khi da nop bao cao) -->
      <button
        class="btn-confirm"
        :disabled="!baoCaoDaNop || loading"
        :title="!baoCaoDaNop ? 'De tai chua nop bao cao ket qua' : ''"
        @click="confirmEligible"
      >
        <span v-if="loading && !showSupplement" class="spinner" />
        <FileCheck v-else :size="16" style="stroke-width: 1.75" />
        Xac nhan du dieu kien NT
      </button>

      <!-- Toggle nut yeu cau bo sung -->
      <button
        class="btn-supplement-toggle"
        :class="{ active: showSupplement }"
        @click="showSupplement = !showSupplement; error = null; feedback = ''"
      >
        <MessageSquareWarning :size="16" style="stroke-width: 1.75" />
        Yeu cau bo sung
      </button>
    </div>

    <!-- Panel yeu cau bo sung (BR-14) -->
    <Transition name="slide-down">
      <div v-if="showSupplement" class="supplement-panel">
        <label class="field-label" for="supplement-feedback">
          Noi dung can bo sung <span class="required">*</span>
        </label>
        <textarea
          id="supplement-feedback"
          v-model="feedback"
          class="field-textarea"
          rows="3"
          placeholder="Mo ta cu the nhung gi GV can bo sung them..."
        />
        <button class="btn-send-supplement" :disabled="loading" @click="requestSupplement">
          <span v-if="loading" class="spinner" />
          <span v-else>Gui yeu cau bo sung</span>
        </button>
      </div>
    </Transition>

    <!-- Error -->
    <div v-if="error" class="error-banner" role="alert">
      <AlertCircle :size="14" style="stroke-width: 1.75; flex-shrink: 0" />
      {{ error }}
    </div>
  </div>
</template>

<style scoped>
.panel {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface, #fff);
  overflow: hidden;
}

.topic-header {
  padding: var(--sp-4) var(--sp-5);
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface-alt);
}
.topic-meta { display: flex; flex-direction: column; gap: 2px; }
.topic-code { font-family: var(--font-mono); font-size: 11px; color: var(--color-accent); font-weight: 600; }
.topic-title { font: var(--text-h4); color: var(--color-text-primary); margin: 0; }

.status-row {
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-3) var(--sp-5);
  font: var(--text-body-sm); font-weight: 500;
}
.status-ok {
  background: var(--color-success-bg); color: var(--color-success-text);
  border-bottom: 1px solid var(--color-success-border);
}
.status-warn {
  background: var(--color-warning-bg); color: var(--color-warning-text);
  border-bottom: 1px solid var(--color-warning-border);
}

.action-section {
  display: flex; gap: var(--sp-2);
  padding: var(--sp-4) var(--sp-5);
  flex-wrap: wrap;
}

.btn-confirm {
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-4);
  background: var(--color-accent); color: #fff;
  border: none; border-radius: var(--radius-md);
  font: var(--text-body); font-weight: 500; cursor: pointer;
  box-shadow: 0 1px 2px oklch(0.60 0.12 180 / 0.2);
  transition: background var(--transition-fast), box-shadow var(--transition-fast), transform 150ms ease;
  min-height: 36px;
}
.btn-confirm:hover:not(:disabled) { background: var(--color-accent-hover); box-shadow: 0 4px 10px oklch(0.60 0.12 180 / 0.15); }
.btn-confirm:active:not(:disabled) { transform: scale(0.98); box-shadow: none; }
.btn-confirm:disabled { background: var(--color-border); color: var(--color-text-muted); cursor: not-allowed; box-shadow: none; }

.btn-supplement-toggle {
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-4);
  background: transparent; color: var(--color-warning-text);
  border: 1px solid var(--color-warning-border);
  border-radius: var(--radius-md); font: var(--text-body); font-weight: 500;
  cursor: pointer; transition: background var(--transition-fast);
  min-height: 36px;
}
.btn-supplement-toggle:hover, .btn-supplement-toggle.active { background: var(--color-warning-bg); }

.supplement-panel {
  display: flex; flex-direction: column; gap: var(--sp-3);
  padding: var(--sp-4) var(--sp-5);
  background: var(--color-warning-bg);
  border-top: 1px solid var(--color-warning-border);
}
.field-label { font: var(--text-body); font-weight: 500; color: var(--color-text-primary); }
.required { color: var(--color-error-text); }
.field-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--sp-3) var(--sp-4); font: var(--text-body); color: var(--color-text-primary);
  background: var(--color-surface, #fff); resize: vertical; min-height: 80px;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.field-textarea:focus { outline: none; border-color: var(--color-accent); box-shadow: 0 0 0 2px oklch(0.60 0.12 180 / 0.15); }

.btn-send-supplement {
  align-self: flex-end;
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-4);
  background: var(--color-warning-text); color: #fff;
  border: none; border-radius: var(--radius-md);
  font: var(--text-body); font-weight: 500; cursor: pointer;
  transition: opacity var(--transition-fast); min-height: 36px;
}
.btn-send-supplement:disabled { opacity: 0.6; cursor: not-allowed; }

.error-banner {
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-3) var(--sp-5);
  background: var(--color-error-bg); border-top: 1px solid var(--color-error-border);
  font: var(--text-body-sm); color: var(--color-error-text);
}

.spinner {
  width: 13px; height: 13px;
  border: 2px solid rgba(255,255,255,0.35); border-top-color: #fff;
  border-radius: 50%; animation: spin 0.6s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

.slide-down-enter-active, .slide-down-leave-active { transition: all 0.2s ease; }
.slide-down-enter-from, .slide-down-leave-to { opacity: 0; transform: translateY(-6px); }

@media (max-width: 768px) {
  .btn-confirm, .btn-supplement-toggle, .btn-send-supplement { min-height: 44px; }
  .action-section { flex-direction: column; }
}
</style>
