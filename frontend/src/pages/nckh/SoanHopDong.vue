<script setup>
/**
 * GĐ 1.6 — Phòng NCKH soạn dự thảo hợp đồng, hoặc sửa lại khi giảng viên yêu cầu sửa.
 * Được soạn khi server cho phép (can-actions.soanHopDong). Ràng buộc form khớp SoanHopDongRequest.
 */
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { useNckhStore } from '@/stores/nckh.store'
import { useToast } from '@/composables/useToast'
import EmptyState from '@/components/EmptyState.vue'
import { apiErrorMessage } from '@/utils/apiError'
import { DEFAULT_ADVANCE_RATE, validateSoanHopDong } from '@/utils/formRules'
import { formatVND, formatDate, formatDateTime, statusLabel } from '@/utils/statusConfig'
import { AlertCircle, ArrowLeft, FileText, PenTool } from '@lucide/vue'

const route = useRoute()
const router = useRouter()
const store = useNckhStore()
const toast = useToast()
const { chiTiet, canActions, loading, error, actionLoading } = storeToRefs(store)

const form = ref({ kinhPhi: null, ngayBatDau: '', ngayKetThuc: '', tyLeTamUngPhanTram: DEFAULT_ADVANCE_RATE * 100 })
const submitted = ref(false)

const hopDong = computed(() => chiTiet.value?.hopDong ?? null)
const canEditContract = computed(() => !!canActions.value.soanHopDong)
const isRevision = computed(() => !!hopDong.value)
const payload = computed(() => ({
  kinhPhi: form.value.kinhPhi,
  ngayBatDau: form.value.ngayBatDau,
  ngayKetThuc: form.value.ngayKetThuc,
  tyLeTamUng: form.value.tyLeTamUngPhanTram === '' || form.value.tyLeTamUngPhanTram == null
    ? null
    : Number(form.value.tyLeTamUngPhanTram) / 100,
}))
const validationError = computed(() => validateSoanHopDong(payload.value))
const chuNhiemName = computed(() => chiTiet.value?.giangVien?.hoTen ?? chiTiet.value?.chuNhiem ?? '—')

onMounted(async () => {
  try {
    await store.layChiTiet(route.params.id)
  } catch {
    return
  }
  // Sửa lại dự thảo: điền sẵn giá trị đã soạn
  const hd = hopDong.value
  if (hd) {
    form.value = {
      kinhPhi: hd.kinhPhi,
      ngayBatDau: hd.ngayBatDau ?? '',
      ngayKetThuc: hd.ngayKetThuc ?? '',
      tyLeTamUngPhanTram: hd.tyLeTamUng != null ? Math.round(Number(hd.tyLeTamUng) * 100) : DEFAULT_ADVANCE_RATE * 100,
    }
  }
})

async function submit() {
  submitted.value = true
  if (validationError.value || !canEditContract.value) return
  // Đọc trước khi gửi: store tải lại chi tiết sau thao tác nên lúc đó luôn đã có hợp đồng.
  const revision = isRevision.value
  try {
    await store.soanHopDong(route.params.id, payload.value)
    toast.add({ severity: 'success', summary: revision ? 'Đã cập nhật dự thảo và gửi lại giảng viên' : 'Đã gửi dự thảo hợp đồng cho giảng viên' })
    router.push(`/nckh/de-tai/${route.params.id}`)
  } catch (e) {
    toast.add({ severity: 'error', summary: 'Soạn hợp đồng thất bại', detail: apiErrorMessage(e, 'Không thể lưu hợp đồng.') })
  }
}
</script>

<template>
  <div class="page-container">
    <button class="btn btn-ghost btn-sm mb-4 flex items-center gap-2" @click="router.back()">
      <ArrowLeft :size="16" /> Quay lại
    </button>

    <div class="page-header">
      <div class="page-header-left">
        <h1 class="page-title">{{ isRevision ? 'Sửa dự thảo hợp đồng' : 'Soạn hợp đồng' }}</h1>
        <p class="page-subtitle">Lập dự thảo hợp đồng để gửi giảng viên xem và phản hồi</p>
      </div>
    </div>

    <div v-if="loading && !chiTiet" class="skeleton" style="height:200px"></div>

    <div v-else-if="error" class="alert alert-danger">
      <AlertCircle :size="18" /> {{ error }}
    </div>

    <div v-else-if="chiTiet && !canEditContract" class="contract-readonly-card">
      <div class="contract-readonly-icon">
        <AlertCircle :size="20" />
      </div>
      <div class="contract-readonly-body">
        <h2>Không thể soạn hợp đồng lúc này</h2>
        <p>
          Đề tài: {{ statusLabel(chiTiet.trangThai) }}<template v-if="hopDong"> · hợp đồng: {{ statusLabel(hopDong.trangThai) }}</template>.
          Chỉ soạn khi đề tài đang lập hợp đồng và chưa có dự thảo, hoặc khi giảng viên yêu cầu sửa.
        </p>
        <div class="contract-readonly-actions">
          <button class="btn btn-secondary" @click="router.push(`/nckh/de-tai/${route.params.id}`)">
            Về chi tiết đề tài
          </button>
        </div>
      </div>
    </div>

    <div v-else-if="chiTiet" class="form-grid">
      <div class="hop-dong-preview">
        <h3 class="preview-title">Xem trước hợp đồng</h3>
        <div class="preview-body">
          <p><strong>Đề tài:</strong> {{ chiTiet.tenDeTai }}</p>
          <p><strong>Mã số:</strong> <span class="mono">{{ chiTiet.maSo }}</span></p>
          <p><strong>Chủ nhiệm:</strong> {{ chuNhiemName }}</p>
          <p><strong>Kinh phí:</strong> {{ formatVND(form.kinhPhi) }}</p>
          <p><strong>Thời gian:</strong> {{ formatDate(form.ngayBatDau) }} – {{ formatDate(form.ngayKetThuc) }}</p>
          <p><strong>Tạm ứng tối đa:</strong> {{ form.tyLeTamUngPhanTram }}% kinh phí</p>
        </div>
      </div>

      <div class="form-card">
        <div v-if="chiTiet.hopDongFeedback" class="feedback-box mb-4">
          <strong>Phản hồi cần xử lý</strong>
          <p>{{ chiTiet.hopDongFeedback.noiDung }}</p>
          <span>{{ chiTiet.hopDongFeedback.actor || 'Giảng viên' }} · {{ formatDateTime(chiTiet.hopDongFeedback.createdAt) }}</span>
        </div>

        <form novalidate @submit.prevent="submit">
          <div class="form-group">
            <label class="form-label" for="hd-kinh-phi">Kinh phí hợp đồng (đồng) <span class="required">*</span></label>
            <input id="hd-kinh-phi" v-model.number="form.kinhPhi" type="number" min="1" step="1" class="form-input mono" />
          </div>

          <div class="form-2col">
            <div class="form-group">
              <label class="form-label" for="hd-bat-dau">Ngày bắt đầu <span class="required">*</span></label>
              <input id="hd-bat-dau" v-model="form.ngayBatDau" type="date" class="form-input" />
            </div>
            <div class="form-group">
              <label class="form-label" for="hd-ket-thuc">Ngày kết thúc <span class="required">*</span></label>
              <input id="hd-ket-thuc" v-model="form.ngayKetThuc" type="date" class="form-input" :min="form.ngayBatDau || undefined" />
            </div>
          </div>

          <div class="form-group">
            <label class="form-label" for="hd-ty-le">Tỷ lệ tạm ứng tối đa (% kinh phí)</label>
            <input id="hd-ty-le" v-model.number="form.tyLeTamUngPhanTram" type="number" min="0" max="100" step="0.01" class="form-input" />
            <span class="form-help">Mặc định {{ DEFAULT_ADVANCE_RATE * 100 }}% (BR-05). Hạn mức tạm ứng của giảng viên tính theo tỷ lệ này.</span>
          </div>

          <div v-if="submitted && validationError" class="form-error mb-4" role="alert">{{ validationError }}</div>

          <div class="form-actions">
            <button type="button" class="btn btn-secondary" :disabled="actionLoading.soanHopDong" @click="router.back()">Hủy</button>
            <button type="submit" class="btn btn-primary" :disabled="actionLoading.soanHopDong">
              <span v-if="actionLoading.soanHopDong" class="spinner" style="width:14px;height:14px;border-width:2px"></span>
              <PenTool v-else :size="16" />
              {{ actionLoading.soanHopDong ? 'Đang gửi...' : isRevision ? 'Lưu chỉnh sửa và gửi GV xem' : 'Lưu và gửi GV xem' }}
            </button>
          </div>
        </form>
      </div>
    </div>

    <EmptyState v-else :icon="FileText" title="Không tìm thấy đề tài" />
  </div>
</template>

<style scoped>
.form-grid {
  display: grid;
  grid-template-columns: minmax(280px, 1fr) minmax(320px, 1fr);
  gap: var(--space-6);
  align-items: start;
}

.hop-dong-preview,
.form-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
}

.preview-title {
  font: var(--text-h4);
  color: var(--color-text-primary);
  margin-bottom: var(--space-4);
}

.preview-body {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  color: var(--color-text-secondary);
}


.contract-readonly-card {
  display: flex;
  align-items: flex-start;
  gap: var(--space-4);
  background: var(--color-surface);
  border: 1px solid color-mix(in srgb, var(--color-warning-text) 35%, var(--color-border));
  border-radius: var(--radius-lg);
  padding: var(--space-5);
}

.contract-readonly-icon {
  width: 40px;
  height: 40px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-md);
  color: var(--color-warning-text);
  background: color-mix(in srgb, var(--color-warning-text) 12%, transparent);
  flex-shrink: 0;
}

.contract-readonly-body h2 {
  font: var(--text-h3);
  color: var(--color-text-primary);
  margin-bottom: var(--space-2);
}

.contract-readonly-body p {
  font: var(--text-body);
  color: var(--color-text-secondary);
  margin-bottom: var(--space-4);
}

.contract-readonly-actions {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
}



.form-help {
  display: block;
  margin-top: var(--space-1);
  font: var(--text-caption);
  color: var(--color-text-muted);
}

.feedback-box {
  border: 1px solid color-mix(in srgb, var(--color-warning-text) 35%, var(--color-border));
  border-radius: var(--radius-md);
  padding: var(--space-3);
  background: color-mix(in srgb, var(--color-warning-text) 8%, var(--color-surface));
  color: var(--color-text-secondary);
}

.feedback-box strong {
  display: block;
  color: var(--color-text-primary);
  margin-bottom: var(--space-1);
}

.feedback-box p {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.feedback-box span {
  display: block;
  margin-top: var(--space-2);
  font: var(--text-caption);
  color: var(--color-text-muted);
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-3);
  padding-top: var(--space-5);
  border-top: 1px solid var(--color-border);
  margin-top: var(--space-5);
}

@media (max-width: 800px) {
  .form-grid {
    grid-template-columns: 1fr;
  }

  .contract-readonly-card {
    flex-direction: column;
  }
}
</style>
