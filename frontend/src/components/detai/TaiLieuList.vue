<script setup>
/**
 * Danh sách tài liệu của đề tài. Tải file qua axios (kèm JWT) — thẻ <a href> thường bị 401.
 * `tenLoai`: map mã loại tài liệu → tên hiển thị (vd. tên biểu mẫu trong checklist).
 */
import { ref } from 'vue'
import { FileText, Download, Trash2 } from '@lucide/vue'
import { downloadFile, blobErrorMessage } from '@/utils/download'
import { formatDateTime } from '@/utils/statusConfig'
import { useToast } from '@/composables/useToast'

const props = defineProps({
  items: { type: Array, default: () => [] },
  tenLoai: { type: Object, default: () => ({}) },
  canDelete: { type: Boolean, default: false },
  emptyText: { type: String, default: 'Chưa có tài liệu nào được tải lên.' },
})
const emit = defineEmits(['delete'])
const toast = useToast()
const downloading = ref(null)

const LOAI = {
  THUYET_MINH: 'Thuyết minh',
  BAO_CAO: 'Báo cáo kết quả',
  MINH_CHUNG_NT: 'Minh chứng nghiệm thu',
  HOP_DONG: 'Hợp đồng đã ký',
  BIEU_MAU: 'Biểu mẫu',
  KET_QUA_PB: 'Kết quả phản biện',
}

function tenLoaiOf(loai) {
  return props.tenLoai[loai] ?? LOAI[loai] ?? loai
}

async function tai(tl) {
  downloading.value = tl.id
  try {
    await downloadFile(tl.downloadUrl, tl.tenFile)
  } catch (e) {
    toast.add({ severity: 'error', summary: 'Lỗi', detail: await blobErrorMessage(e) })
  } finally {
    downloading.value = null
  }
}
</script>

<template>
  <div v-if="!items.length" class="tl-empty">
    <FileText :size="24" />
    <span>{{ emptyText }}</span>
  </div>
  <ul v-else class="tl-list">
    <li v-for="tl in items" :key="tl.id" class="tl-item">
      <div class="tl-icon"><FileText :size="16" /></div>
      <div class="tl-main">
        <div class="tl-name" :title="tl.tenFile">{{ tl.tenFile }}</div>
        <div class="tl-meta">
          {{ tenLoaiOf(tl.loai) }}<template v-if="tl.phienBan > 1"> · lần {{ tl.phienBan }}</template>
          · {{ formatDateTime(tl.uploadedAt) }}
        </div>
      </div>
      <div class="tl-actions">
        <button type="button" class="btn btn-ghost btn-sm" :disabled="downloading === tl.id" @click="tai(tl)">
          <span v-if="downloading === tl.id" class="spinner" style="width:12px;height:12px;border-width:2px"></span>
          <Download v-else :size="14" /> Tải
        </button>
        <button v-if="canDelete" type="button" class="btn btn-ghost btn-sm tl-delete" @click="emit('delete', tl)">
          <Trash2 :size="14" /> Xoá
        </button>
      </div>
    </li>
  </ul>
</template>

<style scoped>
.tl-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--space-2); }
.tl-item {
  display: flex; align-items: center; gap: var(--space-3);
  padding: var(--space-3); border: 1px solid var(--color-border); border-radius: var(--radius-md);
}
.tl-icon {
  width: 32px; height: 32px; border-radius: var(--radius-md); flex-shrink: 0;
  background: var(--color-accent-light); color: var(--color-accent);
  display: flex; align-items: center; justify-content: center;
}
.tl-main { flex: 1; min-width: 0; }
.tl-name { font: var(--text-body); color: var(--color-text-primary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tl-meta { font: var(--text-caption); color: var(--color-text-muted); margin-top: 2px; }
.tl-actions { display: flex; align-items: center; gap: var(--space-2); }
.tl-delete { color: var(--color-danger); }
.tl-empty {
  display: flex; align-items: center; justify-content: center; gap: var(--space-2);
  min-height: 88px; color: var(--color-text-muted); font: var(--text-body);
}
@media (max-width: 768px) {
  .tl-item { flex-direction: column; align-items: stretch; }
  .tl-actions { justify-content: flex-end; }
}
</style>
