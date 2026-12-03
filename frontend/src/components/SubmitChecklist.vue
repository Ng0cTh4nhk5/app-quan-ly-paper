<script setup>
/**
 * SubmitChecklist — Điều kiện gửi hồ sơ, sinh động theo Quy định hồ sơ (F-AD-03 BR-01/BR-02).
 *
 * Hai cách dùng:
 *  - `checklist`: object từ GET /de-tai/{id}/ho-so-checklist (HoSoChecklistResponse) — mỗi biểu mẫu
 *    quy định là một dòng, kèm dòng số phản biện đề xuất tối thiểu theo cấu hình kỳ.
 *    Khi `editable`, mỗi dòng có nút tải file; component emit `upload` ({ maBieuMau, tenBieuMau, files }).
 *  - `checks`: mảng tĩnh [{ label, ok }] (tương thích ngược).
 */
import { computed, ref } from 'vue'
import { Check, X, Paperclip, Lock, Download } from '@lucide/vue'
import { useToast } from '@/composables/useToast'
import { downloadFile, blobErrorMessage } from '@/utils/download'

const props = defineProps({
  checks: { type: Array, default: () => [] },
  checklist: { type: Object, default: null },
  editable: { type: Boolean, default: false },
  uploadingMa: { type: String, default: '' },
  loading: { type: Boolean, default: false },
})
const emit = defineEmits(['upload'])
const toast = useToast()
const taiMau = ref(null)

/** UC-002 — tải biểu mẫu gốc (GET /templates/{id}/download, kèm JWT). */
async function taiBieuMau(row) {
  taiMau.value = row.key
  try {
    await downloadFile(`/templates/${row.bieuMauId}/download`, `${row.ma}`)
  } catch (e) {
    toast.error(await blobErrorMessage(e, 'Không thể tải biểu mẫu.'))
  } finally {
    taiMau.value = null
  }
}

const NGUON_LABEL = {
  SNAPSHOT: 'Quy định đã chốt khi nộp',
  CHUONG_TRINH: 'Theo quy định chương trình',
  MAC_DINH: 'Quy định mặc định',
}

const rows = computed(() => {
  if (!props.checklist) {
    return props.checks.map((c, i) => ({ key: `c${i}`, label: c.label, ok: c.ok }))
  }
  const docs = [...(props.checklist.taiLieu ?? [])]
    .sort((a, b) => (a.thuTu ?? 0) - (b.thuTu ?? 0))
    .map(item => ({
      key: `bm-${item.maBieuMau}`,
      label: item.tenBieuMau,
      ma: item.maBieuMau,
      bieuMauId: item.bieuMauId,
      ok: item.ok,
      batBuoc: item.batBuoc,
      nopNhieuFile: item.nopNhieuFile,
      soFile: item.soFileDaNop ?? 0,
      uploadable: true,
    }))
  const min = props.checklist.phanBienDeXuatToiThieu ?? 0
  const so = props.checklist.soPhanBienDeXuat ?? 0
  docs.push({
    key: 'phan-bien',
    label: `Tối thiểu ${min} người phản biện đề xuất (hiện có ${so})`,
    ok: so >= min,
    batBuoc: true,
  })
  return docs
})

const allOk = computed(() =>
  props.checklist ? !!props.checklist.daDuDieuKien : rows.value.every(r => r.ok)
)
const nguonLabel = computed(() => NGUON_LABEL[props.checklist?.nguonQuyDinh] ?? '')
const isSnapshot = computed(() => props.checklist?.nguonQuyDinh === 'SNAPSHOT')

function onFiles(row, event) {
  const files = Array.from(event.target.files ?? [])
  event.target.value = ''
  if (!files.length) return
  emit('upload', { maBieuMau: row.ma, tenBieuMau: row.label, files: row.nopNhieuFile ? files : files.slice(0, 1) })
}
</script>

<template>
  <div class="checklist">
    <div class="checklist-header">
      <div class="checklist-heading">
        <span class="checklist-title">Điều kiện nộp hồ sơ</span>
        <span v-if="checklist" class="checklist-sub">
          <Lock v-if="isSnapshot" :size="12" />
          {{ nguonLabel }}<template v-if="checklist.chuongTrinh"> · {{ checklist.chuongTrinh }}</template>
        </span>
      </div>
      <span :class="['checklist-status', allOk ? 'ok' : 'fail']">
        {{ allOk ? 'Đã đủ điều kiện' : 'Chưa đủ điều kiện' }}
      </span>
    </div>

    <div v-if="loading" class="checklist-loading">
      <div class="skeleton" style="height: 18px; border-radius: 4px"></div>
      <div class="skeleton" style="height: 18px; border-radius: 4px"></div>
    </div>

    <ul v-else class="checklist-list">
      <li v-for="row in rows" :key="row.key" class="checklist-item">
        <span :class="['checklist-icon', row.ok ? 'icon-ok' : 'icon-fail']">
          <Check v-if="row.ok" :size="14" stroke-width="2.5" />
          <X v-else :size="14" stroke-width="2.5" />
        </span>
        <div class="checklist-body">
          <span :class="['checklist-label', { 'label-ok': row.ok, 'label-fail': !row.ok }]">
            {{ row.label }}
          </span>
          <span v-if="row.ma" class="checklist-meta">
            <span class="mono">{{ row.ma }}</span>
            · {{ row.batBuoc ? 'Bắt buộc' : 'Không bắt buộc' }}
            <template v-if="row.nopNhieuFile"> · Nhiều tệp</template>
            · Đã nộp {{ row.soFile }}
          </span>
        </div>
        <button
          v-if="row.bieuMauId"
          type="button"
          class="btn btn-ghost btn-sm checklist-upload"
          :disabled="taiMau === row.key"
          :title="`Tải biểu mẫu ${row.label}`"
          @click="taiBieuMau(row)"
        >
          <Download :size="14" /> Tải mẫu
        </button>
        <label
          v-if="editable && row.uploadable"
          class="btn btn-ghost btn-sm checklist-upload"
          :class="{ disabled: !!uploadingMa }"
        >
          <span v-if="uploadingMa === row.ma" class="spinner" style="width:12px;height:12px;border-width:2px"></span>
          <Paperclip v-else :size="14" />
          {{ row.soFile ? 'Tải thêm' : 'Tải lên' }}
          <input
            type="file"
            accept=".pdf,.docx,.xlsx"
            :multiple="row.nopNhieuFile"
            hidden
            :disabled="!!uploadingMa"
            @change="onFiles(row, $event)"
          />
        </label>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.checklist {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.checklist-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-3) var(--space-4);
  background: var(--color-surface-alt);
  border-bottom: 1px solid var(--color-border);
}

.checklist-heading { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.checklist-title { font: var(--text-h4); color: var(--color-text-primary); }
.checklist-sub {
  display: inline-flex; align-items: center; gap: 4px;
  font: var(--text-caption); color: var(--color-text-muted);
}

.checklist-status {
  font: var(--text-sm);
  font-weight: 600;
  padding: 2px 10px;
  border-radius: 999px;
  white-space: nowrap;
}
.ok   { background: var(--color-success-bg); color: var(--color-success-text); }
.fail { background: var(--color-warning-bg); color: var(--color-warning-text); }

.checklist-loading { display: grid; gap: var(--space-2); padding: var(--space-3) var(--space-4); }

.checklist-list { list-style: none; padding: var(--space-2) 0; margin: 0; }

.checklist-item {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-4);
}

.checklist-icon {
  width: 20px; height: 20px;
  border-radius: 50%;
  display: grid; place-items: center;
  flex-shrink: 0;
  margin-top: 1px;
}
.icon-ok   { background: var(--color-success-bg); color: var(--color-success-text); }
.icon-fail { background: var(--color-warning-bg); color: var(--color-warning-text); }

.checklist-body { display: flex; flex-direction: column; gap: 2px; flex: 1; min-width: 0; }
.checklist-label { font: var(--text-body); }
.label-ok   { color: var(--color-text-primary); }
.label-fail { color: var(--color-text-secondary); }
.checklist-meta { font: var(--text-caption); color: var(--color-text-muted); }

.checklist-upload { display: inline-flex; align-items: center; gap: 6px; flex-shrink: 0; }
.checklist-upload.disabled { opacity: .6; pointer-events: none; }
</style>
