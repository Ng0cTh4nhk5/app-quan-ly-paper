<script setup>
import { nextTick, ref, watch, onBeforeUnmount } from 'vue'
import { useConfirm } from '@/composables/useConfirm'

const { state, accept, cancel } = useConfirm()
const confirmBtn = ref(null)

function onKey(e) {
  if (e.key === 'Escape') cancel()
}

watch(state, async (value) => {
  if (value) {
    window.addEventListener('keydown', onKey)
    await nextTick()
    confirmBtn.value?.focus()
  } else {
    window.removeEventListener('keydown', onKey)
  }
})

onBeforeUnmount(() => window.removeEventListener('keydown', onKey))
</script>

<template>
  <Teleport to="body">
    <div v-if="state" class="dialog-overlay" @click.self="cancel">
      <div class="dialog confirm-dialog" role="alertdialog" aria-modal="true"
           aria-labelledby="confirm-title" aria-describedby="confirm-message">
        <div class="dialog-header">
          <h2 id="confirm-title" class="card-title">{{ state.title }}</h2>
        </div>
        <div class="dialog-body">
          <p id="confirm-message" class="confirm-message">{{ state.message }}</p>
        </div>
        <div class="dialog-footer">
          <button type="button" class="btn btn-secondary" @click="cancel">{{ state.cancelLabel }}</button>
          <button ref="confirmBtn" type="button" class="btn" :class="state.danger ? 'btn-danger' : 'btn-primary'" @click="accept">
            {{ state.confirmLabel }}
          </button>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.confirm-dialog { max-width: 440px; }
.confirm-message { margin: 0; white-space: pre-line; font: var(--text-body); color: var(--color-text-primary); }
</style>
