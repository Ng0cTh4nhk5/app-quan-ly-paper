<script setup>
/**
 * WithdrawRequestSection.vue — GV tạo yêu cầu rút đề tài (1D).
 * Chỉ hiển thị khi topic không ở terminal state.
 * 2-step confirm: User phải nhập "XÁC NHẬN" trước khi submit (destructive action).
 */
import { ref, computed } from 'vue'
import { TriangleAlert, Undo2, CheckCircle } from 'lucide-vue-next'
import api from '@/api/axios'

const props = defineProps({
  topicId: { type: [Number, String], required: true },
  trangThai: { type: String, required: true },
  existingWithdraw: { type: Object, default: null },
})
const emit = defineEmits(['created'])

const TERMINAL = ['BI_TREO', 'BI_TU_CHOI', 'DA_RUT', 'DA_HUY']
const canCreate = computed(() =>
  !TERMINAL.includes(props.trangThai) && !props.existingWithdraw
)

const step    = ref(1) // 1 = form, 2 = confirm
const reason  = ref('')
const confirm = ref('')
const loading = ref(false)
const error   = ref(null)
const done    = ref(false)

function goConfirm() {
  if (!reason.value.trim()) { error.value = 'Vui lòng nhập lý do rút đề tài.'; return }
  error.value = null
  step.value = 2
}

async function submit() {
  if (confirm.value !== 'XÁC NHẬN') { error.value = 'Vui lòng nhập đúng "XÁC NHẬN" để xác nhận.'; return }
  loading.value = true; error.value = null
  try {
    await api.post(`/topics/${props.topicId}/withdraw`, { reason: reason.value })
    done.value = true
    emit('created')
  } catch (e) {
    error.value = e.response?.data?.message ?? 'Không thể tạo yêu cầu rút đề tài.'
    step.value = 1
  } finally { loading.value = false }
}
</script>

<template>
  <div class="wr-section">
    <!-- Đã có yêu cầu rút -->
    <div v-if="existingWithdraw && !done" class="wr-existing">
      <CheckCircle v-if="existingWithdraw.status === 'APPROVED'" :size="18" style="stroke-width:1.75;color:var(--color-success-text)" />
      <TriangleAlert v-else :size="18" style="stroke-width:1.75;color:var(--color-warning-text,#d97706)" />
      <div>
        <div class="wr-status-title">
          {{ existingWithdraw.status === 'APPROVED' ? 'Yêu cầu rút đã được chấp thuận' :
             existingWithdraw.status === 'REJECTED' ? 'Yêu cầu rút bị từ chối' :
             'Đang chờ P.NCKH duyệt yêu cầu rút' }}
        </div>
        <div v-if="existingWithdraw.feedback" class="wr-feedback">{{ existingWithdraw.feedback }}</div>
      </div>
    </div>

    <!-- Success state -->
    <div v-else-if="done" class="wr-success">
      <CheckCircle :size="18" style="stroke-width:1.75" />
      <span>Đã gửi yêu cầu rút đề tài. P.NCKH sẽ xem xét và phản hồi sớm.</span>
    </div>

    <!-- Form step 1 -->
    <div v-else-if="canCreate && step === 1" class="wr-form">
      <div class="wr-warn">
        <TriangleAlert :size="16" style="stroke-width:1.75;flex-shrink:0;color:var(--color-warning-text,#d97706)" />
        <span>Rút đề tài là hành động <strong>không thể hoàn tác</strong>. Đề tài sẽ chuyển sang trạng thái <strong>DA_RUT</strong> sau khi P.NCKH duyệt.</span>
      </div>
      <div class="wr-field">
        <label class="wr-label">Lý do rút đề tài <span class="req">*</span></label>
        <textarea v-model="reason" class="wr-textarea" rows="3" placeholder="Nhập lý do rút đề tài..." />
      </div>
      <div v-if="error" class="wr-error">{{ error }}</div>
      <button class="btn btn-danger flex items-center gap-2" @click="goConfirm">
        <Undo2 :size="16" style="stroke-width:1.75" /> Tiếp tục →
      </button>
    </div>

    <!-- Confirm step 2 -->
    <div v-else-if="canCreate && step === 2" class="wr-form">
      <div class="wr-confirm-box">
        <p class="wr-confirm-text">Để xác nhận, vui lòng gõ <strong>XÁC NHẬN</strong> vào ô bên dưới:</p>
        <input v-model="confirm" class="wr-input" placeholder="XÁC NHẬN" />
      </div>
      <div v-if="error" class="wr-error">{{ error }}</div>
      <div class="wr-actions">
        <button class="btn btn-ghost btn-sm" :disabled="loading" @click="step = 1">← Quay lại</button>
        <button class="btn btn-danger flex items-center gap-2" :disabled="loading || confirm !== 'XÁC NHẬN'" @click="submit">
          <span v-if="loading" class="spinner" style="width:14px;height:14px;border-width:2px" />
          <Undo2 v-else :size="16" style="stroke-width:1.75" />
          {{ loading ? 'Đang gửi...' : 'Xác nhận rút đề tài' }}
        </button>
      </div>
    </div>

    <div v-else-if="!canCreate && !done && !existingWithdraw" class="wr-inactive">
      Không thể rút đề tài ở trạng thái hiện tại ({{ trangThai }}).
    </div>
  </div>
</template>

<style scoped>
.wr-section { display: flex; flex-direction: column; gap: var(--space-3); }
.wr-warn {
  display: flex; align-items: flex-start; gap: var(--space-2);
  padding: var(--space-3); border-radius: var(--radius-md);
  background: oklch(from #f59e0b calc(l + 0.4) c h / 0.15);
  border: 1px solid oklch(from #f59e0b calc(l + 0.2) c h / 0.4);
  font: var(--text-sm); color: var(--color-text-primary); line-height: 1.5;
}
.wr-existing {
  display: flex; align-items: flex-start; gap: var(--space-2);
  padding: var(--space-3); border-radius: var(--radius-md);
  background: var(--color-surface-alt); border: 1px solid var(--color-border);
}
.wr-status-title { font: var(--text-body); font-weight: 500; color: var(--color-text-primary); }
.wr-feedback { font: var(--text-sm); color: var(--color-text-muted); margin-top: 2px; }
.wr-success {
  display: flex; align-items: center; gap: var(--space-2);
  padding: var(--space-3); border-radius: var(--radius-md);
  background: oklch(from #22c55e calc(l + 0.36) c h / 0.15);
  color: var(--color-success-text, #15803d); font: var(--text-sm);
}
.wr-form { display: flex; flex-direction: column; gap: var(--space-3); }
.wr-field { display: flex; flex-direction: column; gap: var(--space-1); }
.wr-label { font: var(--text-sm); font-weight: 500; color: var(--color-text-secondary); }
.req { color: var(--color-error-text, #dc2626); }
.wr-textarea, .wr-input {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--space-2) var(--space-3);
  font: var(--text-body); color: var(--color-text-primary);
  background: var(--color-bg-white, #fff);
  resize: vertical;
}
.wr-input { resize: none; font-family: var(--font-mono); letter-spacing: 0.05em; }
.wr-textarea:focus, .wr-input:focus { outline: none; border-color: var(--color-error-text, #dc2626); }
.wr-confirm-box { display: flex; flex-direction: column; gap: var(--space-2); padding: var(--space-4); background: var(--color-error-bg, #fef2f2); border-radius: var(--radius-md); border: 1px solid var(--color-error-border, #fca5a5); }
.wr-confirm-text { font: var(--text-sm); color: var(--color-text-primary); }
.wr-error { font: var(--text-sm); color: var(--color-error-text, #dc2626); }
.wr-actions { display: flex; align-items: center; justify-content: flex-end; gap: var(--space-2); }
.wr-inactive { font: var(--text-sm); color: var(--color-text-muted); padding: var(--space-2) 0; }
.btn-danger {
  background: var(--color-error-text, #dc2626); color: #fff; border: none;
  padding: var(--space-2) var(--space-4); border-radius: var(--radius-md);
  font: var(--text-body); font-weight: 500; cursor: pointer;
  display: inline-flex; align-items: center; gap: var(--space-2);
}
.btn-danger:disabled { opacity: 0.6; cursor: not-allowed; }
.btn-danger:not(:disabled):hover { background: #b91c1c; }
</style>
