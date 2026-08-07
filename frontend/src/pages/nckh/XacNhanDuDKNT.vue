<script setup>
/**
 * XacNhanDuDKNT.vue - NCKH xac nhan de tai du dieu kien nghiem thu.
 * Hien thi danh sach de tai DANG_THUC_HIEN da nop bao cao, cho xac nhan.
 * Su dung ConfirmEligiblePanel component.
 */
import { ref, onMounted } from "vue";
import api from "@/api/axios";
import { BookCheck, Inbox, RefreshCw } from "lucide-vue-next";
import ConfirmEligiblePanel from "@/components/detai/ConfirmEligiblePanel.vue";
import { useToast } from "@/composables/useToast";

const list    = ref([]);
const loading = ref(false);
const error   = ref(null);
const toast   = useToast();

onMounted(() => fetchList());

async function fetchList() {
  loading.value = true;
  error.value = null;
  try {
    // Lay de tai DANG_THUC_HIEN co bao_cao_da_nop = true
    const res = await api.get("/topics", {
      params: { status: "DANG_THUC_HIEN", baoCaoDaNop: true },
    });
    list.value = Array.isArray(res.data) ? res.data : res.data?.content ?? [];
  } catch (e) {
    error.value = e.response?.data?.message ?? "Khong the tai danh sach.";
  } finally {
    loading.value = false;
  }
}

function onConfirmed(topic) {
  list.value = list.value.filter(t => t.id !== topic.id);
  toast.show("success", "Da xac nhan du dieu kien nghiem thu.");
}

function onSupplementRequested() {
  toast.show("info", "Da gui yeu cau bo sung toi GV.");
}
</script>

<template>
  <div class="page">
    <header class="page-header">
      <BookCheck :size="24" style="stroke-width:1.75; color: var(--color-accent)" />
      <div>
        <h1 class="page-title">Xac nhan Du DK Nghiem thu</h1>
        <p class="page-sub">Xem xet bao cao va xac nhan de tai du dieu kien nghiem thu</p>
      </div>
      <button class="btn-refresh" :disabled="loading" @click="fetchList">
        <RefreshCw :size="16" style="stroke-width:1.75" :class="{ spinning: loading }" />
      </button>
    </header>

    <div v-if="error" class="error-banner">{{ error }}</div>

    <div v-if="loading" class="skeleton-list">
      <div v-for="i in 3" :key="i" class="skeleton-row" />
    </div>

    <div v-else-if="!list.length" class="empty-state">
      <Inbox :size="32" style="color: var(--color-text-muted)" />
      <p class="empty-title">Khong co de tai nao cho xac nhan</p>
      <p class="empty-sub">Khi GV nop bao cao ket qua, de tai se xuat hien o day.</p>
    </div>

    <div v-else class="topic-list">
      <ConfirmEligiblePanel
        v-for="topic in list"
        :key="topic.id"
        :topic="topic"
        @confirmed="onConfirmed(topic)"
        @supplement-requested="onSupplementRequested"
      />
    </div>
  </div>
</template>

<style scoped>
.page {
  max-width: var(--content-max-width);
  margin: 0 auto;
  padding: var(--sp-8) var(--sp-6);
  display: flex; flex-direction: column; gap: var(--sp-6);
}
.page-header {
  display: flex; align-items: center; gap: var(--sp-3);
}
.page-title { font: var(--text-h1); color: var(--color-text-primary); margin: 0; flex: 1; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }

.btn-refresh {
  background: transparent; border: 1px solid var(--color-border);
  border-radius: var(--radius-md); padding: var(--sp-2);
  color: var(--color-text-muted); cursor: pointer;
  display: flex; align-items: center;
  transition: color var(--transition-fast), background var(--transition-fast);
  min-height: 36px; min-width: 36px;
}
.btn-refresh:hover { background: var(--color-surface-alt); color: var(--color-text-primary); }
.btn-refresh:disabled { opacity: 0.5; cursor: not-allowed; }

.spinning { animation: spin 0.8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

.error-banner {
  padding: var(--sp-3); background: var(--color-error-bg);
  border: 1px solid var(--color-error-border); border-radius: var(--radius-md);
  color: var(--color-error-text); font: var(--text-body);
}

.skeleton-list { display: flex; flex-direction: column; gap: var(--sp-3); }
.skeleton-row {
  height: 100px; border-radius: var(--radius-lg);
  background: linear-gradient(90deg, var(--color-border) 25%, var(--color-surface-alt) 50%, var(--color-border) 75%);
  background-size: 200% 100%; animation: shimmer 1.4s infinite;
}
@keyframes shimmer { to { background-position: -200% 0; } }

.empty-state {
  display: flex; flex-direction: column; align-items: center;
  gap: var(--sp-2); padding: var(--sp-16) var(--sp-6); text-align: center;
}
.empty-title { font: var(--text-h3); color: var(--color-text-primary); margin: 0; }
.empty-sub { font: var(--text-body); color: var(--color-text-muted); margin: 0; }

.topic-list { display: flex; flex-direction: column; gap: var(--sp-4); }
</style>
