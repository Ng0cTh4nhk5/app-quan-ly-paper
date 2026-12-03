<script setup>
/** F-PB-01 — Đề tài đang phản biện được phân công cho tôi (server lọc theo tổ phản biện), phân trang phía server. */
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { usePBStore } from '@/stores/pb.store'
import StatusBadge from '@/components/StatusBadge.vue'
import EmptyState from '@/components/EmptyState.vue'
import PageNav from '@/components/PageNav.vue'
import { formatDate } from '@/utils/statusConfig'
import { Search } from '@lucide/vue'

const store = usePBStore()
const router = useRouter()
const { danhSachAssigned, trang, loading, error } = storeToRefs(store)

onMounted(() => store.layDanhSachAssigned({ page: 0 }))

function navigate(id) {
  router.push(`/pb/de-tai/${id}`)
}
</script>

<template>
  <div class="page-container">
    <div class="page-header">
      <div class="page-header-left">
        <h1 class="page-title">Đề tài được phân công</h1>
        <p class="page-subtitle">Đề tài đang ở vòng phản biện mà bạn là thành viên tổ phản biện</p>
      </div>
    </div>

    <div v-if="loading && !danhSachAssigned.length" class="skeleton-list">
      <div v-for="i in 3" :key="i" class="skeleton" style="height:84px;border-radius:8px"></div>
    </div>

    <div v-else-if="error" class="alert alert-danger">
      {{ error }}
    </div>

    <div v-else-if="!danhSachAssigned.length">
      <EmptyState :icon="Search" title="Chưa có đề tài nào" message="Bạn không có đề tài nào đang phản biện." />
    </div>

    <div v-else class="assigned-list">
      <div
        v-for="dt in danhSachAssigned"
        :key="dt.id"
        class="assigned-card"
        @click="navigate(dt.id)"
      >
        <div class="assigned-card-body">
          <div class="assigned-name">{{ dt.tenDeTai }}</div>
          <div class="assigned-meta">
            <span class="mono text-sm">{{ dt.maSo }}</span>
            <span>·</span>
            <span>{{ dt.chuNhiem || '—' }}</span>
            <span>·</span>
            <span>{{ dt.kyNckh }}</span>
          </div>
        </div>
        <div class="assigned-right">
          <StatusBadge :status="dt.trangThai" />
          <span class="text-muted text-sm">{{ formatDate(dt.updatedAt) }}</span>
          <button type="button" class="btn btn-primary btn-sm" @click.stop="navigate(dt.id)">Mở</button>
        </div>
      </div>
      <PageNav :page="trang.page" :total-pages="trang.totalPages" :disabled="loading" @change="(p) => store.layDanhSachAssigned({ page: p })" />
    </div>
  </div>
</template>

<style scoped>
.skeleton-list,
.assigned-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.assigned-card {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-4) var(--space-5);
  cursor: pointer;
  transition: box-shadow var(--transition-fast), border-color var(--transition-fast);
}

.assigned-card:hover {
  border-color: var(--color-accent);
  box-shadow: var(--shadow-sm);
}

.assigned-card-body {
  flex: 1;
  min-width: 0;
}

.assigned-name {
  font: var(--text-h4);
  color: var(--color-text-primary);
  overflow-wrap: anywhere;
}

.assigned-meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  font: var(--text-sm);
  color: var(--color-text-muted);
  margin-top: 4px;
}

.assigned-right {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  flex-shrink: 0;
}

@media (max-width: 700px) {
  .assigned-card {
    align-items: flex-start;
    flex-direction: column;
  }

  .assigned-right {
    width: 100%;
    justify-content: space-between;
    flex-wrap: wrap;
  }
}
</style>
