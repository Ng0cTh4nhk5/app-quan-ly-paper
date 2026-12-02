<script setup>
import { ref, computed, onMounted } from 'vue'
import { Upload, FileText, Search, Download, Eye } from '@lucide/vue'
import api from '@/api/axios'
import { useToast } from '@/composables/useToast'
import { useAuthStore } from '@/stores/auth.store'
import { hasRequiredRole, CONFIG_WRITE_ROLES } from '@/utils/roleGuard'

const auth = useAuthStore()
// Upload biểu mẫu chỉ ADMIN (TemplateController POST hasRole('ADMIN'))
const canEdit = computed(() => hasRequiredRole(CONFIG_WRITE_ROLES, auth.role))

const toast = useToast()
const templates = ref([])
const loading = ref(false)
const showUploadModal = ref(false)
const searchQuery = ref('')

const formData = ref({
  maBieuMau: '',
  tenBieuMau: '',
  moTa: '',
  file: null
})

const fileInput = ref(null)
const uploadProgress = ref(0)

onMounted(() => {
  fetchTemplates()
})

async function fetchTemplates() {
  loading.value = true
  try {
    const res = await api.get('/admin/templates')
    templates.value = res.data || []
  } catch (err) {
    toast.error('Không thể tải danh sách biểu mẫu')
  } finally {
    loading.value = false
  }
}

function openUploadModal() {
  formData.value = {
    maBieuMau: '',
    tenBieuMau: '',
    moTa: '',
    file: null
  }
  uploadProgress.value = 0
  showUploadModal.value = true
}

function handleFileSelect(event) {
  const file = event.target.files[0]
  if (!file) return

  const allowedTypes = [
    'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    'application/msword',
    'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    'application/vnd.ms-excel',
    'application/pdf'
  ]

  if (!allowedTypes.includes(file.type)) {
    toast.error('Chỉ hỗ trợ file Word, Excel, PDF')
    event.target.value = ''
    return
  }

  if (file.size > 20 * 1024 * 1024) {
    toast.error('File không được vượt quá 20MB')
    event.target.value = ''
    return
  }

  formData.value.file = file
}

async function handleUpload() {
  if (!formData.value.file) {
    toast.error('Vui lòng chọn file')
    return
  }

  const data = new FormData()
  data.append('maBieuMau', formData.value.maBieuMau)
  data.append('tenBieuMau', formData.value.tenBieuMau)
  data.append('moTa', formData.value.moTa || '')
  data.append('file', formData.value.file)

  try {
    uploadProgress.value = 0
    await api.post('/admin/templates', data, {
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress: (progressEvent) => {
        uploadProgress.value = Math.round((progressEvent.loaded * 100) / progressEvent.total)
      }
    })
    toast.success('Upload biểu mẫu thành công')
    showUploadModal.value = false
    fetchTemplates()
  } catch (err) {
    toast.error(err.response?.data?.message || 'Upload thất bại')
  }
}

function getFileIcon(loaiFile) {
  if (loaiFile?.includes('word')) return '📄'
  if (loaiFile?.includes('excel') || loaiFile?.includes('sheet')) return '📊'
  if (loaiFile?.includes('pdf')) return '📕'
  return '📎'
}

function formatFileSize(bytes) {
  if (!bytes) return 'N/A'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / (1024 * 1024)).toFixed(1) + ' MB'
}

const filteredTemplates = computed(() => {
  if (!searchQuery.value) return templates.value
  const q = searchQuery.value.toLowerCase()
  return templates.value.filter(t =>
    t.tenBieuMau.toLowerCase().includes(q) ||
    t.maBieuMau.toLowerCase().includes(q)
  )
})
</script>

<template>
  <div class="templates-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">Kho Biểu mẫu</h1>
        <p class="page-subtitle">Quản lý biểu mẫu mẫu cho hệ thống</p>
      </div>
      <button v-if="canEdit" class="btn btn-primary" @click="openUploadModal">
        <Upload :size="18" /> Upload biểu mẫu
      </button>
    </div>

    <div class="search-bar">
      <Search :size="18" class="search-icon" />
      <input
        v-model="searchQuery"
        type="text"
        placeholder="Tìm kiếm biểu mẫu..."
        class="search-input"
      />
    </div>

    <div v-if="loading" class="loading-state">
      <div class="spinner"></div>
    </div>

    <div v-else-if="filteredTemplates.length === 0" class="empty-state">
      <FileText :size="48" style="opacity: 0.3" />
      <p>Chưa có biểu mẫu nào</p>
    </div>

    <div v-else class="templates-grid">
      <div v-for="template in filteredTemplates" :key="template.id" class="template-card">
        <div class="template-icon">{{ getFileIcon(template.loaiFile) }}</div>
        <div class="template-content">
          <div class="template-name">{{ template.tenBieuMau }}</div>
          <div class="template-meta">
            <span><code>{{ template.maBieuMau }}</code></span>
            <span class="version-badge">v{{ template.version }}</span>
          </div>
          <div v-if="template.moTa" class="template-desc">{{ template.moTa }}</div>
          <div class="template-footer">
            <span class="template-date">
              {{ new Date(template.uploadedAt).toLocaleDateString('vi-VN') }}
            </span>
            <a
              :href="template.fileUrl"
              target="_blank"
              class="btn btn-sm btn-ghost"
              download
            >
              <Download :size="14" /> Tải về
            </a>
          </div>
        </div>
      </div>
    </div>

    <!-- Upload Modal -->
    <div v-if="showUploadModal" class="modal-overlay" @click.self="showUploadModal = false">
      <div class="modal-content">
        <div class="modal-header">
          <h2>Upload biểu mẫu</h2>
          <button class="modal-close" @click="showUploadModal = false">×</button>
        </div>
        <form @submit.prevent="handleUpload" class="modal-body">
          <div class="form-group">
            <label>Mã biểu mẫu *</label>
            <input
              v-model="formData.maBieuMau"
              type="text"
              required
              placeholder="VD: BM_THUYET_MINH"
            />
          </div>
          <div class="form-group">
            <label>Tên biểu mẫu *</label>
            <input
              v-model="formData.tenBieuMau"
              type="text"
              required
              placeholder="VD: Mẫu thuyết minh đề tài"
            />
          </div>
          <div class="form-group">
            <label>Mô tả</label>
            <textarea
              v-model="formData.moTa"
              rows="2"
              placeholder="Mô tả ngắn về biểu mẫu..."
            ></textarea>
          </div>
          <div class="form-group">
            <label>File biểu mẫu * <span class="hint">(Word, Excel, PDF - Max 20MB)</span></label>
            <input
              ref="fileInput"
              type="file"
              accept=".doc,.docx,.xls,.xlsx,.pdf"
              @change="handleFileSelect"
              required
            />
            <div v-if="formData.file" class="file-preview">
              📎 {{ formData.file.name }} ({{ formatFileSize(formData.file.size) }})
            </div>
          </div>

          <div v-if="uploadProgress > 0 && uploadProgress < 100" class="progress-bar">
            <div class="progress-fill" :style="{ width: uploadProgress + '%' }"></div>
            <span class="progress-text">{{ uploadProgress }}%</span>
          </div>

          <div class="modal-actions">
            <button type="button" class="btn btn-ghost" @click="showUploadModal = false">
              Hủy
            </button>
            <button type="submit" class="btn btn-primary" :disabled="uploadProgress > 0 && uploadProgress < 100">
              Upload
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<style scoped>
.templates-page {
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
  font: var(--text-display-sm);
  color: var(--text-primary);
  margin: 0;
}

.page-subtitle {
  font: var(--text-body);
  color: var(--text-tertiary);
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
  color: var(--text-tertiary);
}

.search-input {
  width: 100%;
  padding: var(--space-3) var(--space-4) var(--space-3) 44px;
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-md);
  font: var(--text-body);
  color: var(--text-primary);
}

.search-input:focus {
  outline: none;
  border-color: var(--color-cyan);
}

.templates-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: var(--space-5);
}

.template-card {
  background: var(--surface-1);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
  display: flex;
  gap: var(--space-4);
  transition: all 0.2s;
}

.template-card:hover {
  background: var(--surface-2);
  border-color: var(--color-cyan);
  transform: translateY(-2px);
}

.template-icon {
  font-size: 40px;
  flex-shrink: 0;
  width: 56px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--surface-2);
  border-radius: var(--radius-md);
}

.template-content {
  flex: 1;
  min-width: 0;
}

.template-name {
  font: var(--text-md);
  font-weight: 600;
  color: var(--text-primary);
  margin-bottom: var(--space-2);
}

.template-meta {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-2);
}

code {
  background: var(--surface-3);
  padding: 2px 6px;
  border-radius: var(--radius-sm);
  font-size: 12px;
  color: var(--color-cyan);
}

.version-badge {
  background: rgba(168, 85, 247, 0.1);
  color: var(--color-violet);
  padding: 2px 8px;
  border-radius: 999px;
  font: var(--text-xs);
  font-weight: 600;
}

.template-desc {
  font: var(--text-sm);
  color: var(--text-tertiary);
  margin-bottom: var(--space-3);
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.template-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: auto;
}

.template-date {
  font: var(--text-xs);
  color: var(--text-tertiary);
}

.loading-state,
.empty-state {
  text-align: center;
  padding: var(--space-10);
  color: var(--text-tertiary);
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

.hint {
  font-weight: 400;
  color: var(--text-tertiary);
  font-size: 12px;
}

.form-group input[type="text"],
.form-group input[type="file"],
.form-group textarea {
  width: 100%;
  padding: var(--space-3);
  background: var(--surface-2);
  border: 1px solid var(--border-primary);
  border-radius: var(--radius-md);
  font: var(--text-body);
  color: var(--text-primary);
}

.form-group input:focus,
.form-group textarea:focus {
  outline: none;
  border-color: var(--color-cyan);
}

.file-preview {
  margin-top: var(--space-2);
  padding: var(--space-3);
  background: var(--surface-3);
  border-radius: var(--radius-md);
  font: var(--text-sm);
  color: var(--text-secondary);
}

.progress-bar {
  position: relative;
  height: 32px;
  background: var(--surface-3);
  border-radius: var(--radius-md);
  overflow: hidden;
  margin-bottom: var(--space-4);
}

.progress-fill {
  position: absolute;
  top: 0;
  left: 0;
  height: 100%;
  background: linear-gradient(90deg, var(--color-cyan), var(--color-emerald));
  transition: width 0.3s ease;
}

.progress-text {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  font: var(--text-sm);
  font-weight: 600;
  color: var(--text-primary);
  z-index: 1;
}

.modal-actions {
  display: flex;
  gap: var(--space-3);
  justify-content: flex-end;
  margin-top: var(--space-6);
}

@media (max-width: 768px) {
  .templates-grid {
    grid-template-columns: 1fr;
  }
}
</style>
