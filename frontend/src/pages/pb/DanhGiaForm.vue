<script setup>
/**
 * F-PB-01 xem hồ sơ + F-PB-02 nộp kết quả phản biện (CHAP_NHAN | CAN_SUA | TU_CHOI + nhận xét).
 * Đã nộp hoặc hết quyền → hiển thị kết quả của chính mình ở chế độ chỉ xem.
 */
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { usePBStore } from '@/stores/pb.store'
import { useAuthStore } from '@/stores/auth.store'
import { useToast } from '@/composables/useToast'
import TaiLieuList from '@/components/detai/TaiLieuList.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import { apiErrorMessage } from '@/utils/apiError'
import { validatePbKetQua } from '@/utils/formRules'
import { formatDate, statusLabel } from '@/utils/statusConfig'
import { AlertCircle, CheckCircle, Edit2, Send, XCircle } from '@lucide/vue'

const route = useRoute()
const router = useRouter()
const store = usePBStore()
const auth = useAuthStore()
const toast = useToast()
const { chiTiet: dt, canActions, loading, submitting, error } = storeToRefs(store)

const KET_QUA_OPTS = [
  { v: 'CHAP_NHAN', l: 'Chấp nhận', icon: CheckCircle },
  { v: 'CAN_SUA', l: 'Cần sửa', icon: Edit2 },
  { v: 'TU_CHOI', l: 'Từ chối', icon: XCircle },
]
const KET_QUA_LABEL = { CHUA_NOP: 'Chưa nộp', CHAP_NHAN: 'Chấp nhận', CAN_SUA: 'Cần sửa', TU_CHOI: 'Từ chối' }

const form = ref({ ketQua: '', nhanXet: '' })
const formError = ref('')

const ketQuaCuaToi = computed(() => (dt.value?.toPhanBien ?? []).find(m => String(m.id) === String(auth.user?.id)))
const taiLieuThuyetMinh = computed(() => dt.value?.taiLieu ?? [])

onMounted(() => store.layChiTiet(route.params.id).catch(() => {}))

async function submit() {
  formError.value = validatePbKetQua(form.value)
  if (formError.value) return
  try {
    await store.nopKetQua(route.params.id, form.value)
    toast.success('Kết quả phản biện đã được nộp thành công.')
    router.push('/pb/de-tai')
  } catch (e) {
    formError.value = apiErrorMessage(e, 'Nộp kết quả phản biện thất bại.')
  }
}
</script>

<template>
  <div class="page-container">
    <button class="btn btn-ghost btn-sm mb-4" @click="router.push('/pb/de-tai')">← Quay lại danh sách</button>

    <div class="page-header">
      <div class="page-header-left">
        <h1 class="page-title">Phản biện đề tài</h1>
        <p class="page-subtitle">Xem hồ sơ và gửi kết quả đánh giá chuyên môn cho P.NCKH</p>
      </div>
    </div>

    <div v-if="loading && !dt" class="skeleton" style="height:220px"></div>

    <div v-else-if="error" class="alert alert-danger">
      <AlertCircle :size="18" /> {{ error }}
    </div>

    <div v-else-if="dt" class="pb-layout">
      <section class="detail-card">
        <h3 class="detail-card-title">Thông tin đề tài</h3>
        <p class="pb-name">{{ dt.tenDeTai }}</p>
        <dl class="info-list mt-3">
          <dt>Mã số</dt><dd class="mono">{{ dt.maSo }}</dd>
          <dt>Trạng thái</dt><dd><StatusBadge :status="dt.trangThai" /></dd>
          <dt>Chủ nhiệm</dt><dd>{{ dt.giangVien?.hoTen ?? dt.chuNhiem ?? '—' }}</dd>
          <dt>Lĩnh vực</dt><dd>{{ dt.linhVuc || '—' }}</dd>
          <dt>Kỳ NCKH</dt><dd>{{ dt.kyNckh || '—' }}</dd>
          <dt>Hạn nộp</dt><dd>{{ formatDate(dt.deadlineNopPhanBien) }}</dd>
        </dl>
        <div v-if="dt.moTa" class="mt-4">
          <p class="form-label">Mô tả đề tài</p>
          <p class="detail-desc">{{ dt.moTa }}</p>
        </div>
        <div class="mt-4">
          <p class="form-label">Hồ sơ / tài liệu</p>
          <TaiLieuList :items="taiLieuThuyetMinh" />
        </div>
      </section>

      <section class="form-card">
        <form v-if="canActions.nopKetQuaPB" @submit.prevent="submit">
          <div class="form-group">
            <span class="form-label">Kết quả phản biện <span class="required">*</span></span>
            <div class="ket-qua-group" role="radiogroup" aria-label="Kết quả phản biện">
              <label
                v-for="opt in KET_QUA_OPTS"
                :key="opt.v"
                class="ket-qua-option"
                :class="{ active: form.ketQua === opt.v }"
              >
                <input v-model="form.ketQua" type="radio" name="ketQua" :value="opt.v" class="sr-only" />
                <component :is="opt.icon" :size="16" />
                <span>{{ opt.l }}</span>
              </label>
            </div>
          </div>

          <div class="form-group">
            <label class="form-label" for="pb-nhan-xet">Nhận xét chi tiết <span class="required">*</span></label>
            <textarea
              id="pb-nhan-xet"
              v-model="form.nhanXet"
              class="form-textarea"
              rows="8"
              maxlength="5000"
              placeholder="Nhận xét về tính khả thi, điểm mạnh, điểm yếu và kiến nghị chuyên môn..."
            ></textarea>
          </div>

          <div v-if="formError" class="alert alert-danger" role="alert">{{ formError }}</div>

          <div class="form-actions">
            <button type="button" class="btn btn-secondary" :disabled="submitting" @click="router.push('/pb/de-tai')">Huỷ</button>
            <button type="submit" class="btn btn-primary" :disabled="submitting">
              <Send :size="16" />
              {{ submitting ? 'Đang nộp...' : 'Nộp kết quả' }}
            </button>
          </div>
        </form>

        <div v-else>
          <h3 class="detail-card-title">Kết quả của bạn</h3>
          <template v-if="ketQuaCuaToi && ketQuaCuaToi.ketQua !== 'CHUA_NOP'">
            <p><strong>{{ KET_QUA_LABEL[ketQuaCuaToi.ketQua] ?? ketQuaCuaToi.ketQua }}</strong></p>
            <p class="detail-desc">{{ ketQuaCuaToi.nhanXet }}</p>
          </template>
          <div v-else class="alert alert-info">
            Không thể nộp kết quả: đề tài đang ở trạng thái "{{ statusLabel(dt.trangThai) }}"
            hoặc đã quá hạn nộp phản biện.
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.pb-layout {
  display: grid;
  grid-template-columns: minmax(280px, 380px) 1fr;
  gap: var(--space-6);
  align-items: start;
}
.detail-card,
.form-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
}
.detail-card-title { font: var(--text-h4); color: var(--color-text-primary); margin-bottom: var(--space-3); }
.pb-name { font: var(--text-h3); color: var(--color-text-primary); line-height: 1.4; overflow-wrap: anywhere; }
.info-list { display: grid; grid-template-columns: auto 1fr; row-gap: var(--space-2); column-gap: var(--space-3); }
.info-list dt { font: var(--text-sm); color: var(--color-text-muted); }
.info-list dd { margin: 0; color: var(--color-text-secondary); }
.detail-desc { font: var(--text-sm); color: var(--color-text-secondary); line-height: 1.6; white-space: pre-wrap; }
.ket-qua-group { display: flex; gap: var(--space-2); flex-wrap: wrap; }
.ket-qua-option {
  flex: 1;
  min-width: 104px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  border-radius: var(--radius-md);
  border: 1px solid var(--color-border);
  cursor: pointer;
  font: var(--text-sm);
  transition: all var(--transition-fast);
}
.ket-qua-option:focus-within { outline: 2px solid var(--color-accent); outline-offset: 2px; }
.ket-qua-option.active {
  border-color: var(--color-accent);
  background: color-mix(in srgb, var(--color-accent) 10%, transparent);
  color: var(--color-accent);
  font-weight: 600;
}
.sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-3);
  padding-top: var(--space-5);
  border-top: 1px solid var(--color-border);
  margin-top: var(--space-5);
}
@media (max-width: 768px) {
  .pb-layout { grid-template-columns: 1fr; }
}
</style>
