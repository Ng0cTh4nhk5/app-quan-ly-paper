<script setup>
import { ref, computed, onMounted } from 'vue'
import { Plus, Calendar, Eye, Lock, Unlock, Search } from '@lucide/vue'
import { useRouter } from 'vue-router'
import api from '@/api/axios'
import { formatDate, formatVND } from '@/utils/statusConfig'
import { useToast } from '@/composables/useToast'
import { apiErrorMessage } from '@/utils/apiError'
import { useConfirm } from '@/composables/useConfirm'

const toast = useToast()
const { confirm } = useConfirm()
const router = useRouter()
const cycles = ref([])
const loading = ref(false)
const showCreateModal = ref(false)
const searchQuery = ref('')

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

const formData = ref({
  tenKy: '',
  namHoc: new Date().getFullYear(),
  ngayBatDauNhanDangKy: '',
  ngayKetThucNhanDangKy: '',
  tongKinhPhiDot: 0,
  moTa: ''
})

onMounted(() => {
  fetchCycles()
})

async function fetchCycles() {
  loading.value = true
  try {
    const res = await api.get('/admin/nckh-cycles')
    cycles.value = res.data || []
  } catch (err) {
    toast.error('Không thể tải danh sách kỳ NCKH')
  } finally {
    loading.value = false
  }
}

function openCreateModal() {
  const now = new Date()
  const year = now.getFullYear()
  formData.value = {
    tenKy: `Kỳ ${year}-${year + 1}`,
    namHoc: year,
    ngayBatDauNhanDangKy: '',
    ngayKetThucNhanDangKy: '',
    tongKinhPhiDot: 0,
    moTa: ''
  }
  showCreateModal.value = true
}

async function handleCreate() {
  try {
    await api.post('/admin/nckh-cycles', formData.value)
    toast.success('Tạo kỳ NCKH thành công')
    showCreateModal.value = false
    fetchCycles()
  } catch (err) {
    toast.error(apiErrorMessage(err, 'Có lỗi xảy ra'))
  }
}

async function handleOpen(cycle) {
  if (cycle.trangThai !== 'CHUAN_BI' && cycle.trangThai !== 'DA_DONG') {
    toast.error('Chỉ có thể mở kỳ ở trạng thái Chuẩn bị hoặc Đã đóng')
    return
  }

  const ok = await confirm({
    title: 'Mở kỳ NCKH',
    message: `Mở kỳ "${cycle.tenKy}"?\n\nEmail thông báo sẽ được gửi tới tất cả giảng viên.`,
    confirmLabel: 'Mở kỳ',
  })
  if (!ok) return

  try {
    await api.patch(`/admin/nckh-cycles/${cycle.id}/open`)
    toast.success('Mở kỳ NCKH thành công. Đang gửi email...')
    fetchCycles()
  } catch (err) {
    toast.error(apiErrorMessage(err, 'Không thể mở kỳ'))
  }
}

async function handleClose(cycle) {
  if (cycle.trangThai !== 'DANG_MO') {
    toast.error('Chỉ có thể đóng kỳ đang mở')
    return
  }

  const ok = await confirm({
    title: 'Đóng kỳ NCKH',
    message: `Đóng kỳ "${cycle.tenKy}"?\n\nHệ thống sẽ ngừng nhận đề tài mới.`,
    confirmLabel: 'Đóng kỳ',
    danger: true,
  })
  if (!ok) return

  try {
    await api.patch(`/admin/nckh-cycles/${cycle.id}/close`)
    toast.success('Đóng kỳ NCKH thành công')
    fetchCycles()
  } catch (err) {
    toast.error(apiErrorMessage(err, 'Không thể đóng kỳ'))
  }
}

function viewDetail(cycle) {
  router.push(`/admin/nckh-cycles/${cycle.id}/detail`)
}

const filteredCycles = computed(() => {
  if (!searchQuery.value) return cycles.value
  const q = searchQuery.value.toLowerCase()
  return cycles.value.filter(c =>
    c.tenKy.toLowerCase().includes(q) ||
    c.namHoc.toString().includes(q)
  )
})

</script>

<template>
  <div class="cycles-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">Kỳ NCKH</h1>
        <p class="page-subtitle">Quản lý các kỳ nghiên cứu khoa học</p>
      </div>
      <button class="btn btn-primary" @click="openCreateModal">
        <Plus :size="18" /> Tạo kỳ mới
      </button>
    </div>

    <div class="search-bar">
      <Search :size="18" class="search-icon" />
      <input
        v-model="searchQuery"
        type="text"
        placeholder="Tìm kiếm kỳ NCKH..."
        class="search-input"
      />
    </div>

    <div v-if="loading" class="loading-state">
      <div class="spinner"></div>
    </div>

    <div v-else-if="filteredCycles.length === 0" class="empty-state">
      <Calendar :size="48" style="opacity: 0.3" />
      <p>Chưa có kỳ NCKH nào</p>
    </div>

    <div v-else class="cycles-grid">
      <div v-for="cycle in filteredCycles" :key="cycle.id" class="cycle-card">
        <div class="cycle-header">
          <div class="cycle-title-row">
            <h3 class="cycle-name">{{ cycle.tenKy }}</h3>
            <span
              class="status-badge"
              :style="{ background: statusColors[cycle.trangThai] + '20', color: statusColors[cycle.trangThai] }"
            >
              {{ statusLabels[cycle.trangThai] }}
            </span>
          </div>
          <div class="cycle-year">Năm học: {{ cycle.namHoc }}</div>
        </div>

        <div class="cycle-body">
          <div class="cycle-info-row">
            <span class="info-label">Bắt đầu:</span>
            <span class="info-value">{{ formatDate(cycle.ngayBatDauNhanDangKy) }}</span>
          </div>
          <div class="cycle-info-row">
            <span class="info-label">Kết thúc:</span>
            <span class="info-value">{{ formatDate(cycle.ngayKetThucNhanDangKy) }}</span>
          </div>
          <div class="cycle-info-row">
            <span class="info-label">Kinh phí:</span>
            <span class="info-value budget">{{ formatVND(cycle.tongKinhPhiDot) }}</span>
          </div>
          <div v-if="cycle.moTa" class="cycle-desc">{{ cycle.moTa }}</div>
        </div>

        <div class="cycle-actions">
          <button class="btn btn-sm btn-ghost" @click="viewDetail(cycle)">
            <Eye :size="16" /> Chi tiết
          </button>
          <button
            v-if="cycle.trangThai === 'CHUAN_BI' || cycle.trangThai === 'DA_DONG'"
            class="btn btn-sm btn-primary"
            @click="handleOpen(cycle)"
          >
            <Unlock :size="16" /> Mở kỳ
          </button>
          <button
            v-if="cycle.trangThai === 'DANG_MO'"
            class="btn btn-sm btn-warning"
            @click="handleClose(cycle)"
          >
            <Lock :size="16" /> Đóng kỳ
          </button>
        </div>
      </div>
    </div>

    <!-- Create Modal -->
    <div v-if="showCreateModal" class="modal-overlay" @click.self="showCreateModal = false">
      <div class="modal-content">
        <div class="modal-header">
          <h2>Tạo kỳ NCKH mới</h2>
          <button class="modal-close" @click="showCreateModal = false">×</button>
        </div>
        <form @submit.prevent="handleCreate" class="modal-body">
          <div class="form-group">
            <label>Tên kỳ *</label>
            <input
              v-model="formData.tenKy"
              type="text"
              required
              placeholder="VD: Kỳ 2026-2027"
            />
          </div>
          <div class="form-group">
            <label>Năm học *</label>
            <input
              v-model.number="formData.namHoc"
              type="number"
              required
              min="2020"
              max="2050"
            />
          </div>
          <div class="form-row">
            <div class="form-group">
              <label>Ngày bắt đầu *</label>
              <input
                v-model="formData.ngayBatDauNhanDangKy"
                type="date"
                required
              />
            </div>
            <div class="form-group">
              <label>Ngày kết thúc *</label>
              <input
                v-model="formData.ngayKetThucNhanDangKy"
                type="date"
                required
              />
            </div>
          </div>
          <div class="form-group">
            <label>Tổng kinh phí đợt (VNĐ)</label>
            <input
              v-model.number="formData.tongKinhPhiDot"
              type="number"
              min="0"
              step="1"
              placeholder="0"
            />
          </div>
          <div class="form-group">
            <label>Mô tả</label>
            <textarea
              v-model="formData.moTa"
              rows="3"
              placeholder="Mô tả kỳ NCKH..."
            ></textarea>
          </div>
          <div class="modal-actions">
            <button type="button" class="btn btn-ghost" @click="showCreateModal = false">
              Hủy
            </button>
            <button type="submit" class="btn btn-primary">
              Tạo kỳ
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<style scoped>
.cycles-page {
  max-width: 1400px;
}

.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: var(--space-6);
  gap: var(--space-4);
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

.search-bar {
  position: relative;
  margin-bottom: var(--space-6);
}

.search-icon {
  position: absolute;
  left: var(--space-4);
  top: 50%;
  transform: translateY(-50%);
  color: var(--color-text-muted);
}

.search-input {
  width: 100%;
  padding: var(--space-3) var(--space-4) var(--space-3) 44px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font: var(--text-body);
  color: var(--color-text-primary);
}

.search-input:focus {
  outline: none;
  border-color: var(--color-cyan);
}

.cycles-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(380px, 1fr));
  gap: var(--space-5);
}

.cycle-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
  transition: all 0.2s;
}

.cycle-card:hover {
  border-color: var(--color-cyan);
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.2);
}

.cycle-header {
  padding: var(--space-5);
  background: var(--color-surface-alt);
  border-bottom: 1px solid var(--color-border);
}

.cycle-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-2);
}

.cycle-name {
  font: var(--text-body-lg);
  font-weight: 600;
  color: var(--color-text-primary);
  margin: 0;
}

.status-badge {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 999px;
  font: var(--text-caption);
  font-weight: 600;
  flex-shrink: 0;
}

.cycle-year {
  font: var(--text-sm);
  color: var(--color-text-muted);
}

.cycle-body {
  padding: var(--space-5);
}

.cycle-info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--space-2) 0;
}

.info-label {
  font: var(--text-sm);
  color: var(--color-text-muted);
}

.info-value {
  font: var(--text-sm);
  font-weight: 500;
  color: var(--color-text-primary);
}

.info-value.budget {
  color: var(--color-success-text);
  font-weight: 600;
}

.cycle-desc {
  margin-top: var(--space-3);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border);
  font: var(--text-sm);
  color: var(--color-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.cycle-actions {
  display: flex;
  gap: var(--space-2);
  padding: var(--space-4);
  background: var(--color-surface-alt);
  border-top: 1px solid var(--color-border);
}

.btn-warning {
  background: rgba(245, 158, 11, 0.1);
  color: #f59e0b;
  border: 1px solid rgba(245, 158, 11, 0.2);
}

.btn-warning:hover {
  background: rgba(245, 158, 11, 0.2);
  border-color: #f59e0b;
}

.loading-state,
.empty-state {
  text-align: center;
  padding: var(--space-10);
  color: var(--color-text-muted);
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-3);
}

.spinner {
  width: 32px;
  height: 32px;
  border: 3px solid var(--color-border);
  border-top-color: var(--color-cyan);
  border-radius: 999px;
  animation: spin 0.8s linear infinite;
  margin: 0 auto;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

.modal-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.6);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  padding: var(--space-4);
}

.modal-content {
  background: var(--color-surface);
  border-radius: var(--radius-lg);
  max-width: 640px;
  width: 100%;
  max-height: 90vh;
  overflow-y: auto;
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--space-5);
  border-bottom: 1px solid var(--color-border);
}

.modal-header h2 {
  font: var(--text-body-lg);
  font-weight: 600;
  color: var(--color-text-primary);
  margin: 0;
}

.modal-close {
  background: none;
  border: none;
  font-size: 28px;
  color: var(--color-text-muted);
  cursor: pointer;
  line-height: 1;
  padding: 0;
  width: 32px;
  height: 32px;
}

.modal-close:hover {
  color: var(--color-text-primary);
}

.modal-body {
  padding: var(--space-5);
}

.form-group {
  margin-bottom: var(--space-5);
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-4);
}

.form-group label {
  display: block;
  font: var(--text-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  margin-bottom: var(--space-2);
}

.form-group input,
.form-group textarea {
  width: 100%;
  padding: var(--space-3);
  background: var(--color-surface-alt);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font: var(--text-body);
  color: var(--color-text-primary);
}

.form-group input:focus,
.form-group textarea:focus {
  outline: none;
  border-color: var(--color-cyan);
}

.modal-actions {
  display: flex;
  gap: var(--space-3);
  justify-content: flex-end;
  margin-top: var(--space-6);
}

@media (max-width: 768px) {
  .cycles-grid {
    grid-template-columns: 1fr;
  }

  .form-row {
    grid-template-columns: 1fr;
  }
}
</style>
