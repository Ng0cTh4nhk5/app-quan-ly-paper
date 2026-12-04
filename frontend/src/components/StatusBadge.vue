<script setup>
import { computed } from 'vue'
import { statusLabel, statusBadgeClass } from '@/utils/statusConfig'

const props = defineProps({
  status: { type: String, required: true },
})

const label = computed(() => statusLabel(props.status))
const cls = computed(() => statusBadgeClass(props.status))
</script>

<template>
  <span :class="['badge', cls]">
    <span class="badge-dot" aria-hidden="true"></span>
    {{ label }}
  </span>
</template>

<style scoped>
.badge-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
  background: currentColor;
}
</style>
