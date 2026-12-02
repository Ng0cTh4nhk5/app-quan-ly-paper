<script setup>
import { ref, computed, onMounted } from 'vue'
import { Plus, Trash2, Search } from '@lucide/vue'
import api from '@/api/axios'
import { documentRequirementsApi } from '@/api/admin'
import { useToast } from '@/composables/useToast'

const toast = useToast()
const programs = ref([])
const templates = ref([])
const requirements = ref([])
const selectedProgramId = ref(null)
const loading = ref(false)
const showAddModal = ref(false)

const stageLabels = {
  DANG_KY: 'Đăng ký',
  NGHIEM_THU: 'Nghiệm thu',
  QUYET_TOAN: 'Quyết toán'
}

const formData = ref({
  bieuMauId: null,
  giaiDoan: 'DANG_KY',
  isBatBuoc: true,
  isChoPhepNhieuFile: false,
  thuTuHienThi: 1
})

onMounted(async () => {
  await Promise.all([fetchPrograms(), fetchTemplates()])
})

async function fetchPrograms() {
  try {
    const res = await api.get('/admin/research-programs')
    programs.value = res.data || []
    if (programs.value.length > 0) {
      selectedProgramId.value = programs.value[0].id
      fetchRequirements()
    }
  } catch (err) {
    toast.error('Không thể tải danh sách chương trình')
  }
}

async function fetchTemplates() {
  try {
    const res = await api.get('/admin/templates')
    templates.value = res.data || []
  } catch (err) {
    toast.error('Không thể tải danh sách biểu mẫu')
  }
}

async function fetchRequirements() {
  if (!selectedProgramId.value) return
  loading.value = true
  try {
    const res = await api.get(`/admin/research-programs/${selectedProgramId.value}/document-requirements`)
    requirements.value = res.data || []
  } catch (err) {
    toast.error('Không thể tải quy định hồ sơ')
  } finally {
    loading.value = false
  }
}

function openAddModal() {
  formData.value = {
    bieuMauId: templates.value[0]?.id || null,
    giaiDoan: 'DANG_KY',
    isBatBuoc: true,
    isChoPhepNhieuFile: false,
    thuTuHienThi: requirements.value.length + 1
  }
  showAddModal.value = true
}

async function handleAdd() {
  if (!selectedProgramId.value || !formData.value.bieuMauId) {
    toast.error('Vui lòng chọn biểu mẫu')
    return
  }

  try {
    await api.post(`/admin/research-programs/${selectedProgramId.value}/document-requirements`, formData.value)
    toast.success('Thêm quy định thành công')
    showAddModal.value = false
    fetchRequirements()
  } catch (err) {
    toast.error(err.response?.data?.message || 'Có lỗi xảy ra')
  }
}

async function handleDelete(req) {
  if (!confirm(`Xóa quy định "${req.tenBieuMau}"?`)) return

  try {
    await documentRequirementsApi.delete(selectedProgramId.value, req.id)
    toast.success('Xóa quy định thành công')
    fetchRequirements()
  } catch (err) {
    toast.error(err.response?.data?.message || 'Không thể xóa quy định')
  }
}

const requirementsByStage = computed(() => {
  const grouped = {
    DANG_KY: [],
    NGHIEM_THU: [],
    QUYET_TOAN: []
  }
  requirements.value.forEach(r => {
    if (grouped[r.giaiDoan]) {
      grouped[r.giaiDoan].push(r)
    }
  })
  return grouped
})

const selectedProgram = computed(() =>
  programs.value.find(p => p.id === selectedProgramId.value)
)
</script>

<template>
  <div class="doc-requirements-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">Quy định Hồ sơ</h1>
        <p class="page-subtitle">Cấu hình hồ sơ yêu cầu cho từng chương trình</p>
      </div>
      <button class="btn btn-primary" @click="openAddModal" :disabled="!selectedProgramId">
        <Plus :size="18" /> Thêm quy định
      </button>
    </div>

    <div class="program-selector">
      <label>Chọn chương trình:</label>
      <select v-model="selectedProgramId" @change="fetchRequirements">
        <option v-for="program in programs" :key="program.id" :value="program.id">
          {{ program.tenChuongTrinh }}
        </option>
      </select>
    </div>

    <div v-if="loading" class="loading-state">
      <div class="spinner"></div>
    </div>

    <div v-else class="stages-container">
      <div v-for="stage in ['DANG_KY', 'NGHIEM_THU', 'QUYET_TOAN']" :key="stage" class="stage-section">
        <div class="stage-header">
          <h3>{{ stageLabels[stage] }}</h3>
          <span class="count-badge">{{ requirementsByStage[stage].length }} biểu mẫu</span>
        </div>

        <div v-if="requirementsByStage[stage].length === 0" class="empty-stage">
          Chưa có biểu mẫu nào
        </div>

        <div v-else class="requirements-list">
          <div v-for="req in requirementsByStage[stage]" :key="req.id" class="requirement-item">
            <div class="req-icon">📄</div>
            <div class="req-content">
              <div class="req-name">{{ req.tenBieuMau }}</div>
              <div class="req-badges">
                <span v-if="req.isBatBuoc" class="badge badge-required">Bắt buộc</span>
                <span v-else class="badge badge-optional">Không bắt buộc</span>
                <span v-if="req.isChoPhepNhieuFile" class="badge badge-multi">Nhiều file</span>
                <span class="badge badge-order">Thứ tự: {{ req.thuTuHienThi }}</span>
              </div>
            </div>
            <button class="btn-icon btn-danger" @click="handleDelete(req)" title="Xóa">
              <Trash2 :size="16" />
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Add Modal -->
    <div v-if="showAddModal" class="modal-overlay" @click.self="showAddModal = false">
      <div class="modal-content">
        <div class="modal-header">
          <h2>Thêm quy định hồ sơ</h2>
          <button class="modal-close" @click="showAddModal = false">×</button>
        </div>
        <form @submit.prevent="handleAdd" class="modal-body">
          <div class="form-group">
            <label>Biểu mẫu *</label>
            <select v-model="formData.bieuMauId" required>
              <option v-for="template in templates" :key="template.id" :value="template.id">
                {{ template.tenBieuMau }} ({{ template.maBieuMau }})
              </option>
            </select>
          </div>

          <div class="form-group">
            <label>Giai đoạn *</label>
            <select v-model="formData.giaiDoan" required>
              <option value="DANG_KY">Đăng ký</option>
              <option value="NGHIEM_THU">Nghiệm thu</option>
              <option value="QUYET_TOAN">Quyết toán</option>
            </select>
          </div>

          <div class="form-group">
            <label>Thứ tự hiển thị *</label>
            <input v-model.number="formData.thuTuHienThi" type="number" min="1" required />
          </div>

          <div class="form-group checkbox-group">
            <label>
              <input v-model="formData.isBatBuoc" type="checkbox" />
              <span>Bắt buộc</span>
            </label>
          </div>

          <div class="form-group checkbox-group">
            <label>
              <input v-model="formData.isChoPhepNhieuFile" type="checkbox" />
              <span>Cho phép nhiều file</span>
            </label>
          </div>

          <div class="modal-actions">
            <button type="button" class="btn btn-ghost" @click="showAddModal = false">
              Hủy
            </button>
            <button type="submit" class="btn btn-primary">
              Thêm
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<style scoped>
.doc-requirements-page {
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
  font: var(--text-display-sm);
  color: var(--text-primary);
  margin: 0;
}

.page-subtitle {
  font: var(--text-body);
  color: var(--text-tertiary);
  margin-top: var(--space-2);
}

.program-selector {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  margin-bottom: var(--space-8);
}

.program-selector label {
  font: var(--text-sm);
  font-weight: 500;
  color: var(--text-secondary);
}

.program-selector select {
  flex: 1;
  max-width: 400px;
  padding: var(--space-3);
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-md);
  font: var(--text-body);
  color: var(--text-primary);
}

.stages-container {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(360px, 1fr));
  gap: var(--space-6);
}

.stage-section {
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.stage-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--space-4);
  background: var(--surface-2);
  border-bottom: 1px solid var(--border-primary);
}

.stage-header h3 {
  font: var(--text-md);
  font-weight: 600;
  color: var(--text-primary);
  margin: 0;
}

.count-badge {
  font: var(--text-xs);
  font-weight: 600;
  color: var(--text-tertiary);
  background: var(--surface-3);
  padding: 4px 10px;
  border-radius: 999px;
}

.empty-stage {
  padding: var(--space-8);
  text-align: center;
  color: var(--text-tertiary);
  font: var(--text-sm);
}

.requirements-list {
  padding: var(--space-4);
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.requirement-item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-4);
  background: var(--surface-2);
  border: 1px solid var(--border-secondary);
  border-radius: var(--radius-md);
  transition: all 0.2s;
}

.requirement-item:hover {
  background: var(--surface-3);
  border-color: var(--color-cyan);
}

.req-icon {
  font-size: 24px;
  flex-shrink: 0;
}

.req-content {
  flex: 1;
  min-width: 0;
}

.req-name {
  font: var(--text-sm);
  font-weight: 500;
  color: var(--text-primary);
  margin-bottom: var(--space-2);
}

.req-badges {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.badge {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 999px;
  font: var(--text-xs);
  font-weight: 600;
}

.badge-required {
  background: rgba(239, 68, 68, 0.1);
  color: #ef4444;
}

.badge-optional {
  background: rgba(148, 163, 184, 0.1);
  color: var(--text-tertiary);
}

.badge-multi {
  background: rgba(59, 130, 246, 0.1);
  color: #3b82f6;
}

.badge-order {
  background: var(--surface-3);
  color: var(--text-tertiary);
}

.btn-icon {
  background: none;
  border: none;
  padding: var(--space-2);
  cursor: pointer;
  color: var(--text-tertiary);
  border-radius: var(--radius-sm);
  transition: all 0.2s;
  flex-shrink: 0;
}

.btn-icon.btn-danger:hover {
  background: rgba(239, 68, 68, 0.1);
  color: #ef4444;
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
  background: var(--surface-1);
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
  border-bottom: 1px solid var(--border-primary);
}

.modal-header h2 {
  font: var(--text-lg);
  font-weight: 600;
  color: var(--text-primary);
  margin: 0;
}

.modal-close {
  background: none;
  border: none;
  font-size: 28px;
  color: var(--text-tertiary);
  cursor: pointer;
  line-height: 1;
  padding: 0;
  width: 32px;
  height: 32px;
}

.modal-close:hover {
  color: var(--text-primary);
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
  color: var(--text-secondary);
  margin-bottom: var(--space-2);
}

.form-group input,
.form-group select {
  width: 100%;
  padding: var(--space-3);
  background: var(--surface-2);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-md);
  font: var(--text-body);
  color: var(--text-primary);
}

.form-group input:focus,
.form-group select:focus {
  outline: none;
  border-color: var(--color-cyan);
}

.checkbox-group label {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  cursor: pointer;
}

.checkbox-group input[type="checkbox"] {
  width: auto;
  cursor: pointer;
}

.modal-actions {
  display: flex;
  gap: var(--space-3);
  justify-content: flex-end;
  margin-top: var(--space-6);
}

@media (max-width: 1024px) {
  .stages-container {
    grid-template-columns: 1fr;
  }
}
</style>
