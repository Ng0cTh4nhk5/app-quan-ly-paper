<script setup>
import { ref, onMounted } from 'vue'
import { dashboardApi } from '@/api/admin'
import { useToast } from '@/composables/useToast'
import { Plus, FileText, Calendar, Settings, FolderKanban } from '@lucide/vue'

const stats = ref({
  totalPrograms: 0,
  activePrograms: 0,
  totalTemplates: 0,
  activeCycles: 0
})

const toast = useToast()
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    const res = await dashboardApi.stats()
    stats.value = { ...stats.value, ...res.data }
  } catch (err) {
    toast.error('Không thể tải số liệu tổng quan')
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="admin-dashboard">
    <div class="dashboard-header">
      <div>
        <h1 class="page-title">Tổng quan Quản trị</h1>
        <p class="page-subtitle">Cấu hình và vận hành hệ thống NCKH</p>
      </div>
    </div>

    <div class="stats-grid">
      <div class="stat-card">
        <div class="stat-icon" style="background: var(--color-surface-alt); color: var(--color-cyan)">
          <FolderKanban :size="20" />
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ loading ? '…' : stats.totalPrograms }}</div>
          <div class="stat-label">Chương trình NCKH</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background: var(--color-surface-alt); color: var(--color-success-text)">
          <FileText :size="20" />
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ loading ? '…' : stats.totalTemplates }}</div>
          <div class="stat-label">Biểu mẫu</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background: var(--color-surface-alt); color: var(--color-amber)">
          <Calendar :size="20" />
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ loading ? '…' : stats.activeCycles }}</div>
          <div class="stat-label">Kỳ đang mở</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background: var(--color-surface-alt); color: var(--color-info-text)">
          <Settings :size="20" />
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ loading ? '…' : stats.activePrograms }}</div>
          <div class="stat-label">Chương trình Active</div>
        </div>
      </div>
    </div>

    <div class="quick-actions-section">
      <h2 class="section-title">Thao tác nhanh</h2>
      <div class="quick-actions">
        <router-link to="/admin/research-programs" class="quick-action-card">
          <FolderKanban :size="24" />
          <div class="action-label">Quản lý Chương trình</div>
        </router-link>
        <router-link to="/admin/templates" class="quick-action-card">
          <FileText :size="24" />
          <div class="action-label">Quản lý Biểu mẫu</div>
        </router-link>
        <router-link to="/admin/nckh-cycles" class="quick-action-card">
          <Calendar :size="24" />
          <div class="action-label">Quản lý Kỳ NCKH</div>
        </router-link>
        <router-link to="/admin/system-config" class="quick-action-card">
          <Settings :size="24" />
          <div class="action-label">Cấu hình Hệ thống</div>
        </router-link>
      </div>
    </div>

    <div class="recent-activity-section">
      <h2 class="section-title">Hoạt động gần đây</h2>
      <!-- Chưa có API audit log cho admin — không hiển thị dữ liệu giả -->
      <div class="activity-list">
        <p class="activity-empty">Chưa có hoạt động gần đây.</p>
      </div>
    </div>
  </div>
</template>

<style scoped>
.activity-empty {
  font: var(--text-body);
  color: var(--color-text-muted);
  margin: 0;
  padding: var(--space-4);
}

.admin-dashboard {
  max-width: 1400px;
}

.dashboard-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--space-8);
}

.page-title {
  font: var(--text-h1);
  color: var(--color-text-primary);
  margin: 0;
}

.page-subtitle {
  font: var(--text-body);
  color: var(--color-text-muted);
  margin-top: var(--space-2);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: var(--space-5);
  margin-bottom: var(--space-10);
}

.stat-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
  display: flex;
  align-items: center;
  gap: var(--space-4);
}

.stat-icon {
  width: 48px;
  height: 48px;
  border-radius: var(--radius-md);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-content {
  flex: 1;
}

.stat-value {
  font: var(--text-h2);
  color: var(--color-text-primary);
  font-weight: 700;
  line-height: 1;
}

.stat-label {
  font: var(--text-sm);
  color: var(--color-text-muted);
  margin-top: var(--space-1);
}

.quick-actions-section,
.recent-activity-section {
  margin-bottom: var(--space-10);
}

.section-title {
  font: var(--text-body-lg);
  font-weight: 600;
  color: var(--color-text-primary);
  margin: 0 0 var(--space-5) 0;
}

.quick-actions {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: var(--space-4);
}

.quick-action-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-6);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-3);
  text-decoration: none;
  color: var(--color-text-secondary);
  transition: all 0.2s ease;
}

.quick-action-card:hover {
  background: var(--color-surface-alt);
  border-color: var(--color-cyan);
  transform: translateY(-2px);
  color: var(--color-cyan);
}

.action-label {
  font: var(--text-sm);
  font-weight: 500;
  text-align: center;
}

.activity-list {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
}

.activity-item {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  padding: var(--space-4) 0;
  border-bottom: 1px solid var(--color-border);
}

.activity-item:last-child {
  border-bottom: none;
}

.activity-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--color-cyan);
  flex-shrink: 0;
}

.activity-content {
  flex: 1;
}

.activity-action {
  font: var(--text-sm);
  font-weight: 500;
  color: var(--color-text-primary);
}

.activity-detail {
  font: var(--text-sm);
  color: var(--color-text-muted);
  margin-top: 2px;
}

.activity-time {
  font: var(--text-sm);
  color: var(--color-text-muted);
  flex-shrink: 0;
}

@media (max-width: 768px) {
  .stats-grid {
    grid-template-columns: 1fr 1fr;
  }

  .quick-actions {
    grid-template-columns: 1fr 1fr;
  }
}
</style>
