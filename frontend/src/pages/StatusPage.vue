<script setup>
/**
 * Trang trạng thái dùng chung: 404 (đường dẫn không tồn tại) và
 * "vai trò chưa có màn hình" (LANH_DAO, HOI_DONG — sẽ làm ở Stage 3 / Stage 1).
 */
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth.store'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const kind = computed(() => route.meta.statusKind ?? 'not-found')

const ROLE_LABEL = {
  LANH_DAO: 'Lãnh đạo',
  HOI_DONG: 'Hội đồng nghiệm thu',
}

function logout() {
  auth.logout()
  router.push('/login')
}
</script>

<template>
  <div class="status-page">
    <div class="status-card">
      <template v-if="kind === 'coming-soon'">
        <div class="status-code">⏳</div>
        <h1>Chưa có màn hình cho vai trò {{ ROLE_LABEL[auth.role] ?? auth.role }}</h1>
        <p>Tài khoản của bạn hợp lệ, nhưng giao diện cho vai trò này đang được xây dựng.</p>
        <button class="btn btn-secondary mt-6" @click="logout">Đăng xuất</button>
      </template>
      <template v-else>
        <div class="status-code">404</div>
        <h1>Không tìm thấy trang</h1>
        <p>Đường dẫn <code>{{ route.fullPath }}</code> không tồn tại.</p>
        <button class="btn btn-primary mt-6" @click="router.push('/')">Về trang chính</button>
      </template>
    </div>
  </div>
</template>

<style scoped>
.status-page {
  min-height: 100svh;
  display: flex; align-items: center; justify-content: center;
  background: var(--color-bg);
}
.status-card {
  text-align: center; padding: var(--space-10); max-width: 520px;
}
.status-code {
  font: 800 80px/1 var(--font-sans);
  color: var(--color-border-strong);
  letter-spacing: -0.05em;
  margin-bottom: var(--space-4);
}
</style>
