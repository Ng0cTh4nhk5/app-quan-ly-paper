<script setup>
/**
 * F-NK-14 — Phòng NCKH xác nhận đề tài đủ điều kiện nghiệm thu (T11: Đang thực hiện → Chờ nghiệm thu)
 * hoặc yêu cầu bổ sung hồ sơ nghiệm thu (bắt buộc nội dung, BR-14).
 * PATCH /topics/{id}/confirm-eligible { action, feedback }.
 */
import { ref } from 'vue'
import { CheckCircle2, MessageSquareWarning, FileCheck, AlertCircle } from '@lucide/vue'
import { useNckhStore } from '@/stores/nckh.store'
import { apiErrorMessage } from '@/utils/apiError'

const props = defineProps({
  topic: { type: Object, required: true },
  /** Hiện mã + tên đề tài (dùng trong danh sách); trong trang chi tiết thì ẩn. */
  showTitle: { type: Boolean, default: true },
})
const emit = defineEmits(['confirmed', 'supplementRequested'])
const store = useNckhStore()

const feedback = ref('')
const showSupplement = ref(false)
const loading = ref(false)
const error = ref(null)

async function send(action) {
  error.value = null
  if (action === 'REQUEST_SUPPLEMENT' && !feedback.value.trim()) {
    error.value = 'Vui lòng nhập nội dung cần bổ sung.'
    return
  }
  loading.value = true
  try {
    await store.xacNhanDuDkNt(props.topic.id, { action, feedback: feedback.value.trim() })
    feedback.value = ''
    showSupplement.value = false
    emit(action === 'CONFIRM_ELIGIBLE' ? 'confirmed' : 'supplementRequested')
  } catch (e) {
    error.value = apiErrorMessage(e, 'Không thể cập nhật xác nhận nghiệm thu.')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="ce-panel">
    <div v-if="showTitle" class="ce-head">
      <span class="mono ce-code">{{ topic.maSo }}</span>
      <RouterLink :to="`/nckh/de-tai/${topic.id}`" class="ce-title">{{ topic.tenDeTai }}</RouterLink>
      <span v-if="topic.chuNhiem" class="text-muted text-sm">Chủ nhiệm: {{ topic.chuNhiem }}</span>
    </div>

    <div class="ce-status" :class="topic.baoCaoDaNop ? 'alert alert-success' : 'alert alert-warning'">
      <component :is="topic.baoCaoDaNop ? CheckCircle2 : AlertCircle" :size="16" class="shrink-0" />
      <span v-if="topic.baoCaoDaNop">Giảng viên đã nộp báo cáo kết quả.</span>
      <span v-else>Giảng viên chưa nộp (hoặc đang nộp lại) báo cáo kết quả.</span>
    </div>

    <div class="ce-actions">
      <button class="btn btn-primary flex items-center gap-2" :disabled="!topic.baoCaoDaNop || loading" @click="send('CONFIRM_ELIGIBLE')">
        <span v-if="loading && !showSupplement" class="spinner" style="width:14px;height:14px;border-width:2px" />
        <FileCheck v-else :size="16" />
        Xác nhận đủ điều kiện nghiệm thu
      </button>
      <button
        class="btn btn-secondary flex items-center gap-2"
        :disabled="!topic.baoCaoDaNop || loading"
        :aria-expanded="showSupplement"
        @click="showSupplement = !showSupplement; error = null"
      >
        <MessageSquareWarning :size="16" /> Yêu cầu bổ sung
      </button>
    </div>

    <div v-if="showSupplement" class="ce-supplement">
      <label class="form-group">
        <span class="form-label">Nội dung cần bổ sung <span class="required">*</span></span>
        <textarea v-model="feedback" class="form-textarea" rows="3" maxlength="5000"
          placeholder="Mô tả cụ thể những gì giảng viên cần bổ sung..." />
      </label>
      <div class="ce-send">
        <button class="btn btn-warning" :disabled="loading" @click="send('REQUEST_SUPPLEMENT')">
          <span v-if="loading" class="spinner" style="width:14px;height:14px;border-width:2px" />
          Gửi yêu cầu bổ sung
        </button>
      </div>
    </div>

    <div v-if="error" class="form-error" role="alert">{{ error }}</div>
  </div>
</template>

<style scoped>
.ce-panel { display: flex; flex-direction: column; gap: var(--space-3); }
.ce-head { display: flex; flex-direction: column; gap: 2px; }
.ce-code { font-size: 12px; color: var(--color-accent); font-weight: 600; }
.ce-title { font: var(--text-h4); color: var(--color-text-primary); text-decoration: none; }
.ce-title:hover { color: var(--color-accent); }
.ce-status { display: flex; align-items: center; gap: var(--space-2); margin: 0; }
.ce-actions { display: flex; gap: var(--space-2); flex-wrap: wrap; }
.ce-supplement { display: flex; flex-direction: column; gap: var(--space-2); }
.ce-send { display: flex; justify-content: flex-end; }
</style>
