<script setup>
/**
 * F-NK-15 — P.NCKH duyệt yêu cầu điều chỉnh dự toán: GET /budget-adjustments?status=PENDING (kèm đề tài).
 * Duyệt → dự toán lên phiên bản mới; từ chối bắt buộc lý do (BR-14).
 */
import { ref, onMounted } from 'vue'
import api from '@/api/axios'
import { useToast } from '@/composables/useToast'
import { apiErrorMessage } from '@/utils/apiError'
import { validateLyDo } from '@/utils/formRules'
import { formatVND, formatDateTime } from '@/utils/statusConfig'
import { SlidersHorizontal, CheckCircle, XCircle, Inbox } from '@lucide/vue'

const toast = useToast()
const list = ref([])
const loading = ref(false)
const selected = ref(null)
const feedback = ref('')
const actionLoading = ref(false)
const error = ref('')
const formError = ref('')

onMounted(load)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await api.get('/budget-adjustments', { params: { status: 'PENDING' } })
    list.value = Array.isArray(res.data) ? res.data : []
  } catch (e) {
    list.value = []
    error.value = apiErrorMessage(e, 'Không thể tải danh sách yêu cầu điều chỉnh dự toán.')
  } finally {
    loading.value = false
  }
}

function chon(adj) {
  selected.value = selected.value?.id === adj.id ? null : adj
  feedback.value = ''
  formError.value = ''
}

async function doReview(adj, approved) {
  formError.value = approved ? '' : validateLyDo(feedback.value, 'Lý do từ chối')
  if (formError.value) return
  actionLoading.value = true
  try {
    await api.patch(`/budget-adjustments/${adj.id}/review`, {
      approved,
      feedback: feedback.value.trim() || undefined,
    })
    list.value = list.value.filter(a => a.id !== adj.id)
    selected.value = null
    feedback.value = ''
    toast.success(approved ? 'Đã duyệt điều chỉnh dự toán.' : 'Đã từ chối yêu cầu điều chỉnh.')
  } catch (e) {
    formError.value = apiErrorMessage(e, 'Xử lý yêu cầu điều chỉnh thất bại.')
  } finally {
    actionLoading.value = false
  }
}

const delta = (item) => Number(item.newAmount) - Number(item.oldAmount)
const signed = (v) => `${Number(v) > 0 ? '+' : ''}${formatVND(v)}`
</script>

<template>
  <div class="page">
    <header class="page-header">
      <div class="header-left">
        <SlidersHorizontal :size="24" class="text-accent" />
        <div>
          <h1 class="page-title">Điều chỉnh dự toán</h1>
          <p class="page-sub">Xem xét yêu cầu điều chỉnh dự toán từ giảng viên</p>
        </div>
      </div>
      <span class="badge badge-info">{{ list.length }} chờ duyệt</span>
    </header>

    <div v-if="error" class="alert alert-danger" role="alert">{{ error }}</div>

    <div v-if="loading" class="skeleton-list">
      <div v-for="i in 3" :key="i" class="skeleton-row" />
    </div>
    <div v-else-if="!list.length && !error" class="empty-state">
      <Inbox :size="32" />
      <p>Không có yêu cầu nào đang chờ duyệt.</p>
    </div>
    <div v-else class="queue-list">
      <div
        v-for="adj in list"
        :key="adj.id"
        class="queue-item"
        :class="{ 'queue-item--active': selected?.id === adj.id }"
      >
        <button class="queue-item-header" @click="chon(adj)">
          <div class="item-left">
            <span class="topic-code">{{ adj.deTai?.maSo ?? `Đề tài #${adj.topicId}` }}</span>
            <span class="topic-title">{{ adj.deTai?.tenDeTai }}</span>
            <span class="item-sub">
              <template v-if="adj.deTai?.chuNhiem">Chủ nhiệm: {{ adj.deTai.chuNhiem }} · </template>
              {{ adj.items?.length ?? 0 }} khoản mục · chênh lệch {{ signed(adj.chenhLech) }}
            </span>
          </div>
          <span class="date">{{ formatDateTime(adj.createdAt) }}</span>
        </button>

        <div v-if="selected?.id === adj.id" class="review-box">
          <p class="text-sm"><strong>Lý do:</strong> {{ adj.reason }}</p>
          <p class="text-sm text-muted">Dựa trên dự toán phiên bản {{ adj.basedOnVersion }}</p>

          <table v-if="adj.items?.length" class="diff-table">
            <thead>
              <tr><th>Khoản mục</th><th class="amount">Cũ</th><th class="amount">Mới</th><th class="amount">Chênh lệch</th></tr>
            </thead>
            <tbody>
              <tr v-for="item in adj.items" :key="item.id">
                <td>{{ item.itemName }}</td>
                <td class="amount">{{ formatVND(item.oldAmount) }}</td>
                <td class="amount">{{ formatVND(item.newAmount) }}</td>
                <td class="amount" :class="delta(item) > 0 ? 'up' : 'down'">{{ signed(delta(item)) }}</td>
              </tr>
            </tbody>
          </table>

          <div class="form-group">
            <label class="form-label" :for="'fb-' + adj.id">Ghi chú / lý do từ chối</label>
            <textarea
              :id="'fb-' + adj.id"
              v-model="feedback"
              class="form-textarea"
              rows="2"
              maxlength="2000"
              placeholder="Bắt buộc khi từ chối..."
            ></textarea>
          </div>
          <div v-if="formError" class="alert alert-danger" role="alert">{{ formError }}</div>
          <div class="confirm-actions">
            <button class="btn btn-success" :disabled="actionLoading" @click="doReview(adj, true)">
              <CheckCircle :size="16" /> Duyệt điều chỉnh
            </button>
            <button class="btn btn-danger" :disabled="actionLoading" @click="doReview(adj, false)">
              <XCircle :size="16" /> Từ chối
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.page { max-width: var(--content-max-width); margin: 0 auto; padding: var(--space-8) var(--space-6); display: flex; flex-direction: column; gap: var(--space-6); }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; gap: var(--space-3); flex-wrap: wrap; }
.header-left { display: flex; align-items: center; gap: var(--space-3); }
.page-title { font: var(--text-h1); color: var(--color-text-primary); margin: 0; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }
.text-accent { color: var(--color-accent); }
.skeleton-list { display: flex; flex-direction: column; gap: var(--space-3); }
.skeleton-row { height: 72px; border-radius: var(--radius-lg); background: linear-gradient(90deg, var(--color-border) 25%, var(--color-surface-alt) 50%, var(--color-border) 75%); background-size: 200% 100%; animation: shimmer 1.4s infinite; }
@keyframes shimmer { to { background-position: -200% 0; } }
.empty-state { display: flex; flex-direction: column; align-items: center; gap: var(--space-3); padding: var(--space-12); text-align: center; color: var(--color-text-muted); }
.queue-list { display: flex; flex-direction: column; gap: var(--space-3); }
.queue-item { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); overflow: hidden; transition: border-color var(--transition-fast); }
.queue-item--active { border-color: var(--color-accent); }
.queue-item-header { width: 100%; display: flex; justify-content: space-between; align-items: flex-start; padding: var(--space-4); background: transparent; border: none; cursor: pointer; text-align: left; gap: var(--space-3); }
.queue-item-header:hover { background: var(--color-surface-alt); }
.item-left { display: flex; flex-direction: column; gap: 2px; }
.topic-code { font-family: var(--font-mono); font-size: 11px; color: var(--color-accent); font-weight: 600; }
.topic-title { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; }
.item-sub { font: var(--text-sm); color: var(--color-text-muted); }
.date { font-family: var(--font-mono); font-size: 11px; color: var(--color-text-muted); flex-shrink: 0; }
.review-box { border-top: 1px solid var(--color-border); padding: var(--space-4); display: flex; flex-direction: column; gap: var(--space-3); background: var(--color-surface-alt); }
.review-box p { margin: 0; }
.diff-table { width: 100%; border-collapse: collapse; font: var(--text-sm); background: var(--color-surface); }
.diff-table th { text-align: left; padding: var(--space-2) var(--space-3); font-weight: 600; font-size: 11px; color: var(--color-text-muted); border-bottom: 1px solid var(--color-border); }
.diff-table td { padding: var(--space-2) var(--space-3); border-bottom: 1px solid var(--color-border); color: var(--color-text-primary); }
.diff-table tr:last-child td { border-bottom: none; }
.diff-table .amount { text-align: right; font-family: var(--font-mono); }
.up { color: var(--color-success-text); }
.down { color: var(--color-error-text); }
.confirm-actions { display: flex; gap: var(--space-3); }
</style>
