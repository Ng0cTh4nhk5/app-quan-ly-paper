<script setup>
/** Điều hướng trang cho danh sách phân trang của backend (page bắt đầu từ 0). */
defineProps({
  page: { type: Number, required: true },
  totalPages: { type: Number, required: true },
  disabled: { type: Boolean, default: false },
})
const emit = defineEmits(['change'])
</script>

<template>
  <nav v-if="totalPages > 1" class="page-nav" aria-label="Phân trang">
    <button type="button" class="btn btn-ghost btn-sm" :disabled="disabled || page <= 0" @click="emit('change', page - 1)">
      ← Trước
    </button>
    <span class="page-nav-info">Trang {{ page + 1 }} / {{ totalPages }}</span>
    <button type="button" class="btn btn-ghost btn-sm" :disabled="disabled || page >= totalPages - 1" @click="emit('change', page + 1)">
      Sau →
    </button>
  </nav>
</template>

<style scoped>
.page-nav { display: flex; align-items: center; justify-content: center; gap: var(--space-3); padding: var(--space-3) 0; }
.page-nav-info { font: var(--text-sm); color: var(--color-text-muted); }
</style>
