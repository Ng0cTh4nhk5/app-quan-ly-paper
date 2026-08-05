<script setup>
/** DieuChinhDuToan.vue — NCKH: Duyệt yêu cầu điều chỉnh dự toán (1E) */
import { ref, onMounted } from 'vue'
import api from '@/api/axios'
import { formatVND, formatDateTime } from '@/utils/statusConfig'
import { SlidersHorizontal, CheckCircle, XCircle, Inbox } from 'lucide-vue-next'

const list     = ref([])
const loading  = ref(false)
const selected = ref(null)
const feedback = ref('')
const actionLoading = ref(false)
const error    = ref(null)

onMounted(async () => {
  loading.value = true
  try {
    const res = await api.get('/budget-adjustments', { params: { status: 'PENDING' } })
    list.value = Array.isArray(res.data) ? res.data : res.data?.content ?? []
  } catch { list.value = [] } finally { loading.value = false }
})

async function doReview(adj, approved) {
  if (!approved && !feedback.value.trim()) { error.value = 'Vui lòng nhập lý do từ chối. (BR-14)'; return }
  actionLoading.value = true; error.value = null
  try {
    await api.patch(`/budget-adjustments/${adj.id}/review`, { approved, feedback: feedback.value || undefined })
    list.value = list.value.filter(a => a.id !== adj.id)
    selected.value = null; feedback.value = ''
  } catch (e) { error.value = e.response?.data?.message ?? 'Lỗi xử lý.' }
  finally { actionLoading.value = false }
}
</script>

<template>
  <div class="page">
    <header class="page-header">
      <SlidersHorizontal :size="24" style="stroke-width:1.75; color: var(--color-accent)" />
      <div>
        <h1 class="page-title">Điều chỉnh Dự toán</h1>
        <p class="page-sub">Xem xét yêu cầu điều chỉnh dự toán từ giảng viên</p>
      </div>
    </header>

    <div v-if="error" class="error-banner">{{ error }}</div>

    <div v-if="loading" class="skeleton-list">
      <div v-for="i in 3" :key="i" class="skeleton-row" />
    </div>
    <div v-else-if="!list.length" class="empty-state">
      <Inbox :size="32" style="color: var(--color-text-muted)" />
      <p>Không có yêu cầu nào đang chờ duyệt.</p>
    </div>
    <div v-else class="queue-list">
      <div v-for="adj in list" :key="adj.id" class="queue-item"
           :class="{ 'queue-item--active': selected?.id === adj.id }">
        <button class="queue-item-header" @click="selected = selected?.id === adj.id ? null : adj">
          <div class="item-left">
            <span class="topic-code mono">Đề tài #{{ adj.topicId }}</span>
            <span v-if="adj.reason" class="topic-title">{{ adj.reason }}</span>
            <span class="item-count">{{ adj.items?.length ?? 0 }} mục điều chỉnh</span>
          </div>
          <span class="date mono">{{ formatDateTime(adj.createdAt) }}</span>
        </button>

        <Transition name="slide-down">
          <div v-if="selected?.id === adj.id" class="review-box">
            <!-- Diff table -->
            <table v-if="adj.items?.length" class="diff-table">
              <thead>
                <tr><th>Khoản mục</th><th class="mono">Cũ</th><th class="mono">Mới</th><th class="mono">Chênh lệch</th></tr>
              </thead>
              <tbody>
                <tr v-for="item in adj.items" :key="item.id">
                  <td>{{ item.itemName }}</td>
                  <td class="mono amount">{{ formatVND(item.oldAmount) }}</td>
                  <td class="mono amount">{{ formatVND(item.newAmount) }}</td>
                  <td class="mono amount" :class="item.newAmount > item.oldAmount ? 'up' : 'down'">
                    {{ item.newAmount >= item.oldAmount ? '+' : '' }}{{ formatVND(item.newAmount - item.oldAmount) }}
                  </td>
                </tr>
              </tbody>
            </table>

            <textarea v-model="feedback" class="field-textarea" rows="2" placeholder="Lý do từ chối (bắt buộc khi từ chối)..." />
            <div class="confirm-actions">
              <button class="btn-approve" :disabled="actionLoading" @click="doReview(adj, true)">
                <CheckCircle :size="16" style="stroke-width:1.75" /> Duyệt điều chỉnh
              </button>
              <button class="btn-reject" :disabled="actionLoading" @click="doReview(adj, false)">
                <XCircle :size="16" style="stroke-width:1.75" /> Từ chối
              </button>
            </div>
          </div>
        </Transition>
      </div>
    </div>
  </div>
</template>

<style scoped>
.page { max-width: var(--content-max-width); margin: 0 auto; padding: var(--sp-8) var(--sp-6); display: flex; flex-direction: column; gap: var(--sp-6); }
.page-header { display: flex; align-items: center; gap: var(--sp-3); }
.page-title { font: var(--text-h1); color: var(--color-text-primary); margin: 0; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }
.error-banner { padding: var(--sp-3); background: var(--color-error-bg); border: 1px solid var(--color-error-border); border-radius: var(--radius-md); color: var(--color-error-text); font: var(--text-body); }
.skeleton-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.skeleton-row { height: 72px; border-radius: var(--radius-lg); background: linear-gradient(90deg, var(--color-border) 25%, var(--color-surface-alt) 50%, var(--color-border) 75%); background-size: 200% 100%; animation: shimmer 1.4s infinite; }
@keyframes shimmer { to { background-position: -200% 0; } }
.empty-state { display: flex; flex-direction: column; align-items: center; gap: var(--sp-3); padding: var(--sp-16); text-align: center; color: var(--color-text-muted); }
.queue-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.queue-item { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-bg-white,#fff); overflow: hidden; transition: border-color var(--transition-fast); }
.queue-item--active { border-color: var(--color-accent); }
.queue-item-header { width: 100%; display: flex; justify-content: space-between; align-items: flex-start; padding: var(--sp-4); background: transparent; border: none; cursor: pointer; text-align: left; gap: var(--sp-3); }
.queue-item-header:hover { background: var(--color-surface-alt); }
.item-left { display: flex; flex-direction: column; gap: 2px; }
.topic-code { font-family: var(--font-mono); font-size: 11px; color: var(--color-accent); font-weight: 600; }
.topic-title { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; }
.item-count { font: var(--text-body-sm); color: var(--color-text-muted); }
.date { font-family: var(--font-mono); font-size: 11px; color: var(--color-text-muted); }
.review-box { border-top: 1px solid var(--color-border); padding: var(--sp-4); display: flex; flex-direction: column; gap: var(--sp-3); }
.diff-table { width: 100%; border-collapse: collapse; font: var(--text-body-sm); }
.diff-table th { text-align: left; padding: var(--sp-2) var(--sp-3); background: var(--color-surface-alt); font-weight: 600; font-size: 11px; color: var(--color-text-muted); border-bottom: 1px solid var(--color-border); }
.diff-table td { padding: var(--sp-2) var(--sp-3); border-bottom: 1px solid var(--color-border); color: var(--color-text-primary); }
.diff-table tr:last-child td { border-bottom: none; }
.amount { text-align: right; }
.up { color: var(--color-success-text); }
.down { color: var(--color-error-text); }
.field-textarea { border: 1px solid var(--color-border); border-radius: var(--radius-md); padding: var(--sp-2) var(--sp-3); font: var(--text-body); background: var(--color-bg-white,#fff); resize: vertical; width: 100%; box-sizing: border-box; }
.confirm-actions { display: flex; gap: var(--sp-3); }
.btn-approve { display: flex; align-items: center; gap: var(--sp-2); padding: var(--sp-2) var(--sp-4); background: var(--color-success-bg); color: var(--color-success-text); border: 1px solid var(--color-success-border); border-radius: var(--radius-md); font: var(--text-body); font-weight: 500; cursor: pointer; }
.btn-reject { display: flex; align-items: center; gap: var(--sp-2); padding: var(--sp-2) var(--sp-4); background: var(--color-error-text); color: #fff; border: none; border-radius: var(--radius-md); font: var(--text-body); font-weight: 500; cursor: pointer; }
.btn-approve:disabled, .btn-reject:disabled { opacity: 0.6; cursor: not-allowed; }
.mono { font-family: var(--font-mono); }
.slide-down-enter-active, .slide-down-leave-active { transition: all 0.2s ease; }
.slide-down-enter-from, .slide-down-leave-to { opacity: 0; transform: translateY(-6px); }
</style>
