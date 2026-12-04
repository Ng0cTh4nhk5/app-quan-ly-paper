<script setup>
/** F-GV-01 — GV tạo đề tài (Draft) trong kỳ NCKH đang mở, theo một chương trình NCKH đang hoạt động. */
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useDetaiStore } from '@/stores/detai.store'
import { useToast } from '@/composables/useToast'
import api from '@/api/axios'
import { apiErrorMessage } from '@/utils/apiError'

const router    = useRouter()
const store     = useDetaiStore()
const toast     = useToast()
const submitting = ref(false)
const kyNckhList = ref([])
const chuongTrinhList = ref([])
const loadError = ref('')
const loadingOptions = ref(true)

onMounted(async () => {
  try {
    const [ky, ct] = await Promise.all([api.get('/ky-nckh'), api.get('/chuong-trinh')])
    // Chỉ tạo đề tài trong kỳ đang mở (server cũng chặn)
    kyNckhList.value = (Array.isArray(ky.data) ? ky.data : []).filter(k => k.trangThai === 'DANG_MO')
    // F-AD-03 BR-01: chương trình quyết định Quy định hồ sơ áp dụng cho đề tài
    chuongTrinhList.value = Array.isArray(ct.data) ? ct.data : []
    if (kyNckhList.value.length === 1) form.kyNckhId = kyNckhList.value[0].id
    if (chuongTrinhList.value.length === 1) form.chuongTrinhId = chuongTrinhList.value[0].id
  } catch (e) {
    loadError.value = apiErrorMessage(e, 'Không thể tải danh sách kỳ NCKH / chương trình.')
  } finally {
    loadingOptions.value = false
  }
})

const form = reactive({ tenDeTai: '', linhVuc: '', kyNckhId: '', chuongTrinhId: '', moTa: '' })
const errors = reactive({ tenDeTai: '', kyNckhId: '', chuongTrinhId: '' })

const LINH_VUC = [
  'Khoa học máy tính', 'Toán học', 'Vật lý', 'Hóa học',
  'Điện tử - Tự động hóa', 'Hệ thống thông tin', 'Giáo dục học',
  'Vật liệu học', 'Kinh tế học', 'Khác',
]

function validate() {
  errors.tenDeTai = !form.tenDeTai.trim() ? 'Tên đề tài không được để trống.' : ''
  errors.kyNckhId = !form.kyNckhId ? 'Vui lòng chọn kỳ NCKH.' : ''
  errors.chuongTrinhId = !form.chuongTrinhId ? 'Vui lòng chọn chương trình NCKH.' : ''
  return !errors.tenDeTai && !errors.kyNckhId && !errors.chuongTrinhId
}

async function submit() {
  if (!validate()) return
  submitting.value = true
  try {
    const dt = await store.taoDeTai({
      ...form,
      kyNckhId: Number(form.kyNckhId),
      chuongTrinhId: Number(form.chuongTrinhId),
    })
    toast.add({ severity: 'success', summary: 'Tạo thành công',
      detail: `Mã đề tài: ${dt.maSo}`, life: 4000 })
    router.push(`/gv/de-tai/${dt.id}`)
  } catch (e) {
    toast.add({ severity: 'error', summary: 'Không thể tạo đề tài', detail: apiErrorMessage(e, 'Có lỗi xảy ra.'), life: 5000 })
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page-container">
    <div class="page-header">
      <div class="page-header-left">
        <h1 class="page-title">Tạo đề tài mới</h1>
        <p class="page-subtitle">Điền thông tin cơ bản để khởi tạo đề tài nghiên cứu</p>
      </div>
    </div>

    <div v-if="loadError" class="alert alert-danger mb-4" role="alert">{{ loadError }}</div>
    <div v-else-if="!loadingOptions && !kyNckhList.length" class="alert alert-warning mb-4" role="alert">
      Hiện không có kỳ NCKH nào đang mở đăng ký. Vui lòng chờ Phòng NCKH mở kỳ mới.
    </div>

    <div class="form-card">
      <form @submit.prevent="submit">
        <!-- Tên đề tài -->
        <div class="form-group">
          <label class="form-label">Tên đề tài <span class="required">*</span></label>
          <input
            v-model="form.tenDeTai"
            class="form-input" :class="{ 'is-error': errors.tenDeTai }"
            placeholder="Nhập tên đề tài nghiên cứu..."
            maxlength="500"
          />
          <span v-if="errors.tenDeTai" class="form-error">{{ errors.tenDeTai }}</span>
          <span class="form-hint">{{ form.tenDeTai.length }}/500 ký tự</span>
        </div>

        <!-- Chương trình NCKH (F-AD-03 BR-01) -->
        <div class="form-group">
          <label class="form-label">Chương trình NCKH <span class="required">*</span></label>
          <select
            v-model="form.chuongTrinhId"
            class="form-select" :class="{ 'is-error': errors.chuongTrinhId }"
          >
            <option value="">— Chọn chương trình —</option>
            <option v-for="ct in chuongTrinhList" :key="ct.id" :value="ct.id">{{ ct.ten }}</option>
          </select>
          <span v-if="errors.chuongTrinhId" class="form-error">{{ errors.chuongTrinhId }}</span>
          <span v-else class="form-hint">Chương trình quyết định danh sách hồ sơ bắt buộc khi gửi đăng ký.</span>
        </div>

        <div class="form-row">
          <!-- Lĩnh vực -->
          <div class="form-group">
            <label class="form-label">Lĩnh vực nghiên cứu</label>
            <select v-model="form.linhVuc" class="form-select">
              <option value="">— Chọn lĩnh vực —</option>
              <option v-for="lv in LINH_VUC" :key="lv" :value="lv">{{ lv }}</option>
            </select>
          </div>

          <!-- Kỳ NCKH -->
          <div class="form-group">
            <label class="form-label">Kỳ NCKH <span class="required">*</span></label>
            <select
              v-model="form.kyNckhId"
              class="form-select" :class="{ 'is-error': errors.kyNckhId }"
            >
              <option value="">— Chọn kỳ —</option>
              <option v-for="k in kyNckhList" :key="k.id" :value="k.id">{{ k.ten }}</option>
            </select>
            <span v-if="errors.kyNckhId" class="form-error">{{ errors.kyNckhId }}</span>
          </div>
        </div>

        <!-- Mô tả -->
        <div class="form-group">
          <label class="form-label">Mô tả sơ bộ</label>
          <textarea v-model="form.moTa" class="form-textarea" rows="5"
            placeholder="Mô tả ngắn gọn về mục tiêu, phương pháp và kết quả dự kiến của đề tài...">
          </textarea>
        </div>

        <!-- Actions -->
        <div class="form-actions">
          <button type="button" class="btn btn-secondary" @click="router.back()">Hủy</button>
          <button type="submit" class="btn btn-primary" :disabled="submitting">
            <span v-if="submitting" class="spinner" style="width:14px;height:14px"></span>
            {{ submitting ? 'Đang tạo...' : 'Tạo đề tài' }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<style scoped>
.form-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-8);
  max-width: 720px;
}
.form-row {
  display: grid; grid-template-columns: 1fr 1fr; gap: var(--space-4);
}
.form-hint { font: var(--text-caption); color: var(--color-text-muted); margin-top: 4px; }
.form-actions {
  display: flex; justify-content: flex-end; gap: var(--space-3);
  padding-top: var(--space-6); border-top: 1px solid var(--color-border);
  margin-top: var(--space-6);
}
@media (max-width: 600px) {
  .form-row { grid-template-columns: 1fr; }
}
</style>
