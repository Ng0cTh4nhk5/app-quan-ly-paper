<script setup>
import { ref, computed, onMounted } from 'vue'
import { Settings, Save } from '@lucide/vue'
import api from '@/api/axios'
import { formatDateTime } from '@/utils/statusConfig'
import { useToast } from '@/composables/useToast'
import { apiErrorMessage } from '@/utils/apiError'
import { useAuthStore } from '@/stores/auth.store'
import { hasRequiredRole, CONFIG_WRITE_ROLES } from '@/utils/roleGuard'

const toast = useToast()
const auth = useAuthStore()
// Sửa tham số chỉ ADMIN (SystemConfigController PUT hasRole('ADMIN')); NCKH xem read-only
const canEdit = computed(() => hasRequiredRole(CONFIG_WRITE_ROLES, auth.role))
const cycles = ref([])
const selectedCycleId = ref(null)
const configs = ref({})
const loading = ref(false)
const saving = ref(false)
const lastUpdated = ref(null)

// 6 tham số theo spec F-AD-10 (docs/specs/luong-admin/gd-0-1-cau-hinh-chuong-trinh.md)
// và admin.yaml SystemConfigResponse — đều là số nguyên dương.
const configDefinitions = [
  { key: 'deadline_treo_draft_ngay', label: 'Tự động treo bản nháp sau', type: 'number', unit: 'ngày',
    tooltip: 'Số ngày ở trạng thái Draft trước khi hệ thống tự động treo đề tài', default: 90 },
  { key: 'deadline_treo_bo_sung_ngay', label: 'Tự động treo khi chờ bổ sung hồ sơ sau', type: 'number', unit: 'ngày',
    tooltip: 'Số ngày ở Cho_Bo_Sung_Ho_So trước khi tự động treo', default: 30 },
  { key: 'deadline_treo_sua_thuyet_minh_ngay', label: 'Tự động treo khi chờ sửa thuyết minh sau', type: 'number', unit: 'ngày',
    tooltip: 'Số ngày ở Cho_Chinh_Sua_Thuyet_Minh trước khi tự động treo', default: 30 },
  { key: 'deadline_treo_lap_hop_dong_ngay', label: 'Tự động treo khi lập hợp đồng sau', type: 'number', unit: 'ngày',
    tooltip: 'Số ngày ở Dang_Lap_Hop_Dong trước khi tự động treo', default: 30 },
  { key: 'phan_bien_de_xuat_toi_thieu', label: 'Số phản biện đề xuất tối thiểu', type: 'number', unit: 'người',
    tooltip: 'Số người phản biện tối thiểu GV phải đề xuất khi nộp hồ sơ', default: 2 },
  { key: 'han_chinh_sua_sau_nghiem_thu_ngay', label: 'Hạn chỉnh sửa sau nghiệm thu', type: 'number', unit: 'ngày',
    tooltip: 'Số ngày GV được phép sửa báo cáo sau khi có kết luận nghiệm thu', default: 30 }
]

onMounted(async () => {
  await fetchCycles()
})

async function fetchCycles() {
  try {
    const res = await api.get('/admin/nckh-cycles')
    cycles.value = res.data || []
    if (cycles.value.length > 0) {
      selectedCycleId.value = cycles.value[0].id
      fetchConfig()
    }
  } catch (err) {
    toast.error('Không thể tải danh sách kỳ NCKH')
  }
}

async function fetchConfig() {
  if (!selectedCycleId.value) return
  loading.value = true
  try {
    const res = await api.get(`/admin/nckh-cycles/${selectedCycleId.value}/system-config`)
    const data = res.data || {}

    // Initialize configs with defaults
    configs.value = {}
    configDefinitions.forEach(def => {
      configs.value[def.key] = data[def.key] ?? def.default
    })

    lastUpdated.value = data.updatedAt || null
  } catch (err) {
    toast.error('Không thể tải cấu hình hệ thống')
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  if (!selectedCycleId.value) return

  saving.value = true
  try {
    // admin.yaml UpdateSystemConfigRequest: object {key: integer}
    const payload = {}
    for (const def of configDefinitions) {
      const value = Number(configs.value[def.key])
      if (!Number.isInteger(value) || value <= 0) {
        toast.error(`${def.label}: giá trị không hợp lệ. Vui lòng nhập số nguyên dương.`)
        saving.value = false
        return
      }
      payload[def.key] = value
    }

    await api.put(`/admin/nckh-cycles/${selectedCycleId.value}/system-config`, payload)
    toast.success('Lưu cấu hình thành công')
    fetchConfig()
  } catch (err) {
    toast.error(apiErrorMessage(err, 'Có lỗi xảy ra khi lưu cấu hình'))
  } finally {
    saving.value = false
  }
}

const selectedCycle = computed(() =>
  cycles.value.find(c => c.id === selectedCycleId.value)
)
</script>

<template>
  <div class="system-config-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">Cấu hình Hệ thống</h1>
        <p class="page-subtitle">Cấu hình tham số vận hành cho từng kỳ NCKH</p>
      </div>
      <button
        v-if="canEdit"
        class="btn btn-primary"
        @click="handleSave"
        :disabled="!selectedCycleId || saving"
      >
        <Save :size="18" /> {{ saving ? 'Đang lưu...' : 'Lưu thay đổi' }}
      </button>
    </div>

    <div class="cycle-selector">
      <label>Chọn kỳ NCKH:</label>
      <select v-model="selectedCycleId" @change="fetchConfig">
        <option v-for="cycle in cycles" :key="cycle.id" :value="cycle.id">
          {{ cycle.tenKy }} ({{ cycle.namHoc }})
        </option>
      </select>
    </div>

    <div v-if="loading" class="loading-state">
      <div class="spinner"></div>
    </div>

    <div v-else-if="selectedCycle" class="config-container">
      <div class="config-card">
        <div class="card-header">
          <Settings :size="20" />
          <h2>Tham số cấu hình</h2>
        </div>

        <div class="config-list">
          <div
            v-for="def in configDefinitions"
            :key="def.key"
            class="config-item"
          >
            <div class="config-label">
              <label :for="def.key">{{ def.label }}</label>
              <span class="tooltip-icon" :title="def.tooltip">?</span>
            </div>
            <div class="config-input-group">
              <input
                :id="def.key"
                v-model="configs[def.key]"
                :type="def.type"
                :step="def.type === 'decimal' ? '0.01' : '1'"
                :min="def.type === 'number' || def.type === 'decimal' ? '1' : undefined"
                class="config-input"
                :readonly="!canEdit"
              />
              <span class="input-unit">{{ def.unit }}</span>
            </div>
            <div class="config-hint">{{ def.tooltip }}</div>
          </div>
        </div>

        <div v-if="lastUpdated" class="last-updated">
          <span>Cập nhật lần cuối: {{ formatDateTime(lastUpdated) }}</span>
        </div>
      </div>

      <div class="info-box">
        <h3>📌 Lưu ý</h3>
        <ul>
          <li>Cấu hình này áp dụng riêng cho kỳ <strong>{{ selectedCycle.tenKy }}</strong></li>
          <li>Các kỳ khác có bộ cấu hình độc lập</li>
          <li>Thay đổi cấu hình sẽ ảnh hưởng ngay lập tức đến các quy trình đang chạy</li>
          <li>Tỷ lệ tạm ứng tối đa: nhập dưới dạng số (VD: 70 = 70%)</li>
          <li>Nhắc trước hạn chót: nhập danh sách số ngày cách nhau bởi dấu phẩy</li>
        </ul>
      </div>
    </div>
  </div>
</template>

<style scoped>
.system-config-page {
  max-width: 900px;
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

.cycle-selector {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  margin-bottom: var(--space-8);
}

.cycle-selector label {
  font: var(--text-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
}

.cycle-selector select {
  flex: 1;
  max-width: 400px;
  padding: var(--space-3);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font: var(--text-body);
  color: var(--color-text-primary);
}

.config-container {
  display: grid;
  gap: var(--space-6);
}

.config-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.card-header {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-5);
  background: var(--color-surface-alt);
  border-bottom: 1px solid var(--color-border);
}

.card-header h2 {
  font: var(--text-body-lg);
  font-weight: 600;
  color: var(--color-text-primary);
  margin: 0;
}

.config-list {
  padding: var(--space-6);
  display: grid;
  gap: var(--space-6);
}

.config-item {
  display: grid;
  gap: var(--space-2);
}

.config-label {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.config-label label {
  font: var(--text-sm);
  font-weight: 500;
  color: var(--color-text-primary);
}

.tooltip-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  background: var(--color-border);
  color: var(--color-text-muted);
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  cursor: help;
}

.config-input-group {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.config-input {
  flex: 1;
  padding: var(--space-3);
  background: var(--color-surface-alt);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font: var(--text-body);
  color: var(--color-text-primary);
}

.config-input:focus {
  outline: none;
  border-color: var(--color-cyan);
}

.input-unit {
  font: var(--text-sm);
  color: var(--color-text-muted);
  min-width: 60px;
  text-align: right;
}

.config-hint {
  font: var(--text-caption);
  color: var(--color-text-muted);
  line-height: 1.4;
}

.last-updated {
  padding: var(--space-4) var(--space-6);
  background: var(--color-surface-alt);
  border-top: 1px solid var(--color-border);
  font: var(--text-caption);
  color: var(--color-text-muted);
  text-align: right;
}

.info-box {
  background: rgba(59, 130, 246, 0.05);
  border: 1px solid rgba(59, 130, 246, 0.2);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
}

.info-box h3 {
  font: var(--text-body);
  font-weight: 600;
  color: var(--color-text-primary);
  margin: 0 0 var(--space-3) 0;
}

.info-box ul {
  margin: 0;
  padding-left: var(--space-5);
  display: grid;
  gap: var(--space-2);
}

.info-box li {
  font: var(--text-sm);
  color: var(--color-text-secondary);
  line-height: 1.5;
}

.loading-state {
  text-align: center;
  padding: var(--space-10);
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

@media (max-width: 768px) {
  .page-header {
    flex-direction: column;
  }

  .cycle-selector {
    flex-direction: column;
    align-items: stretch;
  }

  .cycle-selector select {
    max-width: none;
  }
}
</style>
