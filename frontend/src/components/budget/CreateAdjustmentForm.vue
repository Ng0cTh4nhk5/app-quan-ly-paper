<script setup>
/**
 * CreateAdjustmentForm.vue — GV tạo yêu cầu điều chỉnh dự toán (1E).
 * - Nhập danh sách khoản mục (itemName, oldAmount, newAmount)
 * - Hiển thị diff realtime (Δ = new - old)
 * - Optimistic Lock: gửi kèm basedOnVersion từ parent
 */
import { ref, computed } from 'vue'
import { Plus, Trash2, SlidersHorizontal } from '@lucide/vue'
import { formatVND } from '@/utils/statusConfig'
import { useBudgetStore } from '@/stores/budget.store'

const props = defineProps({
  topicId:        { type: [Number, String], required: true },
  basedOnVersion: { type: Number, default: 0 },
})
const emit = defineEmits(['success', 'cancel'])

const store = useBudgetStore()

const reason = ref('')
const items  = ref([{ itemName: '', oldAmount: '', newAmount: '' }])
const error  = ref(null)

function addItem() {
  items.value.push({ itemName: '', oldAmount: '', newAmount: '' })
}
function removeItem(idx) {
  if (items.value.length > 1) items.value.splice(idx, 1)
}

const totalDelta = computed(() =>
  items.value.reduce((sum, it) => {
    const o = parseFloat(it.oldAmount) || 0
    const n = parseFloat(it.newAmount) || 0
    return sum + (n - o)
  }, 0)
)

function validate() {
  if (!reason.value.trim()) return 'Vui lòng nhập lý do điều chỉnh.'
  for (const it of items.value) {
    const o = parseFloat(it.oldAmount)
    const n = parseFloat(it.newAmount)
    if (!it.itemName.trim() || Number.isNaN(o) || Number.isNaN(n)) {
      return 'Mỗi dòng cần tên khoản chi, số tiền cũ và số tiền mới.'
    }
    if (o < 0 || n < 0) return 'Số tiền không được âm.'
  }
  if (items.value.every(it => parseFloat(it.oldAmount) === parseFloat(it.newAmount))) {
    return 'Vui lòng thay đổi ít nhất một khoản chi.'
  }
  return ''
}

async function submit() {
  error.value = validate()
  if (error.value) return
  const payload = {
    basedOnVersion: props.basedOnVersion,
    reason: reason.value.trim(),
    items: items.value.map(it => ({
      itemName:  it.itemName.trim(),
      oldAmount: parseFloat(it.oldAmount),
      newAmount: parseFloat(it.newAmount),
    })),
  }
  const result = await store.taoDeNghi(props.topicId, payload)
  if (result.ok) {
    emit('success', result.data)
  } else {
    error.value = result.message
  }
}
</script>

<template>
  <div class="caf-form">
    <div class="caf-header">
      <SlidersHorizontal :size="18" style="stroke-width:1.75; color: var(--color-accent)" />
      <span class="caf-title">Tạo yêu cầu điều chỉnh dự toán</span>
    </div>

    <div class="caf-field">
      <label class="caf-label">Lý do điều chỉnh <span class="required">*</span></label>
      <textarea v-model="reason" class="caf-textarea" rows="2" placeholder="Mô tả lý do cần điều chỉnh..." />
    </div>

    <div class="caf-items-header">
      <span class="caf-label">Danh sách khoản mục điều chỉnh</span>
      <button class="btn btn-ghost btn-sm flex items-center gap-1" @click="addItem">
        <Plus :size="14" style="stroke-width:2" /> Thêm khoản mục
      </button>
    </div>

    <div class="caf-table-wrap">
      <table class="caf-table">
        <thead>
          <tr>
            <th>Khoản mục</th>
            <th class="mono">Số cũ (đ)</th>
            <th class="mono">Số mới (đ)</th>
            <th class="mono">Chênh lệch</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(it, idx) in items" :key="idx">
            <td>
              <input v-model="it.itemName" class="caf-input" placeholder="Tên khoản mục" />
            </td>
            <td>
              <input v-model="it.oldAmount" type="number" class="caf-input mono" placeholder="0" min="0" step="1" />
            </td>
            <td>
              <input v-model="it.newAmount" type="number" class="caf-input mono" placeholder="0" min="0" step="1" />
            </td>
            <td class="mono delta-cell" :class="(parseFloat(it.newAmount)||0) > (parseFloat(it.oldAmount)||0) ? 'up' : (parseFloat(it.newAmount)||0) < (parseFloat(it.oldAmount)||0) ? 'down' : ''">
              {{ formatVND((parseFloat(it.newAmount) || 0) - (parseFloat(it.oldAmount) || 0)) }}
            </td>
            <td>
              <button
                type="button"
                class="btn-icon-danger"
                aria-label="Xoá khoản mục"
                title="Xoá khoản mục"
                :disabled="items.length === 1"
                @click="removeItem(idx)"
              >
                <Trash2 :size="14" style="stroke-width:1.75" />
              </button>
            </td>
          </tr>
        </tbody>
        <tfoot>
          <tr class="total-row">
            <td colspan="3" class="total-label">Tổng chênh lệch</td>
            <td class="mono total-delta" :class="totalDelta > 0 ? 'up' : totalDelta < 0 ? 'down' : ''">
              {{ totalDelta >= 0 ? '+' : '' }}{{ formatVND(totalDelta) }}
            </td>
            <td></td>
          </tr>
        </tfoot>
      </table>
    </div>

    <div v-if="error" class="caf-error">{{ error }}</div>

    <div class="caf-actions">
      <button class="btn btn-ghost btn-sm" @click="emit('cancel')">Hủy</button>
      <button
        class="btn btn-primary flex items-center gap-2"
        :disabled="store.actionLoading.create"
        @click="submit"
      >
        <span v-if="store.actionLoading.create" class="spinner" style="width:14px;height:14px;border-width:2px" />
        <SlidersHorizontal v-else :size="16" style="stroke-width:1.75" />
        {{ store.actionLoading.create ? 'Đang gửi...' : 'Gửi yêu cầu điều chỉnh' }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.caf-form { display: flex; flex-direction: column; gap: var(--space-4); }
.caf-header { display: flex; align-items: center; gap: var(--space-2); }
.caf-title { font: var(--text-body); font-weight: 600; color: var(--color-text-primary); }
.caf-field { display: flex; flex-direction: column; gap: var(--space-1); }
.caf-label { font: var(--text-sm); font-weight: 500; color: var(--color-text-secondary); }
.caf-textarea {
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  padding: var(--space-2) var(--space-3); font: var(--text-body);
  background: var(--color-surface); resize: vertical;
}
.caf-textarea:focus { outline: none; border-color: var(--color-accent); box-shadow: 0 0 0 2px var(--color-accent-focus-ring); }
.caf-items-header { display: flex; align-items: center; justify-content: space-between; }
.caf-table-wrap { overflow-x: auto; border-radius: var(--radius-md); border: 1px solid var(--color-border); }
.caf-table { width: 100%; border-collapse: collapse; font: var(--text-sm); }
.caf-table th {
  padding: var(--space-2) var(--space-3); background: var(--color-surface-alt);
  font-size: 11px; font-weight: 600; color: var(--color-text-muted);
  text-align: left; border-bottom: 1px solid var(--color-border);
}
.caf-table td { padding: var(--space-2) var(--space-2); border-bottom: 1px solid var(--color-border); vertical-align: middle; }
.caf-table tfoot td { border-bottom: none; border-top: 2px solid var(--color-border); }
.caf-input {
  width: 100%; border: 1px solid var(--color-border); border-radius: var(--radius-sm);
  padding: var(--space-1) var(--space-2); font: var(--text-body);
  background: var(--color-surface);
}
.caf-input:focus { outline: none; border-color: var(--color-accent); }
.caf-input.mono { font-family: var(--font-mono); text-align: right; }
.delta-cell, .total-delta { text-align: right; font-family: var(--font-mono); font-size: 13px; }
.up   { color: var(--color-success-text, #15803d); }
.down { color: var(--color-error-text, #dc2626); }
.total-label { font-weight: 600; color: var(--color-text-primary); text-align: right; }
.total-row { background: var(--color-surface-alt); }
.btn-icon-danger {
  background: none; border: none; cursor: pointer; padding: var(--space-1);
  color: var(--color-error-text, #dc2626); border-radius: var(--radius-sm);
  display: flex; align-items: center;
}
.btn-icon-danger:disabled { opacity: 0.3; cursor: not-allowed; }
.btn-icon-danger:not(:disabled):hover { background: var(--color-error-bg, #fef2f2); }
.caf-error { font: var(--text-sm); color: var(--color-error-text); }
.caf-label .required { color: var(--color-error-text); }
.caf-actions { display: flex; justify-content: flex-end; gap: var(--space-2); }
.mono { font-family: var(--font-mono); }
</style>
