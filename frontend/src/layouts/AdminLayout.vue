<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { RouterLink, RouterView, useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth.store'
import {
  LayoutDashboard, FolderKanban, FileText, Settings, LogOut, Menu, X,
  Calendar, Database, ArrowLeft
} from '@lucide/vue'

const auth   = useAuthStore()
const router = useRouter()
const route  = useRoute()

const isMobileMenuOpen = ref(false)

watch(() => route.path, () => {
  isMobileMenuOpen.value = false
})

watch(isMobileMenuOpen, (val) => {
  document.body.style.overflow = val ? 'hidden' : ''
})

const initials = computed(() => {
  const name = auth.user?.hoTen ?? ''
  return name.split(' ').slice(-2).map(n => n[0]).join('').toUpperCase()
})

const pageTitle = computed(() => {
  const map = {
    '/admin/dashboard':              'Tổng quan',
    '/admin/research-programs':      'Chương trình NCKH',
    '/admin/templates':              'Kho Biểu mẫu',
    '/admin/document-requirements':  'Quy định Hồ sơ',
    '/admin/nckh-cycles':            'Kỳ NCKH',
    '/admin/system-config':          'Cấu hình Hệ thống',
  }
  if (route.path.startsWith('/admin/nckh-cycles/') && route.path.includes('/detail')) {
    return 'Chi tiết Kỳ NCKH'
  }
  return map[route.path] ?? 'Quản trị'
})

function logout() { auth.logout(); router.push('/login') }
</script>

<template>
  <div class="layout-wrapper">
    <Transition name="overlay">
      <div
        v-if="isMobileMenuOpen"
        class="sidebar-overlay"
        @click="isMobileMenuOpen = false"
      />
    </Transition>

    <aside class="sidebar" :class="{ 'is-open': isMobileMenuOpen }">
      <div class="sidebar-logo">
        <img
          src="/logo.png"
          alt="Trường Đại học Mở TP. Hồ Chí Minh"
          class="logo-image"
        />
        <div class="logo-text">
          <span class="logo-name">QLNCKH</span>
          <span class="logo-desc">Admin / NCKH Staff</span>
        </div>
      </div>

      <nav class="sidebar-nav">
        <template v-if="auth.role === 'NCKH'">
          <RouterLink to="/nckh/dashboard">
            <ArrowLeft class="nav-icon" :size="18" /> Về khu xử lý P.NCKH
          </RouterLink>
        </template>

        <span class="sidebar-section-label">Tổng quan</span>
        <RouterLink to="/admin/dashboard">
          <LayoutDashboard class="nav-icon" :size="18" /> Dashboard
        </RouterLink>

        <span class="sidebar-section-label">Cấu hình Hệ thống</span>
        <RouterLink to="/admin/research-programs">
          <FolderKanban class="nav-icon" :size="18" /> Chương trình NCKH
        </RouterLink>
        <RouterLink to="/admin/templates">
          <FileText class="nav-icon" :size="18" /> Kho Biểu mẫu
        </RouterLink>
        <RouterLink to="/admin/document-requirements">
          <Database class="nav-icon" :size="18" /> Quy định Hồ sơ
        </RouterLink>

        <span class="sidebar-section-label">Vận hành</span>
        <RouterLink to="/admin/nckh-cycles">
          <Calendar class="nav-icon" :size="18" /> Kỳ NCKH
        </RouterLink>
        <RouterLink to="/admin/system-config">
          <Settings class="nav-icon" :size="18" /> Cấu hình Tham số
        </RouterLink>
      </nav>

      <div class="sidebar-footer">
        <div class="sidebar-user">
          <div class="sidebar-user-avatar">{{ initials }}</div>
          <div class="sidebar-user-info">
            <div class="sidebar-user-name">{{ auth.user?.hoTen }}</div>
            <div class="sidebar-user-role">{{ auth.role === 'ADMIN' ? 'Admin' : 'NCKH Staff' }}</div>
          </div>
        </div>
        <button class="btn btn-ghost btn-sm sidebar-logout" @click="logout">
          <LogOut :size="16" /> Đăng xuất
        </button>
      </div>
    </aside>

    <main class="main-content">
      <header class="topbar">
        <button
          class="btn-menu-toggle"
          :aria-label="isMobileMenuOpen ? 'Đóng menu' : 'Mở menu'"
          :aria-expanded="isMobileMenuOpen"
          @click="isMobileMenuOpen = !isMobileMenuOpen"
        >
          <X v-if="isMobileMenuOpen" :size="20" />
          <Menu v-else :size="20" />
        </button>

        <div class="topbar-breadcrumb">
          <span>Admin</span>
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
  flex-shrink: 0;
  min-height: var(--topbar-height);
}
.logo-image {
  height: 40px;
  width: auto;
  flex-shrink: 0;
  display: block;
}
.logo-text { display: flex; flex-direction: column; }
.logo-name { font: 700 14px/1 var(--font-sans); color: var(--color-text-inverse); }
.logo-desc { font: var(--text-caption); color: var(--color-sidebar-muted); margin-top: 2px; }

.sidebar-user-info { flex: 1; overflow: hidden; }
.sidebar-logout {
  width: 100%;
  justify-content: center;
  margin-top: var(--space-2);
  color: var(--color-sidebar-muted);
  font-size: 12px;
}
.sidebar-logout:hover { color: var(--color-sidebar-muted-hover) !important; }

.page-content { flex: 1; padding: var(--space-8) var(--space-10); overflow-y: auto; }

.overlay-enter-active,
.overlay-leave-active { transition: opacity 0.2s ease; }
.overlay-enter-from,
.overlay-leave-to     { opacity: 0; }

@media (max-width: 1024px) {
  .page-content { padding: var(--space-6) var(--space-6); }
}
@media (max-width: 640px) {
  .page-content { padding: var(--space-4) var(--space-4); }
}
</style>
