<script setup>
/**
 * SubmitResultReportSection.vue — GV nộp báo cáo kết quả đề tài (1C).
 * Chỉ hiển thị khi topic.trangThai === 'DANG_THUC_HIEN'.
 * Design: QLNCKH Design System — tonal Success Green khi đã nộp.
 */
import { ref, computed } from 'vue'
import { FileCheck2, Upload, CheckCircle } from 'lucide-vue-next'
import api from '@/api/axios'

const props = defineProps({
  topicId: { type: [Number, String], required: true },
  trangThai: { type: String, required: true },
})
const emit = defineEmits(['submitted'])

const note      = ref('')
const submitted = ref(false)
const loading   = ref(false)
const error     = ref(null)

const canSubmit = computed(() =>
  ['DANG_THUC_HIEN'].includes(props.trangThai) && !submitted.value
)

async function submitReport() {
  if (!canSubmit.value) return
  loading.value = true; error.value = null
  try {
    await api.post(`/topics/${props.topicId}/result-report`, { note: note.value || undefined })
    submitted.value = true
    emit('submitted')
  } catch (e) {
    error.value = e.response?.data?.message ?? 'Không thể ghi nhận nộp báo cáo. Vui lòng thử lại.'
  } finally { loading.value = false }
}
</script>

<template>
  <div class="rr-section">
    <div v-if="submitted" class="rr-success">
      <CheckCircle :size="20" style="stroke-width:1.75; flex-shrink:0" />
      <div>
        <div class="rr-success-title">Đã ghi nhận nộp báo cáo kết quả</div>
        <div class="rr-success-sub">P.NCKH sẽ xem xét và xác nhận đủ điều kiện nghiệm thu.</div>
      </div>
    </div>

    <div v-else-if="canSubmit" class="rr-form">
      <div class="rr-header">
        <FileCheck2 :size="18" style="stroke-width:1.75; color: var(--color-accent)" />
        <span class="rr-title">Nộp báo cáo kết quả</span>
      </div>
      <p class="rr-desc">
        Tải lên file báo cáo kết quả qua mục <strong>Tài liệu</strong> bên dưới, sau đó nhấn
        "Xác nhận đã nộp" để thông báo cho P.NCKH.
      </p>
      <textarea
        v-model="note"
        class="rr-textarea"
        rows="2"
        placeholder="Ghi chú cho P.NCKH (tùy chọn)..."
      />
      <div v-if="error" class="rr-error">{{ error }}</div>
      <div class="rr-actions">
        <button class="btn btn-primary flex items-center gap-2" :disabled="loading" @click="submitReport">
          <span v-if="loading" class="spinner" style="width:14px;height:14px;border-width:2px" />
          <Upload v-else :size="16" style="stroke-width:1.75" />
          {{ loading ? 'Đang gửi...' : 'Xác nhận đã nộp báo cáo' }}
        </button>
      </div>
    </div>

    <div v-else class="rr-inactive">
      <span>Chức năng nộp báo cáo chỉ khả dụng khi đề tài đang thực hiện.</span>
    </div>
  </div>
</template>

<style scoped>
.rr-section { border: 1px solid var(--color-border); border-radius: var(--radius-lg); overflow: hidden; }
.rr-success {
  display: flex; align-items: flex-start; gap: var(--space-3);
  padding: var(--space-4);
  background: oklch(from var(--color-success, #22c55e) calc(l + 0.36) c h / 0.15);
  color: var(--color-success-text, #15803d);
  border-radius: var(--radius-lg);
}
.rr-success-title { font: var(--text-body); font-weight: 600; color: inherit; }
.rr-success-sub   { font: var(--text-sm); margin-top: 2px; color: inherit; opacity: 0.8; }
.rr-form { padding: var(--space-4); display: flex; flex-direction: column; gap: var(--space-3); }
.rr-header { display: flex; align-items: center; gap: var(--space-2); }
.rr-title { font: var(--text-body); font-weight: 600; color: var(--color-text-primary); }
.rr-desc { font: var(--text-sm); color: var(--color-text-secondary); line-height: 1.6; }
.rr-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--space-2) var(--space-3);
  font: var(--text-body); color: var(--color-text-primary);
  background: var(--color-bg-white, #fff);
  resize: vertical;
}
.rr-textarea:focus { outline: none; border-color: var(--color-accent); box-shadow: 0 0 0 2px var(--color-accent-ring, rgba(13,148,136,.15)); }
.rr-error { font: var(--text-sm); color: var(--color-error-text, #dc2626); }
.rr-actions { display: flex; }
.rr-inactive { padding: var(--space-4); font: var(--text-body); color: var(--color-text-muted); text-align: center; }
</style>
