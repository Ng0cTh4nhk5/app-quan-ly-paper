<script setup>
/**
 * DanhSachGiaHan.vue — NCKH: Queue gia hạn chờ duyệt.
 * TODO Sprint N+1 1B: Implement đầy đủ sau khi merge 1A.
 */
import { ref, onMounted } from 'vue'
import api from '@/api/axios'
import { formatDate } from '@/utils/statusConfig'
import { Clock, CheckCircle, XCircle, Inbox } from 'lucide-vue-next'

const list        = ref([])
const loading     = ref(false)
const selected    = ref(null)
const feedback    = ref('')
const actionLoading = ref(false)
const error       = ref(null)

onMounted(async () => {
  loading.value = true
  try {
    const res = await api.get('/extensions', { params: { status: 'PENDING' } })
    list.value = Array.isArray(res.data) ? res.data : res.data?.content ?? []
  } catch (e) {
    error.value = 'Không thể tải danh sách gia hạn.'
  } finally { loading.value = false }
})

async function approve(ext) {
  actionLoading.value = true
  try {
    await api.patch(`/extensions/${ext.id}/review`, {
      decision: 'APPROVED',
      approvedEndDate: ext.proposedEndDate,
    })
    list.value = list.value.filter(e => e.id !== ext.id)
    selected.value = null
  } catch (e) { error.value = e.response?.data?.message ?? 'Lỗi duyệt gia hạn.' }
  finally { actionLoading.value = false }
}

async function reject(ext) {
  if (!feedback.value.trim()) { error.value = 'Vui lòng nhập lý do từ chối.'; return }
  actionLoading.value = true
  try {
    await api.patch(`/extensions/${ext.id}/review`, { decision: 'REJECTED', feedback: feedback.value })
    list.value = list.value.filter(e => e.id !== ext.id)
    selected.value = null; feedback.value = ''
  } catch (e) { error.value = e.response?.data?.message ?? 'Lỗi từ chối gia hạn.' }
  finally { actionLoading.value = false }
}
</script>

<template>
  <div class="page">
    <header class="page-header">
      <div class="header-left">
        <Clock :size="24" style="stroke-width:1.75; color: var(--color-accent)" />
        <div>
          <h1 class="page-title">Duyệt Gia hạn</h1>
          <p class="page-sub">Xem xét các đề nghị gia hạn thực hiện đề tài</p>
        </div>
      </div>
      <span class="count-badge">{{ list.length }} chờ duyệt</span>
    </header>

    <div v-if="error" class="error-banner">{{ error }}</div>

    <div v-if="loading" class="skeleton-list">
      <div v-for="i in 3" :key="i" class="skeleton-row" />
    </div>

    <div v-else-if="!list.length" class="empty-state">
      <Inbox :size="32" style="color: var(--color-text-muted)" />
      <p class="empty-title">Không có yêu cầu nào</p>
    </div>

    <div v-else class="queue-list">
      <div v-for="ext in list" :key="ext.id" class="queue-item"
           :class="{ 'queue-item--active': selected?.id === ext.id }">
        <button class="queue-item-header" @click="selected = selected?.id === ext.id ? null : ext">
          <div class="item-left">
            <span class="topic-code mono">Đề tài #{{ ext.topicId }}</span>
            <span class="topic-title">Ngày đề xuất: {{ formatDate(ext.proposedEndDate) }}</span>
            <span v-if="ext.reason" class="topic-sub">{{ ext.reason }}</span>
          </div>
          <span class="date mono">{{ formatDate(ext.requestedAt) }}</span>
        </button>

        <Transition name="slide-down">
          <div v-if="selected?.id === ext.id" class="review-box">
            <div class="review-actions">
              <button class="btn-approve" :disabled="actionLoading" @click="approve(ext)">
                <CheckCircle :size="16" style="stroke-width:1.75" /> Duyệt ({{ formatDate(ext.proposedEndDate) }})
              </button>
              <div class="reject-wrap">
                <textarea v-model="feedback" class="field-textarea" rows="2" placeholder="Lý do từ chối..." />
                <button class="btn-reject" :disabled="actionLoading" @click="reject(ext)">
                  <XCircle :size="16" style="stroke-width:1.75" /> Từ chối
                </button>
              </div>
            </div>
          </div>
        </Transition>
      </div>
    </div>
  </div>
</template>

<style scoped>
.page { max-width: var(--content-max-width); margin: 0 auto; padding: var(--sp-8) var(--sp-6); display: flex; flex-direction: column; gap: var(--sp-6); }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; }
.header-left { display: flex; align-items: center; gap: var(--sp-3); }
.page-title { font: var(--text-h1); color: var(--color-text-primary); margin: 0; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }
.count-badge { padding: var(--sp-1) var(--sp-3); background: var(--color-info-bg); border: 1px solid var(--color-info-border); border-radius: 99px; font-size: 12px; font-weight: 600; color: var(--color-accent); font-family: var(--font-mono); }
.error-banner { padding: var(--sp-3); background: var(--color-error-bg); border: 1px solid var(--color-error-border); border-radius: var(--radius-md); color: var(--color-error-text); font: var(--text-body); }
.skeleton-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.skeleton-row { height: 72px; border-radius: var(--radius-lg); background: linear-gradient(90deg, var(--color-border) 25%, var(--color-surface-alt) 50%, var(--color-border) 75%); background-size: 200% 100%; animation: shimmer 1.4s infinite; }
@keyframes shimmer { to { background-position: -200% 0; } }
.empty-state { display: flex; flex-direction: column; align-items: center; gap: var(--sp-3); padding: var(--sp-16) var(--sp-6); text-align: center; }
.empty-title { font: var(--text-h3); color: var(--color-text-primary); margin: 0; }
.queue-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.queue-item { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-bg-white, #fff); overflow: hidden; transition: border-color var(--transition-fast); }
.queue-item--active { border-color: var(--color-accent); }
.queue-item-header { width: 100%; display: flex; justify-content: space-between; align-items: flex-start; padding: var(--sp-4); background: transparent; border: none; cursor: pointer; text-align: left; gap: var(--sp-3); }
.queue-item-header:hover { background: var(--color-surface-alt); }
.item-left { display: flex; flex-direction: column; gap: 2px; }
.topic-code { font-family: var(--font-mono); font-size: 11px; color: var(--color-accent); font-weight: 600; }
.topic-title { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; }
.topic-sub { font: var(--text-body-sm); color: var(--color-text-muted); }
.date { font-family: var(--font-mono); font-size: 11px; color: var(--color-text-muted); flex-shrink: 0; }
.review-box { border-top: 1px solid var(--color-border); padding: var(--sp-4); background: var(--color-surface-alt); }
.review-actions { display: flex; flex-direction: column; gap: var(--sp-3); }
.btn-approve { display: flex; align-items: center; gap: var(--sp-2); padding: var(--sp-2) var(--sp-4); background: var(--color-success-bg); color: var(--color-success-text); border: 1px solid var(--color-success-border); border-radius: var(--radius-md); font: var(--text-body); font-weight: 500; cursor: pointer; }
.btn-approve:disabled { opacity: 0.6; cursor: not-allowed; }
.reject-wrap { display: flex; flex-direction: column; gap: var(--sp-2); }
.field-textarea { border: 1px solid var(--color-border); border-radius: var(--radius-md); padding: var(--sp-2) var(--sp-3); font: var(--text-body); color: var(--color-text-primary); background: var(--color-bg-white, #fff); resize: vertical; }
.btn-reject { display: flex; align-items: center; gap: var(--sp-2); padding: var(--sp-2) var(--sp-4); background: var(--color-error-bg); color: var(--color-error-text); border: 1px solid var(--color-error-border); border-radius: var(--radius-md); font: var(--text-body); font-weight: 500; cursor: pointer; align-self: flex-end; }
.btn-reject:disabled { opacity: 0.6; cursor: not-allowed; }
.mono { font-family: var(--font-mono); }
.slide-down-enter-active, .slide-down-leave-active { transition: all 0.2s ease; }
.slide-down-enter-from, .slide-down-leave-to { opacity: 0; transform: translateY(-6px); }
</style>
