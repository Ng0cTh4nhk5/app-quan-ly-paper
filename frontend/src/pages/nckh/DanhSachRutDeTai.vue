<script setup>
/**
 * F-NK-15 — P.NCKH xử lý yêu cầu rút đề tài: GET /withdraw-requests?status=PENDING (kèm đề tài).
 * Chấp thuận → Đã rút (hoặc Chờ hoàn trả tạm ứng nếu đã giải ngân — E10); từ chối bắt buộc lý do (BR-14).
 */
import { ref, onMounted } from 'vue'
import api from '@/api/axios'
import { useToast } from '@/composables/useToast'
import { useConfirm } from '@/composables/useConfirm'
import { apiErrorMessage } from '@/utils/apiError'
import { validateLyDo } from '@/utils/formRules'
import { formatDateTime } from '@/utils/statusConfig'
import StatusBadge from '@/components/StatusBadge.vue'
import { Undo2, CheckCircle, XCircle, Inbox } from '@lucide/vue'

const toast = useToast()
const { confirm } = useConfirm()
const list = ref([])
const loading = ref(false)
const selected = ref(null)
const feedback = ref('')
const actionLoading = ref(false)
const error = ref('')
const formError = ref('')

onMounted(load)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await api.get('/withdraw-requests', { params: { status: 'PENDING' } })
    list.value = Array.isArray(res.data) ? res.data : []
  } catch (e) {
    list.value = []
    error.value = apiErrorMessage(e, 'Không thể tải danh sách yêu cầu rút đề tài.')
  } finally {
    loading.value = false
  }
}

function chon(req) {
  selected.value = selected.value?.id === req.id ? null : req
  feedback.value = ''
  formError.value = ''
}

async function doProcess(req, approved) {
  formError.value = approved ? '' : validateLyDo(feedback.value, 'Lý do từ chối')
  if (formError.value) return
  if (approved && !(await confirm({
    title: 'Chấp thuận rút đề tài',
    message: `Chấp thuận cho rút đề tài ${req.deTai?.maSo ?? `#${req.topicId}`}? Hành động này không thể hoàn tác.`,
    confirmLabel: 'Chấp thuận rút',
    danger: true,
  }))) return
  actionLoading.value = true
  try {
    await api.patch(`/withdraw-requests/${req.id}/review`, {
      approved,
      feedback: feedback.value.trim() || undefined,
    })
    list.value = list.value.filter(r => r.id !== req.id)
    selected.value = null
    feedback.value = ''
    toast.success(approved ? 'Đã chấp thuận rút đề tài.' : 'Đã từ chối yêu cầu rút đề tài.')
  } catch (e) {
    formError.value = apiErrorMessage(e, 'Xử lý yêu cầu rút đề tài thất bại.')
  } finally {
    actionLoading.value = false
  }
}
</script>

<template>
  <div class="page">
    <header class="page-header">
      <div class="header-left">
        <Undo2 :size="24" class="text-danger" />
        <div>
          <h1 class="page-title">Yêu cầu rút đề tài</h1>
          <p class="page-sub">Chấp thuận hoặc từ chối yêu cầu rút đề tài của giảng viên</p>
        </div>
      </div>
      <span class="badge badge-danger">{{ list.length }} chờ duyệt</span>
    </header>

    <div v-if="error" class="alert alert-danger" role="alert">{{ error }}</div>

    <div v-if="loading" class="skeleton-list">
      <div v-for="i in 2" :key="i" class="skeleton-row" />
    </div>
    <div v-else-if="!list.length && !error" class="empty-state">
      <Inbox :size="32" />
      <p>Không có yêu cầu rút nào đang chờ duyệt.</p>
    </div>
    <div v-else class="queue-list">
      <div
        v-for="req in list"
        :key="req.id"
        class="queue-item"
        :class="{ 'queue-item--active': selected?.id === req.id }"
      >
        <button class="queue-item-header" @click="chon(req)">
          <div class="item-left">
            <span class="topic-code">{{ req.deTai?.maSo ?? `Đề tài #${req.topicId}` }}</span>
            <span class="topic-title">{{ req.deTai?.tenDeTai }}</span>
            <span v-if="req.deTai?.chuNhiem" class="item-sub">Chủ nhiệm: {{ req.deTai.chuNhiem }}</span>
          </div>
          <div class="item-right">
            <StatusBadge v-if="req.deTai?.trangThai" :status="req.deTai.trangThai" />
            <span class="date">{{ formatDateTime(req.requestedAt) }}</span>
          </div>
        </button>

        <div v-if="selected?.id === req.id" class="review-box">
          <p class="text-sm"><strong>Lý do rút:</strong> {{ req.reason || '—' }}</p>
          <p class="text-sm text-muted">
            Nếu đề tài đã được giải ngân tạm ứng, khi chấp thuận đề tài chuyển sang "Chờ hoàn trả tạm ứng";
            nếu chưa, đề tài chuyển sang "Đã rút".
          </p>
          <div class="form-group">
            <label class="form-label" :for="'fb-' + req.id">Ghi chú / lý do từ chối</label>
            <textarea
              :id="'fb-' + req.id"
              v-model="feedback"
              class="form-textarea"
              rows="2"
              maxlength="2000"
              placeholder="Bắt buộc khi từ chối..."
            ></textarea>
          </div>
          <div v-if="formError" class="alert alert-danger" role="alert">{{ formError }}</div>
          <div class="confirm-actions">
            <button class="btn btn-danger" :disabled="actionLoading" @click="doProcess(req, true)">
              <CheckCircle :size="16" /> Chấp thuận rút
            </button>
            <button class="btn btn-secondary" :disabled="actionLoading" @click="doProcess(req, false)">
              <XCircle :size="16" /> Từ chối
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.page { max-width: var(--content-max-width); margin: 0 auto; padding: var(--space-8) var(--space-6); display: flex; flex-direction: column; gap: var(--space-6); }
.page-header { display: flex; justify-content: space-between; align-items: flex-start; gap: var(--space-3); flex-wrap: wrap; }
.header-left { display: flex; align-items: center; gap: var(--space-3); }
.page-title { font: var(--text-h1); color: var(--color-text-primary); margin: 0; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }
.text-danger { color: var(--color-error-text); }
.skeleton-list { display: flex; flex-direction: column; gap: var(--space-3); }
.skeleton-row { height: 64px; border-radius: var(--radius-lg); background: linear-gradient(90deg, var(--color-border) 25%, var(--color-surface-alt) 50%, var(--color-border) 75%); background-size: 200% 100%; animation: shimmer 1.4s infinite; }
@keyframes shimmer { to { background-position: -200% 0; } }
.empty-state { display: flex; flex-direction: column; align-items: center; gap: var(--space-3); padding: var(--space-12); text-align: center; color: var(--color-text-muted); }
.queue-list { display: flex; flex-direction: column; gap: var(--space-3); }
.queue-item { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); overflow: hidden; transition: border-color var(--transition-fast); }
.queue-item--active { border-color: var(--color-error-text); }
.queue-item-header { width: 100%; display: flex; justify-content: space-between; align-items: flex-start; padding: var(--space-4); background: transparent; border: none; cursor: pointer; text-align: left; gap: var(--space-3); }
.queue-item-header:hover { background: var(--color-surface-alt); }
.item-left { display: flex; flex-direction: column; gap: 2px; }
.item-right { display: flex; flex-direction: column; align-items: flex-end; gap: var(--space-1); flex-shrink: 0; }
.topic-code { font-family: var(--font-mono); font-size: 11px; color: var(--color-error-text); font-weight: 600; }
.topic-title { font: var(--text-body); color: var(--color-text-primary); font-weight: 500; }
.item-sub { font: var(--text-sm); color: var(--color-text-muted); }
.date { font-family: var(--font-mono); font-size: 11px; color: var(--color-text-muted); }
.review-box { border-top: 1px solid var(--color-border); padding: var(--space-4); background: var(--color-surface-alt); display: flex; flex-direction: column; gap: var(--space-3); }
.review-box p { margin: 0; }
.confirm-actions { display: flex; gap: var(--space-3); }
</style>
