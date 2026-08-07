<script setup>
/**
 * DanhSachGiaHan.vue â€” NCKH: Queue gia han cho duyet.
 * Da refactor dung ReviewExtensionPanel component.
 */
import { ref, onMounted } from 'vue'
import api from '@/api/axios'
import { formatDate } from '@/utils/statusConfig'
import { Clock, Inbox, Layers } from 'lucide-vue-next'
import ReviewExtensionPanel from '@/components/giahan/ReviewExtensionPanel.vue'
import BulkExtendModal from '@/components/giahan/BulkExtendModal.vue'

const list          = ref([])
const loading       = ref(false)
const selected      = ref(null)
const actionLoading = ref(false)
const error         = ref(null)
const showBulkModal = ref(false)

onMounted(() => fetchList())

async function fetchList() {
  loading.value = true
  error.value = null
  try {
    const res = await api.get('/extensions', { params: { status: 'PENDING' } })
    list.value = Array.isArray(res.data) ? res.data : res.data?.content ?? []
  } catch (e) {
    error.value = 'Khong the tai danh sach gia han.'
  } finally { loading.value = false }
}

async function handleApprove(ext, { newEndDate }) {
  actionLoading.value = true
  error.value = null
  try {
    await api.patch(`/extensions/${ext.id}/review`, {
      decision: 'APPROVED',
      approvedEndDate: newEndDate,
    })
    list.value = list.value.filter(e => e.id !== ext.id)
    selected.value = null
  } catch (e) {
    error.value = e.response?.data?.message ?? 'Loi duyet gia han.'
  } finally { actionLoading.value = false }
}

async function handleReject(ext, { feedback }) {
  actionLoading.value = true
  error.value = null
  try {
    await api.patch(`/extensions/${ext.id}/review`, { decision: 'REJECTED', feedback })
    list.value = list.value.filter(e => e.id !== ext.id)
    selected.value = null
  } catch (e) {
    error.value = e.response?.data?.message ?? 'Loi tu choi gia han.'
  } finally { actionLoading.value = false }
}

function onBulkSuccess() {
  showBulkModal.value = false
  fetchList()
}
</script>

<template>
  <div class="page">
    <header class="page-header">
      <div class="header-left">
        <Clock :size="24" style="stroke-width:1.75; color: var(--color-accent)" />
        <div>
          <h1 class="page-title">Duyet Gia han</h1>
          <p class="page-sub">Xem xet cac de nghi gia han thuc hien de tai</p>
        </div>
      </div>
      <div class="header-right">
        <span class="count-badge">{{ list.length }} cho duyet</span>
        <button class="btn-bulk" @click="showBulkModal = true">
          <Layers :size="16" style="stroke-width:1.75" />
          Gia han hang loat
        </button>
      </div>
    </header>

    <div v-if="error" class="error-banner">{{ error }}</div>

    <div v-if="loading" class="skeleton-list">
      <div v-for="i in 3" :key="i" class="skeleton-row" />
    </div>

    <div v-else-if="!list.length" class="empty-state">
      <Inbox :size="32" style="color: var(--color-text-muted)" />
      <p class="empty-title">Khong co yeu cau nao</p>
    </div>

    <div v-else class="queue-list">
      <div
        v-for="ext in list"
        :key="ext.id"
        class="queue-item"
        :class="{ 'queue-item--active': selected?.id === ext.id }"
      >
        <button
          class="queue-item-header"
          @click="selected = selected?.id === ext.id ? null : ext"
        >
          <div class="item-left">
            <span class="topic-code mono">De tai #{{ ext.topicId }}</span>
            <span class="topic-title">De xuat: {{ formatDate(ext.proposedEndDate) }}</span>
            <span v-if="ext.reason" class="topic-sub">{{ ext.reason }}</span>
          </div>
          <span class="date mono">{{ formatDate(ext.requestedAt) }}</span>
        </button>

        <Transition name="slide-down">
          <ReviewExtensionPanel
            v-if="selected?.id === ext.id"
            :extension="ext"
            :loading="actionLoading"
            @approve="(payload) => handleApprove(ext, payload)"
            @reject="(payload) => handleReject(ext, payload)"
          />
        </Transition>
      </div>
    </div>

    <!-- Modal gia han hang loat -->
    <Teleport to="body">
      <BulkExtendModal
        v-if="showBulkModal"
        :so-luong-de-tai="0"
        @close="showBulkModal = false"
        @success="onBulkSuccess"
      />
    </Teleport>
  </div>
</template>

<style scoped>
.page { max-width: var(--content-max-width); margin: 0 auto; padding: var(--sp-8) var(--sp-6); display: flex; flex-direction: column; gap: var(--sp-6); }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: var(--sp-3); }
.header-left { display: flex; align-items: center; gap: var(--sp-3); }
.header-right { display: flex; align-items: center; gap: var(--sp-3); }
.page-title { font: var(--text-h1); color: var(--color-text-primary); margin: 0; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }
.count-badge { padding: var(--sp-1) var(--sp-3); background: var(--color-info-bg); border: 1px solid var(--color-info-border); border-radius: 99px; font-size: 12px; font-weight: 600; color: var(--color-accent); font-family: var(--font-mono); }

.btn-bulk {
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-4);
  background: transparent; color: var(--color-text-secondary);
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  font: var(--text-body); cursor: pointer;
  transition: background var(--transition-fast), color var(--transition-fast);
  min-height: 36px;
}
.btn-bulk:hover { background: var(--color-surface-alt); color: var(--color-text-primary); }

.error-banner { padding: var(--sp-3); background: var(--color-error-bg); border: 1px solid var(--color-error-border); border-radius: var(--radius-md); color: var(--color-error-text); font: var(--text-body); }
.skeleton-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.skeleton-row { height: 72px; border-radius: var(--radius-lg); background: linear-gradient(90deg, var(--color-border) 25%, var(--color-surface-alt) 50%, var(--color-border) 75%); background-size: 200% 100%; animation: shimmer 1.4s infinite; }
@keyframes shimmer { to { background-position: -200% 0; } }

.empty-state { display: flex; flex-direction: column; align-items: center; gap: var(--sp-3); padding: var(--sp-16) var(--sp-6); text-align: center; }
.empty-title { font: var(--text-h3); color: var(--color-text-primary); margin: 0; }

.queue-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.queue-item { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface, #fff); overflow: hidden; transition: border-color var(--transition-fast); }
.queue-item--active { border-color: var(--color-accent); }
.queue-item-header { width: 100%; display: flex; justify-content: space-between; align-items: flex-start; padding: var(--sp-4); background: transparent; border: none; cursor: pointer; text-align: left; gap: var(--sp-3); }
.queue-item-header:hover { background: var(--color-surface-alt); }
.item-left { display: flex; flex-direction: column; gap: 2px; }
.topic-code { font-family: var(--font-mono); font-size: 11px; color: var(--color-accent); font-weight: 600; }
.topic-title { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; }
.topic-sub { font: var(--text-body-sm, 12px/1.4 var(--font-sans)); color: var(--color-text-muted); }
.date { font-family: var(--font-mono); font-size: 11px; color: var(--color-text-muted); flex-shrink: 0; }

</style>