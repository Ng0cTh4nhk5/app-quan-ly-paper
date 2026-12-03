<script setup>
/**
 * F-NK-13 — Gia hạn hàng loạt (bất khả kháng): cộng thêm số ngày cho mọi đề tài Đang thực hiện.
 * Hai bước: nhập → xác nhận (không hoàn tác được). Lý do bắt buộc (BR-14).
 */
import { ref, computed } from 'vue'
import api from '@/api/axios'
import { apiErrorMessage } from '@/utils/apiError'
import { validateLyDo } from '@/utils/formRules'
import { Layers, X } from '@lucide/vue'

const props = defineProps({
  soLuongDeTai: { type: Number, default: null }, // số đề tài Đang thực hiện; null = chưa biết
})
const emit = defineEmits(['close', 'success'])

const additionalDays = ref('')
const reason = ref('')
const confirmed = ref(false)
const loading = ref(false)
const error = ref('')

const daysNum = computed(() => Number.parseInt(additionalDays.value, 10) || 0)
const soLuongText = computed(() => props.soLuongDeTai == null ? 'tất cả' : String(props.soLuongDeTai))

function validate() {
  if (daysNum.value < 1 || daysNum.value > 3650) return 'Số ngày gia hạn phải từ 1 đến 3650.'
  return validateLyDo(reason.value, 'Lý do gia hạn hàng loạt')
}

async function submit() {
  error.value = validate()
  if (error.value) return
  if (!confirmed.value) {
    confirmed.value = true
    return
  }
  loading.value = true
  try {
    const res = await api.post('/extensions/bulk', { additionalDays: daysNum.value, reason: reason.value.trim() })
    emit('success', res.data)
  } catch (e) {
    error.value = apiErrorMessage(e, 'Gia hạn hàng loạt thất bại.')
    confirmed.value = false
  } finally {
    loading.value = false
  }
}

function close() {
  if (!loading.value) emit('close')
}
</script>

<template>
  <div class="dialog-overlay" @click.self="close">
    <div class="dialog" role="dialog" aria-modal="true" aria-labelledby="bulk-modal-title">
      <div class="dialog-header">
        <h2 id="bulk-modal-title" class="card-title flex items-center gap-2">
          <Layers :size="20" /> Gia hạn hàng loạt
        </h2>
        <button type="button" class="btn btn-ghost btn-sm" aria-label="Đóng" :disabled="loading" @click="close"><X :size="18" /></button>
      </div>

      <form class="dialog-body" @submit.prevent="submit">
        <div class="alert alert-info mb-3">
          <span>Thao tác này cộng thêm số ngày vào ngày kết thúc của <strong>{{ soLuongText }}</strong> đề tài đang thực hiện.</span>
        </div>

        <div class="form-group">
          <label class="form-label" for="bulk-days">Số ngày cộng thêm <span class="required">*</span></label>
          <input
            id="bulk-days"
            v-model="additionalDays"
            type="number"
            min="1"
            max="3650"
            class="form-input"
            placeholder="30"
            :disabled="confirmed"
          />
        </div>

        <div class="form-group">
          <label class="form-label" for="bulk-reason">Lý do <span class="required">*</span></label>
          <textarea
            id="bulk-reason"
            v-model="reason"
            class="form-textarea"
            rows="3"
            maxlength="2000"
            placeholder="Ví dụ: Ảnh hưởng dịch bệnh, thiên tai..."
            :disabled="confirmed"
          ></textarea>
        </div>

        <div v-if="confirmed" class="alert alert-warning mb-3" role="alert">
          <span>
            Bạn sắp cộng thêm <strong>{{ daysNum }} ngày</strong> cho <strong>{{ soLuongText }}</strong> đề tài.
            Hành động này không thể hoàn tác. Bấm "Xác nhận" để tiếp tục.
          </span>
        </div>
        <div v-if="error" class="alert alert-danger mb-3" role="alert">{{ error }}</div>

        <div class="dialog-footer">
          <button type="button" class="btn btn-secondary" :disabled="loading" @click="confirmed ? (confirmed = false) : close()">
            {{ confirmed ? 'Quay lại' : 'Huỷ' }}
          </button>
          <button type="submit" class="btn" :class="confirmed ? 'btn-warning' : 'btn-primary'" :disabled="loading">
            {{ loading ? 'Đang gia hạn...' : confirmed ? 'Xác nhận' : 'Tiếp tục' }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>
