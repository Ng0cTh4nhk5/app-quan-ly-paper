<script setup>
/** XacNhanDuDKNT.vue — NCKH xác nhận đề tài đủ điều kiện nghiệm thu */
import { ref } from 'vue'
import { BookCheck } from 'lucide-vue-next'
</script>

<template>
  <div class="page">
    <header class="page-header">
      <BookCheck :size="24" style="stroke-width:1.75; color: var(--color-accent)" />
      <div>
        <h1 class="page-title">Xác nhận Đủ ĐK Nghiệm thu</h1>
        <p class="page-sub">Xem xét báo cáo và xác nhận đề tài đủ điều kiện nghiệm thu</p>
      </div>
    </header>
    <div class="placeholder-box">
      <p>🚧 Tính năng đang được phát triển (Sprint N+1 — 1C)</p>
      <p class="muted">Sẽ hiển thị danh sách đề tài đã nộp báo cáo, chờ xác nhận đủ điều kiện nghiệm thu.</p>
    </div>
  </div>
</template>

<style scoped>
.page { max-width: var(--content-max-width); margin: 0 auto; padding: var(--sp-8) var(--sp-6); display: flex; flex-direction: column; gap: var(--sp-6); }
.page-header { display: flex; align-items: center; gap: var(--sp-3); }
.page-title { font: var(--text-h1); color: var(--color-text-primary); margin: 0; }
.page-sub { font: var(--text-body); color: var(--color-text-secondary); margin: 2px 0 0; }
.placeholder-box { padding: var(--sp-8); border: 1px dashed var(--color-border); border-radius: var(--radius-lg); text-align: center; color: var(--color-text-muted); }
.muted { font: var(--text-body); color: var(--color-text-muted); margin-top: var(--sp-2); }
</style>
