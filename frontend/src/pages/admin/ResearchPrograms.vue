<script setup>
import { ref, computed, onMounted } from 'vue'
import { Plus, Edit2, Trash2, Search } from '@lucide/vue'
import api from '@/api/axios'
import { formatDate } from '@/utils/statusConfig'
import { useToast } from '@/composables/useToast'
import { apiErrorMessage } from '@/utils/apiError'
import { useConfirm } from '@/composables/useConfirm'

const toast = useToast()
const { confirm } = useConfirm()
const programs = ref([])
const loading = ref(false)
const showCreateModal = ref(false)
const editingProgram = ref(null)
const searchQuery = ref('')

const levelLabels = {
  CO_SO: 'Cấp cơ sở',
  CAP_BO: 'Cấp bộ môn',
  QUOC_GIA: 'Quốc gia'
}

const statusLabels = {
  ACTIVE: 'Hoạt động',
  INACTIVE: 'Không hoạt động'
}

const formData = ref({
  maChuongTrinh: '',
  tenChuongTrinh: '',
  capQuanLy: 'CO_SO',
  moTa: ''
})

onMounted(() => {
  fetchPrograms()
})

async function fetchPrograms() {
  loading.value = true
  try {
    const res = await api.get('/admin/research-programs')
    programs.value = res.data || []
  } catch (err) {
    toast.error('Không thể tải danh sách chương trình')
  } finally {
    loading.value = false
  }
}

function openCreateModal() {
  formData.value = {
    maChuongTrinh: '',
    tenChuongTrinh: '',
    capQuanLy: 'CO_SO',
    moTa: ''
  }
  editingProgram.value = null
  showCreateModal.value = true
}

function openEditModal(program) {
  formData.value = {
    maChuongTrinh: program.maChuongTrinh,
    tenChuongTrinh: program.tenChuongTrinh,
    capQuanLy: program.capQuanLy,
    moTa: program.moTa || ''
  }
  editingProgram.value = program
  showCreateModal.value = true
}

async function handleSubmit() {
  try {
    if (editingProgram.value) {
      await api.put(`/admin/research-programs/${editingProgram.value.id}`, formData.value)
      toast.success('Cập nhật chương trình thành công')
    } else {
      await api.post('/admin/research-programs', formData.value)
      toast.success('Tạo chương trình thành công')
    }
    showCreateModal.value = false
    fetchPrograms()
  } catch (err) {
    toast.error(apiErrorMessage(err, 'Có lỗi xảy ra'))
  }
}

async function handleDelete(program) {
  if (!(await confirm({ title: 'Xoá chương trình', message: `Xoá chương trình "${program.tenChuongTrinh}"?`, confirmLabel: 'Xoá', danger: true }))) return

  try {
    await api.delete(`/admin/research-programs/${program.id}`)
    toast.success('Xóa chương trình thành công')
    fetchPrograms()
  } catch (err) {
    toast.error(apiErrorMessage(err, 'Không thể xóa chương trình'))
  }
}

const filteredPrograms = computed(() => {
  if (!searchQuery.value) return programs.value
  const q = searchQuery.value.toLowerCase()
  return programs.value.filter(p =>
    p.tenChuongTrinh.toLowerCase().includes(q) ||
    p.maChuongTrinh.toLowerCase().includes(q)
  )
})
</script>

<template>
  <div class="research-programs-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">Chương trình NCKH</h1>
        <p class="page-subtitle">Quản lý các chương trình nghiên cứu khoa học</p>
      </div>
      <button class="btn btn-primary" @click="openCreateModal">
        <Plus :size="18" /> Tạo chương trình mới
      </button>
    </div>

    <div class="search-bar">
      <Search :size="18" class="search-icon" />
      <input
        v-model="searchQuery"
        type="text"
        placeholder="Tìm kiếm chương trình..."
        class="search-input"
      />
    </div>

    <div v-if="loading" class="loading-state">
      <div class="spinner"></div>
    </div>

    <div v-else-if="filteredPrograms.length === 0" class="empty-state">
      <p>Chưa có chương trình nào</p>
    </div>

    <div v-else class="programs-table">
      <table>
        <thead>
          <tr>
            <th>Mã</th>
            <th>Tên chương trình</th>
            <th>Cấp quản lý</th>
            <th>Trạng thái</th>
            <th>Ngày tạo</th>
            <th class="actions-col">Thao tác</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="program in filteredPrograms" :key="program.id">
            <td><code>{{ program.maChuongTrinh }}</code></td>
            <td class="program-name">{{ program.tenChuongTrinh }}</td>
            <td>{{ levelLabels[program.capQuanLy] }}</td>
            <td>
              <span
                class="status-badge"
                :class="program.status === 'ACTIVE' ? 'status-active' : 'status-inactive'"
              >
                {{ statusLabels[program.status] }}
              </span>
            </td>
            <td>{{ formatDate(program.createdAt) }}</td>
            <td class="actions-col">
              <button class="btn-icon" @click="openEditModal(program)" title="Sửa">
                <Edit2 :size="16" />
              </button>
              <button class="btn-icon btn-danger" @click="handleDelete(program)" title="Xóa">
                <Trash2 :size="16" />
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- Create/Edit Modal -->
    <div v-if="showCreateModal" class="modal-overlay" @click.self="showCreateModal = false">
      <div class="modal-content" role="dialog" aria-modal="true" aria-labelledby="program-modal-title">
        <div class="modal-header">
          <h2 id="program-modal-title">{{ editingProgram ? 'Sửa chương trình' : 'Tạo chương trình mới' }}</h2>
          <button class="modal-close" @click="showCreateModal = false">×</button>
        </div>
        <form @submit.prevent="handleSubmit" class="modal-body">
          <div class="form-group">
            <label>Mã chương trình *</label>
            <input
              v-model="formData.maChuongTrinh"
              type="text"
              required
              placeholder="VD: NCKH_CS_2026"
              :disabled="!!editingProgram"
            />
          </div>
          <div class="form-group">
            <label>Tên chương trình *</label>
            <input
              v-model="formData.tenChuongTrinh"
              type="text"
              required
              placeholder="VD: NCKH Cấp cơ sở 2026"
            />
          </div>
          <div class="form-group">
            <label>Cấp quản lý *</label>
            <select v-model="formData.capQuanLy" required>
              <option value="CO_SO">Cấp cơ sở</option>
              <option value="CAP_BO">Cấp bộ môn</option>
              <option value="QUOC_GIA">Quốc gia</option>
            </select>
          </div>
          <div class="form-group">
            <label>Mô tả</label>
            <textarea
              v-model="formData.moTa"
              rows="3"
              placeholder="Mô tả chương trình..."
            ></textarea>
          </div>
          <div class="modal-actions">
            <button type="button" class="btn btn-ghost" @click="showCreateModal = false">
              Hủy
            </button>
            <button type="submit" class="btn btn-primary">
              {{ editingProgram ? 'Cập nhật' : 'Tạo mới' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<style scoped>
.research-programs-page {
  max-width: 1200px;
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

.programs-table {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

table {
  width: 100%;
  border-collapse: collapse;
}

thead {
  background: var(--color-surface-alt);
  border-bottom: 1px solid var(--color-border);
}

th {
  text-align: left;
  padding: var(--space-4);
  font: var(--text-sm);
  font-weight: 600;
  color: var(--color-text-secondary);
  text-transform: uppercase;
  letter-spacing: 0.05em;
}

td {
  padding: var(--space-4);
  border-bottom: 1px solid var(--color-border);
  font: var(--text-sm);
  color: var(--color-text-primary);
}

tbody tr:last-child td {
  border-bottom: none;
}

tbody tr:hover {
  background: var(--color-surface-alt);
}

.program-name {
  font-weight: 500;
}

code {
  background: var(--color-border);
  padding: 2px 6px;
  border-radius: var(--radius-sm);
  font-size: 13px;
  color: var(--color-cyan);
}

.status-badge {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 999px;
  font: var(--text-caption);
  font-weight: 600;
}

.status-active {
  background: rgba(52, 211, 153, 0.1);
  color: var(--color-success-text);
}

.status-inactive {
  background: rgba(148, 163, 184, 0.1);
  color: var(--color-text-muted);
}

.actions-col {
  width: 120px;
  text-align: right;
}

.btn-icon {
  background: none;
  border: none;
  padding: var(--space-2);
  cursor: pointer;
  color: var(--color-text-muted);
  border-radius: var(--radius-sm);
  transition: all 0.2s;
}

.btn-icon:hover {
  background: var(--color-border);
  color: var(--color-text-primary);
}

.btn-icon.btn-danger:hover {
  background: rgba(239, 68, 68, 0.1);
  color: var(--color-danger);
}

.loading-state,
.empty-state {
  text-align: center;
  padding: var(--space-10);
  color: var(--color-text-muted);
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
  max-width: 560px;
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

.form-group label {
  display: block;
  font: var(--text-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  margin-bottom: var(--space-2);
}

.form-group input,
.form-group select,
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
.form-group select:focus,
.form-group textarea:focus {
  outline: none;
  border-color: var(--color-cyan);
}

.form-group input:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.modal-actions {
  display: flex;
  gap: var(--space-3);
  justify-content: flex-end;
  margin-top: var(--space-6);
}
</style>
