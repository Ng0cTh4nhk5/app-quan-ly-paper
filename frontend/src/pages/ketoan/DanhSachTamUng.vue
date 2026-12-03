<script setup>
/**
 * F-KT-01 — Kế toán duyệt đề nghị tạm ứng: GET /advances?status=CHO_DUYET (kèm đề tài + hạn mức còn lại),
 * duyệt/từ chối inline bằng ReviewAdvancePanel.
 */
import { ref, computed, onMounted } from 'vue'
import ReviewAdvancePanel from '@/components/tamung/ReviewAdvancePanel.vue'
import { formatVND, formatDateTime } from '@/utils/statusConfig'
import { apiErrorMessage } from '@/utils/apiError'
import { CircleDollarSign, Search, Inbox } from '@lucide/vue'
import api from '@/api/axios'

const pendingList  = ref([])
const loadingAll   = ref(false)
const loadError    = ref(null)
const searchText   = ref('')
const selectedItem = ref(null)

onMounted(loadAll)

async function loadAll() {
  loadingAll.value = true
  loadError.value = null
  try {
    const res = await api.get('/advances', { params: { status: 'CHO_DUYET' } })
    pendingList.value = Array.isArray(res.data) ? res.data : []
  } catch (e) {
    pendingList.value = []
    loadError.value = apiErrorMessage(e, 'Không thể tải danh sách đề nghị tạm ứng.')
  } finally {
    loadingAll.value = false
  }
}

const filtered = computed(() => {
  const q = searchText.value.toLowerCase().trim()
  if (!q) return pendingList.value
  return pendingList.value.filter(a =>
    a.deTai?.maSo?.toLowerCase().includes(q) ||
    a.deTai?.tenDeTai?.toLowerCase().includes(q) ||
    a.deTai?.chuNhiem?.toLowerCase().includes(q) ||
    String(a.dotThu).includes(q)
  )
})

function selectItem(item) {
  selectedItem.value = selectedItem.value?.id === item.id ? null : item
}

function onDone(updated) {
  const idx = pendingList.value.findIndex(a => String(a.id) === String(updated.id))
  if (idx !== -1) pendingList.value.splice(idx, 1)
  selectedItem.value = null
}
</script>

<template>
  <div class="page">

    <!-- Page header -->
    <header class="page-header">
      <div class="header-left">
        <CircleDollarSign :size="24" style="stroke-width:1.75; color: oklch(0.70 0.12 220)" />
        <div>
          <h1 class="page-title">Đề nghị Tạm ứng</h1>
          <p class="page-sub">Duyệt đề nghị tạm ứng kinh phí từ giảng viên</p>
        </div>
      </div>
      <div class="header-badge">
        <span class="count-badge">{{ filtered.length }} chờ duyệt</span>
      </div>
    </header>

    <!-- Filter bar -->
    <div class="filter-bar">
      <div class="search-wrap">
        <Search :size="16" style="stroke-width:1.75; color: var(--color-text-muted)" />
        <input
          v-model="searchText"
          type="text"
          class="search-input"
          placeholder="Tìm theo mã đề tài, tên..."
        />
      </div>
    </div>

    <div v-if="loadError" class="alert alert-danger" role="alert">{{ loadError }}</div>

    <!-- Loading skeleton -->
    <div v-if="loadingAll" class="skeleton-list">
      <div v-for="i in 4" :key="i" class="skeleton-row" />
    </div>

    <!-- Empty state -->
    <div v-else-if="filtered.length === 0 && !loadError" class="empty-state">
      <Inbox :size="32" style="stroke-width:1.75; color: var(--color-text-muted)" />
      <p class="empty-title">Không có đề nghị nào</p>
      <p class="empty-sub">Tất cả đề nghị tạm ứng đã được xử lý.</p>
    </div>

    <!-- List -->
    <div v-else class="queue-list">
      <div
        v-for="item in filtered"
        :key="item.id"
        class="queue-item"
        :class="{ 'queue-item--active': selectedItem?.id === item.id }"
      >
        <!-- Item header -->
        <button class="queue-item-header" @click="selectItem(item)">
          <div class="item-left">
            <span class="topic-code mono">{{ item.deTai?.maSo ?? '—' }}</span>
            <span class="topic-title">{{ item.deTai?.tenDeTai ?? `Đề tài #${item.topicId}` }}</span>
            <span v-if="item.deTai?.chuNhiem" class="text-muted text-sm">Chủ nhiệm: {{ item.deTai.chuNhiem }}</span>
          </div>
          <div class="item-right">
            <span class="item-amount mono">{{ formatVND(item.amount) }}</span>
            <span class="dot-label">Đợt {{ item.dotThu }}</span>
            <span class="item-date">{{ formatDateTime(item.createdAt) }}</span>
          </div>
        </button>

        <!-- Inline review panel -->
        <Transition name="slide-down">
          <div v-if="selectedItem?.id === item.id" class="review-wrap">
            <dl v-if="item.hanMuc" class="han-muc">
              <div><dt>Kinh phí HĐ</dt><dd class="mono">{{ formatVND(item.hanMuc.kinhPhi) }}</dd></div>
              <div><dt>Tạm ứng tối đa</dt><dd>{{ Math.round(Number(item.hanMuc.tyLeTamUng) * 100) }}%</dd></div>
              <div><dt>Đã giải ngân</dt><dd class="mono">{{ formatVND(item.hanMuc.daGiaiNgan) }}</dd></div>
              <div><dt>Còn được tạm ứng</dt><dd class="mono">{{ formatVND(item.hanMuc.conLai) }}</dd></div>
            </dl>
            <ReviewAdvancePanel :advance="item" @done="onDone" />
          </div>
        </Transition>
      </div>
    </div>

  </div>
</template>

<style scoped>
.han-muc { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: var(--space-3); margin: 0 0 var(--space-3); }
.han-muc dt { font: var(--text-caption); color: var(--color-text-muted); }
.han-muc dd { font: var(--text-body); color: var(--color-text-primary); margin: 0; }
@media (max-width: 768px) { .han-muc { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
.page {
  max-width: var(--content-max-width);
  margin: 0 auto;
  padding: var(--sp-8) var(--sp-6);
  display: flex; flex-direction: column; gap: var(--sp-6);
}

/* Header */
.page-header {
  display: flex; justify-content: space-between; align-items: flex-start;
}
.header-left { display: flex; align-items: center; gap: var(--sp-3); }
.page-title { font: var(--text-h1); color: var(--color-text-primary); letter-spacing: var(--letter-h1); margin: 0; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }
.count-badge {
  padding: var(--sp-1) var(--sp-3);
  background: oklch(0.97 0.02 210 / 0.6);
  border: 1px solid oklch(0.85 0.06 210);
  border-radius: 99px;
  font-size: 12px; font-weight: 600;
  color: oklch(0.45 0.12 210);
  font-family: var(--font-mono);
}

/* Filter bar */
.filter-bar { display: flex; gap: var(--sp-3); }
.search-wrap {
  display: flex; align-items: center; gap: var(--sp-2);
  padding: var(--sp-2) var(--sp-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  width: 320px;
}
.search-input {
  flex: 1; border: none; outline: none;
  font: var(--text-body); color: var(--color-text-primary);
  background: transparent;
}

/* Skeleton */
.skeleton-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.skeleton-row {
  height: 72px; border-radius: var(--radius-lg);
  background: linear-gradient(90deg, var(--color-border) 25%, var(--color-surface-alt) 50%, var(--color-border) 75%);
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}
@keyframes shimmer { to { background-position: -200% 0; } }

/* Empty state */
.empty-state {
  display: flex; flex-direction: column; align-items: center; gap: var(--sp-3);
  padding: var(--sp-16) var(--sp-6);
  text-align: center;
}
.empty-title { font: var(--text-h3); color: var(--color-text-primary); margin: 0; }
.empty-sub   { font: var(--text-body); color: var(--color-text-muted); margin: 0; }

/* Queue list */
.queue-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.queue-item {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  overflow: hidden;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.queue-item:hover { border-color: oklch(0.75 0.01 250); box-shadow: var(--shadow-sm); }
.queue-item--active { border-color: oklch(0.70 0.12 210); box-shadow: 0 0 0 2px oklch(0.70 0.12 210 / 0.12); }

.queue-item-header {
  width: 100%; display: flex; justify-content: space-between; align-items: center;
  padding: var(--sp-4); gap: var(--sp-4);
  background: transparent; border: none; cursor: pointer;
  text-align: left;
}
.queue-item-header:hover { background: var(--color-surface-alt); }

.item-left { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.topic-code { font-family: var(--font-mono); font-size: 11px; color: var(--color-accent); font-weight: 600; }
.topic-title { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

.item-right { display: flex; flex-direction: column; align-items: flex-end; gap: 2px; flex-shrink: 0; }
.item-amount { font-family: var(--font-mono); font-size: 15px; font-weight: 600; color: var(--color-text-primary); }
.dot-label { font: var(--text-caption); color: var(--color-text-muted); }
.item-date  { font: var(--text-sm); font-family: var(--font-mono); color: var(--color-text-muted); }

.review-wrap { border-top: 1px solid var(--color-border); }
.mono { font-family: var(--font-mono); }

/* Slide transition */
.slide-down-enter-active, .slide-down-leave-active { transition: all 0.2s ease; }
.slide-down-enter-from, .slide-down-leave-to { opacity: 0; transform: translateY(-8px); }

@media (max-width: 768px) {
  .page { padding: var(--sp-4); }
  .queue-item-header { flex-direction: column; align-items: flex-start; }
  .item-right { align-items: flex-start; }
  .search-wrap { width: 100%; }
}
</style>
