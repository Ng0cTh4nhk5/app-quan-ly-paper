<script setup>
/** Đề tài Phòng NCKH đang xử lý (sơ thẩm → phản biện → hợp đồng). Lọc + phân trang phía server. */
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { useNckhStore } from '@/stores/nckh.store'
import StatusBadge from '@/components/StatusBadge.vue'
import EmptyState from '@/components/EmptyState.vue'
import PageNav from '@/components/PageNav.vue'
import { formatDate } from '@/utils/statusConfig'
import { Settings } from '@lucide/vue'

const store = useNckhStore()
const router = useRouter()
const { danhSach, trang, loading, error } = storeToRefs(store)

const DANG_XU_LY = 'DANG_XEM_XET_BOI_PNCKH,DANG_PHAN_BIEN,CHO_CHINH_SUA_THUYET_MINH,DANG_LAP_HOP_DONG'

onMounted(() => load(0))

function load(page = 0) {
  return store.layDanhSach({ trangThai: DANG_XU_LY, page })
}
</script>

<template>
  <div class="page-container">
    <div class="page-header">
      <div class="page-header-left">
        <h1 class="page-title">Đang xử lý</h1>
        <p class="page-subtitle">Hồ sơ đề tài đang trong quy trình sơ thẩm, phản biện và hợp đồng</p>
      </div>
    </div>

    <div v-if="loading && !danhSach.length" class="skeleton" style="height:200px"></div>

    <div v-else-if="error" class="alert alert-danger">
      {{ error }}
    </div>

    <div v-else-if="!danhSach.length">
      <EmptyState :icon="Settings" title="Không có hồ sơ đang xử lý" />
    </div>

    <div v-else class="table-wrapper">
      <table class="data-table">
        <thead>
          <tr>
            <th>Mã số</th>
            <th>Tên đề tài</th>
            <th>Chủ nhiệm</th>
            <th>Trạng thái</th>
            <th>Cập nhật</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="dt in danhSach" :key="dt.id">
            <td class="mono text-sm">{{ dt.maSo }}</td>
            <td class="topic-name">{{ dt.tenDeTai }}</td>
            <td class="text-muted">{{ dt.chuNhiem || '—' }}</td>
            <td><StatusBadge :status="dt.trangThai" /></td>
            <td class="text-muted text-sm">{{ formatDate(dt.updatedAt) }}</td>
            <td>
              <button class="btn btn-ghost btn-sm" @click="router.push(`/nckh/de-tai/${dt.id}`)">Xem</button>
            </td>
          </tr>
        </tbody>
      </table>
      <PageNav :page="trang.page" :total-pages="trang.totalPages" :disabled="loading" @change="load" />
    </div>
  </div>
</template>

<style scoped>
.topic-name {
  min-width: 220px;
  overflow-wrap: anywhere;
}
</style>
