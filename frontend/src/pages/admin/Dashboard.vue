<script setup>
import { ref, onMounted } from 'vue'
import { Plus, FileText, Calendar, Settings, FolderKanban } from 'lucide-vue-next'

const stats = ref({
  totalPrograms: 0,
  activePrograms: 0,
  totalTemplates: 0,
  activeCycles: 0
})

const recentActivity = ref([
  { action: 'Tạo chương trình NCKH', detail: 'NCKH Cấp Cơ sở 2026', time: '2 giờ trước' },
  { action: 'Upload biểu mẫu', detail: 'Mẫu thuyết minh v2.0', time: '5 giờ trước' },
  { action: 'Mở kỳ NCKH', detail: 'Kỳ 2026-2027', time: '1 ngày trước' },
])

onMounted(async () => {
  // TODO: Fetch actual stats from API
  stats.value = {
    totalPrograms: 2,
    activePrograms: 1,
    totalTemplates: 5,
    activeCycles: 1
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
        <div class="stat-icon" style="background: var(--surface-2); color: var(--color-cyan)">
          <FolderKanban :size="20" />
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ stats.totalPrograms }}</div>
          <div class="stat-label">Chương trình NCKH</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background: var(--surface-2); color: var(--color-emerald)">
          <FileText :size="20" />
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ stats.totalTemplates }}</div>
          <div class="stat-label">Biểu mẫu</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background: var(--surface-2); color: var(--color-amber)">
          <Calendar :size="20" />
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ stats.activeCycles }}</div>
          <div class="stat-label">Kỳ đang mở</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background: var(--surface-2); color: var(--color-violet)">
          <Settings :size="20" />
        </div>
        <div class="stat-content">
          <div class="stat-value">{{ stats.activePrograms }}</div>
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
      <div class="activity-list">
        <div v-for="(item, idx) in recentActivity" :key="idx" class="activity-item">
          <div class="activity-dot"></div>
          <div class="activity-content">
            <div class="activity-action">{{ item.action }}</div>
            <div class="activity-detail">{{ item.detail }}</div>
          </div>
          <div class="activity-time">{{ item.time }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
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
  font: var(--text-display-sm);
  color: var(--text-primary);
  margin: 0;
}

.page-subtitle {
  font: var(--text-body);
  color: var(--text-tertiary);
  margin-top: var(--space-2);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: var(--space-5);
  margin-bottom: var(--space-10);
}

.stat-card {
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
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
  font: var(--text-display-xs);
  color: var(--text-primary);
  font-weight: 700;
  line-height: 1;
}

.stat-label {
  font: var(--text-sm);
  color: var(--text-tertiary);
  margin-top: var(--space-1);
}

.quick-actions-section,
.recent-activity-section {
  margin-bottom: var(--space-10);
}

.section-title {
  font: var(--text-lg);
  font-weight: 600;
  color: var(--text-primary);
  margin: 0 0 var(--space-5) 0;
}

.quick-actions {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: var(--space-4);
}

.quick-action-card {
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-lg);
  padding: var(--space-6);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-3);
  text-decoration: none;
  color: var(--text-secondary);
  transition: all 0.2s ease;
}

.quick-action-card:hover {
  background: var(--surface-2);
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
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
}

.activity-item {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  padding: var(--space-4) 0;
  border-bottom: 1px solid var(--border-secondary);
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
  color: var(--text-primary);
}

.activity-detail {
  font: var(--text-sm);
  color: var(--text-tertiary);
  margin-top: 2px;
}

.activity-time {
  font: var(--text-sm);
  color: var(--text-tertiary);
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
