<script setup>
/** Đề tài của giảng viên — lọc trạng thái + phân trang phía server. */
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { useDetaiStore } from '@/stores/detai.store'
import StatusBadge from '@/components/StatusBadge.vue'
import EmptyState from '@/components/EmptyState.vue'
import PageNav from '@/components/PageNav.vue'
import { STATUS, TERMINAL_TOPIC_STATES, formatVND, formatDate } from '@/utils/statusConfig'
import { Plus, List, LayoutGrid, Calendar, Banknote, AlertTriangle, FileText } from '@lucide/vue'

const store  = useDetaiStore()
const router = useRouter()
const { danhSach, trang, loading, error } = storeToRefs(store)

const filterStatus = ref('')
const viewMode = ref('table') // 'table' | 'card'

// Trạng thái đề tài theo state machine (bỏ mã yêu cầu tạm ứng/gia hạn/hợp đồng dùng chung bảng nhãn)
const TOPIC_STATES = ['DRAFT', 'CHO_PNCKH_XEM_XET', 'DANG_XEM_XET_BOI_PNCKH', 'CHO_BO_SUNG_HO_SO', 'DANG_PHAN_BIEN',
  'CHO_CHINH_SUA_THUYET_MINH', 'DANG_LAP_HOP_DONG', 'DANG_THUC_HIEN', 'CHO_NGHIEM_THU', 'CHO_CHINH_SUA_SAU_NGHIEM_THU',
  'CHO_QUYET_TOAN', 'DANG_QUYET_TOAN', 'CHO_HOAN_TRA_TAM_UNG', ...TERMINAL_TOPIC_STATES]
const STATUS_OPTS = [{ value: '', label: 'Tất cả trạng thái' },
  ...TOPIC_STATES.map(code => ({ value: code, label: STATUS[code].label }))]

function load(page = 0) {
  return store.layDanhSach({ trangThai: filterStatus.value || undefined, page })
}

// Thanh tiến độ ở dạng thẻ — vị trí tương đối trong Luồng 1
const PROGRESS = {
  DRAFT: 5, CHO_PNCKH_XEM_XET: 15, DANG_XEM_XET_BOI_PNCKH: 20, CHO_BO_SUNG_HO_SO: 15, DANG_PHAN_BIEN: 35,
  CHO_CHINH_SUA_THUYET_MINH: 35, DANG_LAP_HOP_DONG: 50, DANG_THUC_HIEN: 65, CHO_NGHIEM_THU: 80,
  CHO_CHINH_SUA_SAU_NGHIEM_THU: 80, CHO_QUYET_TOAN: 90, DANG_QUYET_TOAN: 95, HOAN_TAT: 100,
}
function getProgress(status) {
  return PROGRESS[status] ?? 0
}

function getProgressClass(status) {
  if (['CHO_BO_SUNG_HO_SO', 'CHO_CHINH_SUA_THUYET_MINH'].includes(status)) return 'danger'
  if (['DRAFT', 'CHO_PNCKH_XEM_XET'].includes(status)) return 'warning'
  return ''
}

function syncMobileView() {
  if (window.innerWidth < 768) viewMode.value = 'card'
}

onMounted(() => {
  syncMobileView()
  window.addEventListener('resize', syncMobileView)
  load(0)
})

onUnmounted(() => {
  window.removeEventListener('resize', syncMobileView)
})
</script>

<template>
  <div>
    <!-- Header -->
    <div class="page-header">
      <div class="page-header-left">
        <h1 class="page-title">Đề tài của tôi</h1>
        <p class="page-subtitle">Quản lý toàn bộ đề tài nghiên cứu khoa học</p>
      </div>
      <button class="btn btn-primary btn-icon" @click="router.push('/gv/de-tai/tao-moi')">
        <Plus size="16" /> Đăng ký đề tài
      </button>
    </div>

    <!-- Filter + View toggle bar -->
    <div class="toolbar">
      <div class="toolbar-left">
        <select v-model="filterStatus" class="form-select filter-select" aria-label="Lọc theo trạng thái" @change="load(0)">
          <option v-for="o in STATUS_OPTS" :key="o.value" :value="o.value">{{ o.label }}</option>
        </select>
        <span class="filter-count">{{ trang.totalElements }} đề tài</span>
      </div>
      <div class="view-toggle">
        <button
          class="view-btn flex items-center justify-center" :class="{ active: viewMode === 'table' }"
          @click="viewMode = 'table'" title="Bảng"
        ><List size="18" /></button>
        <button
          class="view-btn flex items-center justify-center" :class="{ active: viewMode === 'card' }"
          @click="viewMode = 'card'" title="Thẻ"
        ><LayoutGrid size="18" /></button>
      </div>
    </div>

    <!-- Loading skeleton -->
    <div v-if="loading && !danhSach.length" class="skeleton-wrap">
      <div v-for="i in 4" :key="i" class="skeleton" style="height: 60px; margin-bottom: 2px"></div>
    </div>

    <!-- Error -->
    <div v-else-if="error" class="alert alert-danger flex items-center gap-2">
      <AlertTriangle size="20" /> {{ error }}
    </div>

    <!-- TABLE VIEW -->
    <div v-else-if="danhSach.length && viewMode === 'table'" class="table-wrapper">
      <table class="data-table">
        <thead>
          <tr>
            <th style="width:130px">Mã số</th>
            <th>Tên đề tài</th>
            <th style="width:150px">Trạng thái</th>
            <th style="width:120px">Kỳ NCKH</th>
            <th style="width:110px">Kinh phí</th>
            <th style="width:100px">Cập nhật</th>
            <th style="width:64px"></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="dt in danhSach" :key="dt.id" class="table-row" @click="router.push(`/gv/de-tai/${dt.id}`)">
            <td><span class="mono">{{ dt.maSo || '—' }}</span></td>
            <td>
              <div class="dt-name">{{ dt.tenDeTai }}</div>
            </td>
            <td><StatusBadge :status="dt.trangThai" /></td>
            <td class="text-muted text-sm">{{ dt.kyNckh || '—' }}</td>
            <td class="mono text-sm">{{ formatVND(dt.kinhPhi) }}</td>
            <td class="text-muted text-sm">{{ formatDate(dt.updatedAt) }}</td>
            <td>
              <button class="btn btn-ghost btn-sm" @click.stop="router.push(`/gv/de-tai/${dt.id}`)">Xem →</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- CARD VIEW -->
    <div v-else-if="danhSach.length && viewMode === 'card'" class="projects-grid">
      <div
        v-for="dt in danhSach" :key="dt.id"
        class="project-card"
        @click="router.push(`/gv/de-tai/${dt.id}`)"
      >
        <div class="project-card-header">
          <StatusBadge :status="dt.trangThai" />
          <span v-if="dt.maSo" class="mono text-sm" style="color: var(--color-text-muted)">{{ dt.maSo }}</span>
        </div>
        <div class="project-card-title">{{ dt.tenDeTai }}</div>
        <div class="project-card-meta">
          <span v-if="dt.kyNckh" class="flex items-center gap-1"><Calendar size="14" /> {{ dt.kyNckh }}</span>
          <span v-if="dt.kinhPhi" class="flex items-center gap-1"><Banknote size="14" /> {{ formatVND(dt.kinhPhi) }}</span>
        </div>
        <!-- Progress -->
        <div class="card-progress">
          <div class="progress-label">
            <span>Tiến độ</span>
            <span>{{ getProgress(dt.trangThai) }}%</span>
          </div>
          <div class="progress-bar">
            <div
              class="progress-fill"
              :class="getProgressClass(dt.trangThai)"
              :style="{ width: getProgress(dt.trangThai) + '%' }"
            ></div>
          </div>
        </div>
        <div class="project-card-footer">
          <span class="text-sm text-muted">Cập nhật {{ formatDate(dt.updatedAt) }}</span>
          <button class="btn btn-ghost btn-sm" @click.stop="router.push(`/gv/de-tai/${dt.id}`)">
            Xem chi tiết →
          </button>
        </div>
      </div>
    </div>

    <!-- Empty state -->
    <div v-else-if="!loading" class="table-wrapper">
      <EmptyState
        :icon="FileText"
        title="Chưa có đề tài nào"
        message="Bắt đầu bằng cách đăng ký đề tài nghiên cứu đầu tiên của bạn."
        action="Đăng ký đề tài"
        @action="router.push('/gv/de-tai/tao-moi')"
      />
    </div>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex; align-items: center; justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}
.toolbar-left { display: flex; align-items: center; gap: var(--space-3); }
.filter-select { width: 220px; }
.filter-count  { font: var(--text-sm); color: var(--color-text-muted); }

.view-toggle { display: flex; border: 1px solid var(--color-border); border-radius: var(--radius-md); overflow: hidden; }
.view-btn {
  padding: var(--space-2) var(--space-3);
  background: var(--color-surface);
  border: none; cursor: pointer;
  font-size: 16px; color: var(--color-text-muted);
  transition: background var(--transition-fast), color var(--transition-fast);
}
.view-btn:hover { background: var(--color-surface-alt); }
.view-btn.active { background: var(--color-primary); color: var(--color-text-inverse); }

.skeleton-wrap { border-radius: var(--radius-lg); overflow: hidden; }

/* Table enhancements */
.table-row { cursor: pointer; }
.dt-name { font: var(--text-h4); color: var(--color-text-primary); }
.dt-linhvuc {
  display: inline-block; margin-top: 2px;
  font: var(--text-caption); color: var(--color-text-muted);
  background: var(--color-surface-alt);
  border: 1px solid var(--color-border);
  border-radius: 4px; padding: 0 6px;
}

/* Card progress */
.card-progress { margin-top: var(--space-3); }
.progress-label {
  display: flex; justify-content: space-between;
  font: var(--text-caption); color: var(--color-text-muted);
  margin-bottom: var(--space-1);
}

/* ── RESPONSIVE ──────────────────────── */
@media (max-width: 768px) {
  .toolbar {
    flex-direction: column;
    align-items: stretch;
    gap: var(--space-2);
  }
  .toolbar-left {
    flex-direction: column;
    align-items: stretch;
    gap: var(--space-2);
  }
  .filter-select { width: 100%; }
  .view-toggle { align-self: flex-end; }
}
</style>
