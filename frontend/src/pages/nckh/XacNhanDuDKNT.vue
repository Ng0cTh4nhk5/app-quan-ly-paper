<script setup>
/**
 * F-NK-14 — Danh sách đề tài đang thực hiện đã nộp báo cáo kết quả, chờ Phòng NCKH xác nhận
 * đủ điều kiện nghiệm thu. GET /de-tai?trangThai=DANG_THUC_HIEN&baoCaoDaNop=true
 */
import { ref, onMounted } from 'vue'
import api from '@/api/axios'
import { BookCheck, RefreshCw } from '@lucide/vue'
import ConfirmEligiblePanel from '@/components/detai/ConfirmEligiblePanel.vue'
import EmptyState from '@/components/EmptyState.vue'
import PageNav from '@/components/PageNav.vue'
import { useToast } from '@/composables/useToast'
import { apiErrorMessage, toPage } from '@/utils/apiError'

const PAGE_SIZE = 20
const list = ref([])
const trang = ref({ page: 0, totalPages: 1, totalElements: 0 })
const loading = ref(false)
const error = ref(null)
const toast = useToast()

onMounted(() => fetchList(0))

async function fetchList(page = trang.value.page) {
  loading.value = true
  error.value = null
  try {
    const res = await api.get('/de-tai', {
      params: { trangThai: 'DANG_THUC_HIEN', baoCaoDaNop: true, page, size: PAGE_SIZE },
    })
    const p = toPage(res.data)
    list.value = p.content
    trang.value = { page: p.page, totalPages: p.totalPages, totalElements: p.totalElements }
  } catch (e) {
    error.value = apiErrorMessage(e, 'Không thể tải danh sách đề tài chờ xác nhận.')
  } finally {
    loading.value = false
  }
}

function onConfirmed() {
  toast.success('Đã xác nhận đủ điều kiện nghiệm thu. Đề tài chuyển sang Chờ nghiệm thu.')
  fetchList()
}

function onSupplementRequested() {
  toast.info('Đã gửi yêu cầu bổ sung hồ sơ nghiệm thu tới giảng viên.')
  fetchList()
}
</script>

<template>
  <div>
    <div class="page-header mb-4">
      <div class="page-header-left">
        <h1 class="page-title flex items-center gap-2"><BookCheck :size="24" /> Xác nhận đủ điều kiện nghiệm thu</h1>
        <p class="page-subtitle">Đề tài đang thực hiện đã nộp báo cáo kết quả — {{ trang.totalElements }} đề tài.</p>
      </div>
      <button class="btn btn-secondary btn-sm flex items-center gap-2" :disabled="loading" @click="fetchList()">
        <RefreshCw :size="16" /> Tải lại
      </button>
    </div>

    <div v-if="error" class="alert alert-danger mb-4" role="alert">{{ error }}</div>

    <div v-if="loading && !list.length" class="flex flex-col gap-3">
      <div v-for="i in 3" :key="i" class="skeleton" style="height: 120px; border-radius: 8px" />
    </div>

    <EmptyState
      v-else-if="!list.length && !error"
      :icon="BookCheck"
      title="Không có đề tài nào chờ xác nhận"
      message="Khi giảng viên nộp báo cáo kết quả, đề tài sẽ xuất hiện ở đây."
    />

    <div v-else class="flex flex-col gap-3">
      <div v-for="topic in list" :key="topic.id" class="card">
        <div class="card-body">
          <ConfirmEligiblePanel
            :topic="topic"
            @confirmed="onConfirmed"
            @supplement-requested="onSupplementRequested"
          />
        </div>
      </div>
      <PageNav :page="trang.page" :total-pages="trang.totalPages" :disabled="loading" @change="fetchList" />
    </div>
  </div>
</template>
