<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Download, Calendar } from 'lucide-vue-next'
import api from '@/api/axios'
import { useToast } from '@/stores/toast.store'

const route = useRoute()
const router = useRouter()
const toast = useToast()

const cycle = ref(null)
const loading = ref(false)

const cycleId = computed(() => route.params.id)

onMounted(() => {
  fetchCycleDetail()
})

async function fetchCycleDetail() {
  loading.value = true
  try {
    const res = await api.get(`/admin/nckh-cycles/${cycleId.value}`)
    cycle.value = res.data.data
  } catch (err) {
    toast.error('Không thể tải chi tiết kỳ NCKH')
    router.push('/admin/nckh-cycles')
  } finally {
    loading.value = false
  }
}

function formatCurrency(amount) {
  if (!amount) return '0 đ'
  return new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND'
  }).format(amount)
}

const statusLabels = {
  CHUAN_BI: 'Chuẩn bị',
  DANG_MO: 'Đang mở',
  DA_DONG: 'Đã đóng',
  DA_KET_THUC: 'Đã kết thúc'
}

const statusColors = {
  CHUAN_BI: '#94a3b8',
  DANG_MO: '#10b981',
  DA_DONG: '#f59e0b',
  DA_KET_THUC: '#64748b'
}
</script>

<template>
  <div class="cycle-detail-page">
    <div class="page-header">
      <button class="btn btn-ghost" @click="router.back()">
        <ArrowLeft :size="18" /> Quay lại
      </button>
    </div>

    <div v-if="loading" class="loading-state">
      <div class="spinner"></div>
    </div>

    <div v-else-if="cycle" class="detail-container">
      <div class="detail-header">
        <div>
          <h1 class="cycle-title">{{ cycle.tenKy }}</h1>
          <div class="cycle-meta">
            <span class="meta-item">
              <Calendar :size="16" /> Năm học {{ cycle.namHoc }}
            </span>
            <span
              class="status-badge"
              :style="{ background: statusColors[cycle.trangThai] + '20', color: statusColors[cycle.trangThai] }"
            >
              {{ statusLabels[cycle.trangThai] }}
            </span>
          </div>
        </div>
        <button class="btn btn-primary" disabled>
          <Download :size="18" /> Xuất Excel
        </button>
      </div>

      <div class="stats-grid">
        <div class="stat-card">
          <div class="stat-value">{{ cycle.tongDeTai || 0 }}</div>
          <div class="stat-label">Tổng đề tài</div>
        </div>
        <div class="stat-card stat-processing">
          <div class="stat-value">{{ cycle.dangXuLy || 0 }}</div>
          <div class="stat-label">Đang xử lý</div>
        </div>
        <div class="stat-card stat-completed">
          <div class="stat-value">{{ cycle.hoanTat || 0 }}</div>
          <div class="stat-label">Hoàn tất</div>
        </div>
        <div class="stat-card stat-cancelled">
          <div class="stat-value">{{ cycle.biHuy || 0 }}</div>
          <div class="stat-label">Bị hủy</div>
        </div>
      </div>

      <div class="info-section">
        <h2 class="section-title">Thông tin chi tiết</h2>
        <div class="info-grid">
          <div class="info-item">
            <div class="info-label">Ngày bắt đầu nhận đăng ký</div>
            <div class="info-value">
              {{ new Date(cycle.ngayBatDauNhanDangKy).toLocaleDateString('vi-VN', {
                weekday: 'long', year: 'numeric', month: 'long', day: 'numeric'
              }) }}
            </div>
          </div>
          <div class="info-item">
            <div class="info-label">Ngày kết thúc nhận đăng ký</div>
            <div class="info-value">
              {{ new Date(cycle.ngayKetThucNhanDangKy).toLocaleDateString('vi-VN', {
                weekday: 'long', year: 'numeric', month: 'long', day: 'numeric'
              }) }}
            </div>
          </div>
          <div class="info-item">
            <div class="info-label">Tổng kinh phí đợt</div>
            <div class="info-value budget">{{ formatCurrency(cycle.tongKinhPhiDot) }}</div>
          </div>
          <div class="info-item">
            <div class="info-label">Ngày tạo</div>
            <div class="info-value">
              {{ new Date(cycle.createdAt).toLocaleDateString('vi-VN') }}
            </div>
          </div>
        </div>

        <div v-if="cycle.moTa" class="description-section">
          <div class="info-label">Mô tả</div>
          <p class="description-text">{{ cycle.moTa }}</p>
        </div>
      </div>

      <div class="topics-section">
        <h2 class="section-title">Danh sách đề tài</h2>
        <div class="empty-state">
          <p>Chức năng hiển thị danh sách đề tài sẽ được bổ sung sau khi đề tài được liên kết với kỳ NCKH</p>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.cycle-detail-page {
  max-width: 1200px;
}

.page-header {
  margin-bottom: var(--space-6);
}

.detail-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: var(--space-8);
  gap: var(--space-4);
}

.cycle-title {
  font: var(--text-display-sm);
  color: var(--text-primary);
  margin: 0 0 var(--space-3) 0;
}

.cycle-meta {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.meta-item {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font: var(--text-sm);
  color: var(--text-tertiary);
}

.status-badge {
  display: inline-block;
  padding: 6px 14px;
  border-radius: 999px;
  font: var(--text-sm);
  font-weight: 600;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: var(--space-5);
  margin-bottom: var(--space-8);
}

.stat-card {
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-lg);
  padding: var(--space-6);
  text-align: center;
}

.stat-value {
  font: var(--text-display-sm);
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: var(--space-2);
}

.stat-label {
  font: var(--text-sm);
  color: var(--text-tertiary);
}

.stat-processing .stat-value {
  color: #3b82f6;
}

.stat-completed .stat-value {
  color: var(--color-emerald);
}

.stat-cancelled .stat-value {
  color: #ef4444;
}

.info-section,
.topics-section {
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-lg);
  padding: var(--space-6);
  margin-bottom: var(--space-6);
}

.section-title {
  font: var(--text-lg);
  font-weight: 600;
  color: var(--text-primary);
  margin: 0 0 var(--space-5) 0;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: var(--space-5);
}

.info-item {
  padding: var(--space-4);
  background: var(--surface-2);
  border-radius: var(--radius-md);
}

.info-label {
  font: var(--text-sm);
  color: var(--text-tertiary);
  margin-bottom: var(--space-2);
}

.info-value {
  font: var(--text-md);
  font-weight: 500;
  color: var(--text-primary);
}

.info-value.budget {
  color: var(--color-emerald);
  font-weight: 600;
  font-size: 20px;
}

.description-section {
  margin-top: var(--space-6);
  padding-top: var(--space-6);
  border-top: 1px solid var(--border-secondary);
}

.description-text {
  font: var(--text-body);
  color: var(--text-secondary);
  line-height: 1.6;
  margin: 0;
}

.empty-state {
  text-align: center;
  padding: var(--space-8);
  color: var(--text-tertiary);
}

.loading-state {
  text-align: center;
  padding: var(--space-10);
}

.spinner {
  width: 32px;
  height: 32px;
  border: 3px solid var(--surface-3);
  border-top-color: var(--color-cyan);
  border-radius: 999px;
  animation: spin 0.8s linear infinite;
  margin: 0 auto;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

@media (max-width: 768px) {
  .detail-header {
    flex-direction: column;
  }

  .stats-grid {
    grid-template-columns: 1fr 1fr;
  }

  .info-grid {
    grid-template-columns: 1fr;
  }
}
</style>
