<script setup>
/**
 * KeToanLayout.vue — Layout cho vai trò Kế toán.
 * Dựa theo pattern GVLayout.vue, Finance module tone: Neon Cyan.
 * QLNCKH Design System: sidebar active border-left:3px solid #0D9488 (Teal CTA)
 */
import { ref, watch, computed } from 'vue'
import { RouterLink, RouterView, useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth.store'
import { LayoutDashboard, CircleDollarSign, LogOut, Menu, X } from '@lucide/vue'

const auth   = useAuthStore()
const router = useRouter()
const route  = useRoute()

const isMobileMenuOpen = ref(false)
watch(() => route.path, () => { isMobileMenuOpen.value = false })
watch(isMobileMenuOpen, (val) => { document.body.style.overflow = val ? 'hidden' : '' })

const initials = computed(() => {
  const name = auth.user?.hoTen ?? ''
  return name.split(' ').slice(-2).map(n => n[0]).join('').toUpperCase()
})

const pageTitle = computed(() => {
  if (route.path.includes('tam-ung')) return 'Duyệt Tạm ứng'
  return 'Kế toán'
})

function logout() { auth.logout(); router.push('/login') }
</script>

<template>
  <div class="layout-wrapper">
    <Transition name="overlay">
      <div v-if="isMobileMenuOpen" class="sidebar-overlay" @click="isMobileMenuOpen = false" />
    </Transition>

    <aside class="sidebar" :class="{ 'is-open': isMobileMenuOpen }">
      <div class="sidebar-logo">
        <img src="/logo.png" alt="QLNCKH" class="logo-image" />
        <div class="logo-text">
          <span class="logo-name">QLNCKH</span>
          <span class="logo-desc">Kế toán</span>
        </div>
      </div>

      <nav class="sidebar-nav">
        <span class="sidebar-section-label">Nghiệp vụ</span>
        <RouterLink to="/ketoan/tam-ung">
          <CircleDollarSign class="nav-icon" :size="20" style="stroke-width:1.75" />
          Duyệt Tạm ứng
        </RouterLink>
      </nav>

      <div class="sidebar-footer">
        <div class="sidebar-user">
          <div class="sidebar-user-avatar">{{ initials }}</div>
          <div class="sidebar-user-info">
            <div class="sidebar-user-name">{{ auth.user?.hoTen }}</div>
            <div class="sidebar-user-role">Kế toán</div>
          </div>
        </div>
        <button class="btn btn-ghost btn-sm sidebar-logout" @click="logout">
          <LogOut :size="16" style="stroke-width:1.75" /> Đăng xuất
        </button>
      </div>
    </aside>

    <main class="main-content">
      <header class="topbar">
        <button
          class="btn-menu-toggle"
          :aria-label="isMobileMenuOpen ? 'Đóng menu' : 'Mở menu'"
          @click="isMobileMenuOpen = !isMobileMenuOpen"
        >
          <X v-if="isMobileMenuOpen" :size="20" />
          <Menu v-else :size="20" />
        </button>
        <div class="topbar-breadcrumb">
          <span>QLNCKH</span>
          <span class="sep">/</span>
          <strong>{{ pageTitle }}</strong>
        </div>
        <div class="topbar-actions">
          <div class="topbar-user">
            <div class="topbar-avatar">{{ initials }}</div>
            <span class="topbar-user-name" :title="auth.user?.hoTen">{{ auth.user?.hoTen }}</span>
          </div>
        </div>
      </header>
      <div class="page-content">
        <RouterView />
      </div>
    </main>
  </div>
</template>

<style scoped>
.sidebar-logo {
  display: flex; align-items: center; gap: var(--space-3);
  padding: var(--space-5) var(--space-6);
  border-bottom: 1px solid rgba(255,255,255,0.06);
  flex-shrink: 0; min-height: var(--topbar-height);
}
.logo-image { height: 40px; width: auto; flex-shrink: 0; display: block; }
.logo-text { display: flex; flex-direction: column; }
.logo-name { font: 700 14px/1 var(--font-sans); color: var(--color-text-inverse); }
.logo-desc { font: var(--text-caption); color: var(--color-cyan); margin-top: 2px; } /* Cyan — Finance */
.sidebar-user-info { flex: 1; overflow: hidden; }
.sidebar-logout { width: 100%; justify-content: center; margin-top: var(--space-2); color: var(--color-sidebar-muted); font-size: 12px; }
.sidebar-logout:hover { color: var(--color-sidebar-muted-hover) !important; }
.page-content { flex: 1; padding: var(--space-8) var(--space-10); overflow-y: auto; }
.overlay-enter-active, .overlay-leave-active { transition: opacity 0.2s ease; }
.overlay-enter-from, .overlay-leave-to { opacity: 0; }
@media (max-width: 1024px) { .page-content { padding: var(--space-6) var(--space-6); } }
@media (max-width: 640px)  { .page-content { padding: var(--space-4) var(--space-4); } }
</style>
