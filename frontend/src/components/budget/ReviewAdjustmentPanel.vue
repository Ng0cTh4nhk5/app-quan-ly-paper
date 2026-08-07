<script setup>
/**
 * ReviewAdjustmentPanel.vue — NCKH inline: xem diff + duyệt/từ chối điều chỉnh dự toán.
 * Dùng trong DieuChinhDuToan.vue để tách logic review.
 * Design: QLNCKH Design System tokens.
 */
import { ref } from 'vue'
import { CheckCircle, XCircle, SlidersHorizontal } from 'lucide-vue-next'
import { formatVND, formatDate } from '@/utils/statusConfig'
import StatusBadge from '@/components/StatusBadge.vue'

const props = defineProps({
  adj: { type: Object, required: true },
  loading: { type: Boolean, default: false },
})
const emit = defineEmits(['approve', 'reject'])

const feedback = ref('')
const error    = ref(null)

function doApprove() {
  error.value = null
  emit('approve', { adjId: props.adj.id })
}

function doReject() {
  if (!feedback.value.trim()) {
    error.value = 'Lý do từ chối là bắt buộc (BR-14).'
    return
  }
  error.value = null
  emit('reject', { adjId: props.adj.id, feedback: feedback.value })
}
</script>

<template>
  <div class="rap-container">
    <!-- Header -->
    <div class="rap-header">
      <div class="rap-meta">
        <SlidersHorizontal :size="16" style="stroke-width:1.75; color: var(--color-accent)" />
        <span class="rap-topic-id mono">Đề tài #{{ adj.topicId }}</span>
        <StatusBadge :status="adj.status" />
      </div>
      <span class="rap-date mono">{{ formatDate(adj.createdAt) }}</span>
    </div>

    <!-- Lý do -->
    <p v-if="adj.reason" class="rap-reason">{{ adj.reason }}</p>

    <!-- Diff Table -->
    <div v-if="adj.items?.length" class="rap-table-wrap">
      <table class="rap-table">
        <thead>
          <tr>
            <th>Khoản mục</th>
            <th class="mono amount">Cũ (đ)</th>
            <th class="mono amount">Mới (đ)</th>
            <th class="mono amount">Δ</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in adj.items" :key="item.id">
            <td>{{ item.itemName }}</td>
            <td class="mono amount muted">{{ formatVND(item.oldAmount) }}</td>
            <td class="mono amount">{{ formatVND(item.newAmount) }}</td>
            <td
              class="mono amount"
              :class="item.newAmount > item.oldAmount ? 'delta-up' : item.newAmount < item.oldAmount ? 'delta-down' : ''"
            >
              {{ item.newAmount >= item.oldAmount ? '+' : '' }}{{ formatVND(item.newAmount - item.oldAmount) }}
            </td>
          </tr>
        </tbody>
        <tfoot>
          <tr class="total-row">
            <td colspan="3" class="total-label">Tổng biến động</td>
            <td class="mono amount" :class="adj.totalDelta > 0 ? 'delta-up' : adj.totalDelta < 0 ? 'delta-down' : ''">
              {{ adj.totalDelta >= 0 ? '+' : '' }}{{ formatVND(adj.totalDelta ?? 0) }}
            </td>
          </tr>
        </tfoot>
      </table>
    </div>

    <!-- Actions: chỉ hiện khi PENDING -->
    <template v-if="adj.status === 'PENDING'">
      <textarea
        v-model="feedback"
        class="rap-textarea"
        rows="2"
        placeholder="Lý do từ chối (bắt buộc khi từ chối, BR-14)..."
      />
      <div v-if="error" class="rap-error">{{ error }}</div>
      <div class="rap-actions">
        <button class="btn-approve" :disabled="loading" @click="doApprove">
          <CheckCircle :size="15" style="stroke-width:1.75" />
          {{ loading ? 'Đang xử lý...' : 'Duyệt' }}
        </button>
        <button class="btn-reject" :disabled="loading" @click="doReject">
          <XCircle :size="15" style="stroke-width:1.75" />
          Từ chối
        </button>
      </div>
    </template>

    <!-- Feedback khi đã xử lý -->
    <div v-else-if="adj.feedback" class="rap-done-feedback">
      <span class="muted-label">Phản hồi:</span> {{ adj.feedback }}
    </div>
  </div>
</template>

<style scoped>
.rap-container { display: flex; flex-direction: column; gap: var(--sp-3, 12px); }
.rap-header { display: flex; justify-content: space-between; align-items: center; }
.rap-meta { display: flex; align-items: center; gap: var(--sp-2, 8px); }
.rap-topic-id { font-size: 11px; font-weight: 600; color: var(--color-accent); }
.rap-date { font-size: 11px; color: var(--color-text-muted); }
.rap-reason { font: var(--text-sm, 13px/1.5 inherit); color: var(--color-text-secondary); margin: 0; }
.rap-table-wrap { border: 1px solid var(--color-border); border-radius: var(--radius-md); overflow: hidden; }
.rap-table { width: 100%; border-collapse: collapse; font-size: 13px; }
.rap-table th {
  padding: 6px 12px; background: var(--color-surface-alt);
  font-size: 11px; font-weight: 600; color: var(--color-text-muted);
  text-align: left; border-bottom: 1px solid var(--color-border);
}
.rap-table td { padding: 7px 12px; border-bottom: 1px solid var(--color-border); color: var(--color-text-primary); }
.rap-table tr:last-child td { border-bottom: none; }
.rap-table tfoot td { border-top: 2px solid var(--color-border); border-bottom: none; }
.amount { text-align: right; }
.muted { color: var(--color-text-muted); }
.delta-up { color: var(--color-success-text, #15803d); font-weight: 600; }
.delta-down { color: var(--color-error-text, #dc2626); font-weight: 600; }
.total-row { background: var(--color-surface-alt); }
.total-label { text-align: right; font-weight: 600; color: var(--color-text-primary); }
.rap-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: 8px 12px; font-size: 13px; color: var(--color-text-primary);
  background: var(--color-bg-white, #fff); resize: vertical; width: 100%; box-sizing: border-box;
}
.rap-textarea:focus { outline: none; border-color: var(--color-accent); }
.rap-error { font-size: 12px; color: var(--color-error-text, #dc2626); }
.rap-actions { display: flex; gap: 8px; }
.btn-approve {
  display: flex; align-items: center; gap: 6px;
  padding: 6px 14px; border-radius: var(--radius-md);
  background: var(--color-success-bg, #f0fdf4); color: var(--color-success-text, #15803d);
  border: 1px solid var(--color-success-border, #bbf7d0);
  font-size: 13px; font-weight: 500; cursor: pointer;
}
.btn-approve:disabled { opacity: 0.6; cursor: not-allowed; }
.btn-approve:not(:disabled):hover { background: var(--color-success-text, #15803d); color: #fff; }
.btn-reject {
  display: flex; align-items: center; gap: 6px;
  padding: 6px 14px; border-radius: var(--radius-md);
  background: var(--color-error-text, #dc2626); color: #fff;
  border: none; font-size: 13px; font-weight: 500; cursor: pointer;
}
.btn-reject:disabled { opacity: 0.6; cursor: not-allowed; }
.btn-reject:not(:disabled):hover { background: #b91c1c; }
.rap-done-feedback { font-size: 12px; color: var(--color-text-secondary); padding: 8px 0; }
.muted-label { font-weight: 600; color: var(--color-text-muted); }
.mono { font-family: var(--font-mono, 'Geist Mono', monospace); }
</style>
