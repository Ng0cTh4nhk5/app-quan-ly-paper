<script setup>
/**
 * GĐ 1.2 — Phản biện đề xuất: GV khai ứng viên phản biện khi đăng ký (số tối thiểu theo cấu hình kỳ).
 * Chỉ sửa được khi đề tài còn là bản nháp (`editable`).
 */
import { ref } from 'vue'
import { UserPlus, Trash2 } from '@lucide/vue'

const props = defineProps({
  items: { type: Array, default: () => [] },
  editable: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
  toiThieu: { type: Number, default: null },
})
const emit = defineEmits(['add', 'remove'])

const form = ref({ hoTen: '', email: '', coQuan: '' })
const formError = ref('')
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

function submit() {
  const hoTen = form.value.hoTen.trim()
  const email = form.value.email.trim()
  if (!hoTen) { formError.value = 'Vui lòng nhập họ tên người phản biện.'; return }
  if (email && !EMAIL_RE.test(email)) { formError.value = 'Email không hợp lệ.'; return }
  formError.value = ''
  emit('add', { hoTen, email: email || undefined, coQuan: form.value.coQuan.trim() || undefined }, () => {
    form.value = { hoTen: '', email: '', coQuan: '' }
  })
}
</script>

<template>
  <div class="pb-panel">
    <p v-if="toiThieu != null" class="pb-hint">
      Cần tối thiểu <strong>{{ toiThieu }}</strong> người phản biện đề xuất (hiện có {{ items.length }}).
    </p>

    <ul v-if="items.length" class="pb-list">
      <li v-for="pb in items" :key="pb.id" class="pb-item">
        <div class="pb-main">
          <div class="pb-name">{{ pb.hoTen }}</div>
          <div class="pb-meta">
            {{ [pb.coQuan, pb.email].filter(Boolean).join(' · ') || 'Chưa có thông tin liên hệ' }}
          </div>
        </div>
        <button
          v-if="editable"
          type="button"
          class="btn btn-ghost btn-sm pb-remove"
          :disabled="busy"
          :aria-label="`Xoá ${pb.hoTen}`"
          @click="emit('remove', pb)"
        >
          <Trash2 :size="14" /> Xoá
        </button>
      </li>
    </ul>
    <p v-else class="pb-empty">Chưa có người phản biện đề xuất.</p>

    <form v-if="editable" class="pb-form" @submit.prevent="submit">
      <div class="pb-fields">
        <label class="form-group">
          <span class="form-label">Họ tên <span class="req">*</span></span>
          <input v-model="form.hoTen" class="form-input" maxlength="150" placeholder="TS. Nguyễn Văn A" />
        </label>
        <label class="form-group">
          <span class="form-label">Cơ quan</span>
          <input v-model="form.coQuan" class="form-input" maxlength="255" placeholder="Trường / viện" />
        </label>
        <label class="form-group">
          <span class="form-label">Email</span>
          <input v-model="form.email" class="form-input" type="email" maxlength="150" placeholder="email@example.edu.vn" />
        </label>
      </div>
      <div v-if="formError" class="pb-error" role="alert">{{ formError }}</div>
      <div class="pb-actions">
        <button type="submit" class="btn btn-secondary btn-sm flex items-center gap-2" :disabled="busy">
          <span v-if="busy" class="spinner" style="width:12px;height:12px;border-width:2px"></span>
          <UserPlus v-else :size="14" /> Thêm người phản biện
        </button>
      </div>
    </form>
  </div>
</template>

<style scoped>
.pb-panel { display: flex; flex-direction: column; gap: var(--space-3); }
.pb-hint, .pb-empty { font: var(--text-sm); color: var(--color-text-muted); margin: 0; }
.pb-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--space-2); }
.pb-item {
  display: flex; align-items: center; justify-content: space-between; gap: var(--space-3);
  padding: var(--space-3); border: 1px solid var(--color-border); border-radius: var(--radius-md);
}
.pb-main { min-width: 0; }
.pb-name { font: var(--text-body); font-weight: 600; color: var(--color-text-primary); }
.pb-meta { font: var(--text-caption); color: var(--color-text-muted); margin-top: 2px; }
.pb-remove { color: var(--color-danger); }
.pb-form {
  display: flex; flex-direction: column; gap: var(--space-3);
  padding: var(--space-4); border: 1px dashed var(--color-border); border-radius: var(--radius-lg);
}
.pb-fields { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: var(--space-3); }
.pb-error { font: var(--text-sm); color: var(--color-danger); }
.pb-actions { display: flex; justify-content: flex-end; }
.req { color: var(--color-danger); }
@media (max-width: 768px) { .pb-fields { grid-template-columns: 1fr; } }
</style>
