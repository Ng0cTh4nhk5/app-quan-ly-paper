<script setup>
/**
 * F-NK-12 — P.NCKH duyệt đề nghị gia hạn: GET /extensions?status=PENDING (kèm đề tài),
 * duyệt/từ chối inline; F-NK-13 gia hạn hàng loạt.
 */
import { ref, onMounted } from 'vue'
import api from '@/api/axios'
import { useToast } from '@/composables/useToast'
import { apiErrorMessage } from '@/utils/apiError'
import { formatDate, formatDateTime } from '@/utils/statusConfig'
import { Clock, Inbox, Layers } from '@lucide/vue'
import ReviewExtensionPanel from '@/components/giahan/ReviewExtensionPanel.vue'
import BulkExtendModal from '@/components/giahan/BulkExtendModal.vue'

const toast = useToast()
const list = ref([])
const loading = ref(false)
const selected = ref(null)
const actionLoading = ref(false)
const error = ref('')
const showBulkModal = ref(false)
const soDangThucHien = ref(null)

onMounted(fetchList)

async function fetchList() {
  loading.value = true
  error.value = ''
  try {
    const res = await api.get('/extensions', { params: { status: 'PENDING' } })
    list.value = Array.isArray(res.data) ? res.data : []
  } catch (e) {
    list.value = []
    error.value = apiErrorMessage(e, 'Không thể tải danh sách đề nghị gia hạn.')
  } finally {
    loading.value = false
  }
}

async function review(ext, body, okMsg) {
  actionLoading.value = true
  error.value = ''
  try {
    await api.patch(`/extensions/${ext.id}/review`, body)
    list.value = list.value.filter(e => e.id !== ext.id)
    selected.value = null
    toast.success(okMsg)
  } catch (e) {
    error.value = apiErrorMessage(e, 'Xử lý đề nghị gia hạn thất bại.')
  } finally {
    actionLoading.value = false
  }
}

function handleApprove(ext, { newEndDate }) {
  return review(ext, { decision: 'APPROVED', approvedEndDate: newEndDate }, 'Đã duyệt gia hạn.')
}

function handleReject(ext, { feedback }) {
  return review(ext, { decision: 'REJECTED', feedback }, 'Đã từ chối đề nghị gia hạn.')
}

async function openBulk() {
  showBulkModal.value = true
  try {
    const res = await api.get('/de-tai', { params: { trangThai: 'DANG_THUC_HIEN', page: 0, size: 1 } })
    soDangThucHien.value = res.data?.totalElements ?? null
  } catch {
    soDangThucHien.value = null // modal hiển thị "tất cả" khi không đếm được
  }
}

function onBulkSuccess(data) {
  showBulkModal.value = false
  toast.success(data?.message ?? 'Đã gia hạn hàng loạt.')
  fetchList()
}
</script>

<template>
  <div class="page">
    <header class="page-header">
      <div class="header-left">
        <Clock :size="24" class="text-accent" />
        <div>
          <h1 class="page-title">Duyệt gia hạn</h1>
          <p class="page-sub">Xem xét các đề nghị gia hạn thời gian thực hiện đề tài</p>
        </div>
      </div>
      <div class="header-right">
        <span class="badge badge-info">{{ list.length }} chờ duyệt</span>
        <button class="btn btn-secondary" @click="openBulk">
          <Layers :size="16" /> Gia hạn hàng loạt
        </button>
      </div>
    </header>

    <div v-if="error" class="alert alert-danger" role="alert">{{ error }}</div>

    <div v-if="loading" class="skeleton-list">
      <div v-for="i in 3" :key="i" class="skeleton-row" />
    </div>

    <div v-else-if="!list.length && !error" class="empty-state">
      <Inbox :size="32" class="text-muted" />
      <p class="empty-title">Không có đề nghị gia hạn nào đang chờ duyệt</p>
    </div>

    <div v-else class="queue-list">
      <div
        v-for="ext in list"
        :key="ext.id"
        class="queue-item"
        :class="{ 'queue-item--active': selected?.id === ext.id }"
      >
        <button class="queue-item-header" @click="selected = selected?.id === ext.id ? null : ext">
          <div class="item-left">
            <span class="topic-code">{{ ext.deTai?.maSo ?? `Đề tài #${ext.topicId}` }}</span>
            <span class="topic-title">{{ ext.deTai?.tenDeTai }}</span>
            <span class="topic-sub">
              <template v-if="ext.deTai?.chuNhiem">Chủ nhiệm: {{ ext.deTai.chuNhiem }} · </template>
              Đề xuất kết thúc: {{ formatDate(ext.proposedEndDate) }} (hiện tại {{ formatDate(ext.previousEndDate) }})
            </span>
          </div>
          <span class="date">{{ formatDateTime(ext.requestedAt) }}</span>
        </button>

        <ReviewExtensionPanel
          v-if="selected?.id === ext.id"
          :extension="ext"
          :loading="actionLoading"
          @approve="(payload) => handleApprove(ext, payload)"
          @reject="(payload) => handleReject(ext, payload)"
        />
      </div>
    </div>

    <Teleport to="body">
      <BulkExtendModal
        v-if="showBulkModal"
        :so-luong-de-tai="soDangThucHien"
        @close="showBulkModal = false"
        @success="onBulkSuccess"
      />
    </Teleport>
  </div>
</template>

<style scoped>
.page { max-width: var(--content-max-width); margin: 0 auto; padding: var(--space-8) var(--space-6); display: flex; flex-direction: column; gap: var(--space-6); }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: var(--space-3); }
.header-left, .header-right { display: flex; align-items: center; gap: var(--space-3); }
.page-title { font: var(--text-h1); color: var(--color-text-primary); margin: 0; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }
.text-accent { color: var(--color-accent); }

.skeleton-list { display: flex; flex-direction: column; gap: var(--space-3); }
.skeleton-row { height: 72px; border-radius: var(--radius-lg); background: linear-gradient(90deg, var(--color-border) 25%, var(--color-surface-alt) 50%, var(--color-border) 75%); background-size: 200% 100%; animation: shimmer 1.4s infinite; }
@keyframes shimmer { to { background-position: -200% 0; } }

.empty-state { display: flex; flex-direction: column; align-items: center; gap: var(--space-3); padding: var(--space-12) var(--space-6); text-align: center; }
.empty-title { font: var(--text-h3); color: var(--color-text-primary); margin: 0; }

.queue-list { display: flex; flex-direction: column; gap: var(--space-3); }
.queue-item { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); overflow: hidden; transition: border-color var(--transition-fast); }
.queue-item--active { border-color: var(--color-accent); }
.queue-item-header { width: 100%; display: flex; justify-content: space-between; align-items: flex-start; padding: var(--space-4); background: transparent; border: none; cursor: pointer; text-align: left; gap: var(--space-3); }
.queue-item-header:hover { background: var(--color-surface-alt); }
.item-left { display: flex; flex-direction: column; gap: 2px; }
.topic-code { font-family: var(--font-mono); font-size: 11px; color: var(--color-accent); font-weight: 600; }
.topic-title { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; }
.topic-sub { font: var(--text-sm); color: var(--color-text-muted); }
.date { font-family: var(--font-mono); font-size: 11px; color: var(--color-text-muted); flex-shrink: 0; }
</style>
