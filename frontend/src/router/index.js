import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth.store'
import api from '@/api/axios'
import { hasRequiredRole, CONFIG_AREA_ROLES } from '@/utils/roleGuard'

const routes = [
  { path: '/', redirect: () => {
    const auth = useAuthStore()
    if (!auth.isLoggedIn) return '/login'
    if (auth.role === 'ADMIN')        return '/admin/dashboard'
    if (auth.role === 'GIANG_VIEN')   return '/gv/dashboard'
    if (auth.role === 'NCKH')         return '/nckh/dashboard'
    if (auth.role === 'TO_PHAN_BIEN') return '/pb/de-tai'
    if (auth.role === 'KE_TOAN')      return '/ketoan/tam-ung'
    if (auth.role === 'LANH_DAO' || auth.role === 'HOI_DONG') return '/chua-ho-tro'
    return '/login'
  }},

  { path: '/login',     component: () => import('@/pages/LoginPage.vue') },
  { path: '/forbidden', component: () => import('@/pages/ForbiddenPage.vue') },
  // Vai trò chưa có màn hình riêng (LANH_DAO — Stage 3, HOI_DONG — Stage 1)
  {
    path: '/chua-ho-tro',
    component: () => import('@/pages/StatusPage.vue'),
    meta: { requiresRole: ['LANH_DAO', 'HOI_DONG'], statusKind: 'coming-soon' },
  },

  // ── ADMIN + NCKH (cấu hình, Luồng Admin GĐ 0.1–0.2) ─────
  // Backend cho NCKH đọc/ghi chương trình, quy định hồ sơ, kỳ NCKH; chỉ ADMIN được
  // upload biểu mẫu và sửa tham số hệ thống (ẩn nút ghi trong trang tương ứng).
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresRole: CONFIG_AREA_ROLES },
    children: [
      { path: '',                    redirect: '/admin/dashboard' },
      { path: 'dashboard',           component: () => import('@/pages/admin/Dashboard.vue') },
      { path: 'research-programs',   component: () => import('@/pages/admin/ResearchPrograms.vue') },
      { path: 'templates',           component: () => import('@/pages/admin/Templates.vue') },
      { path: 'document-requirements', component: () => import('@/pages/admin/DocumentRequirements.vue') },
      { path: 'nckh-cycles',         component: () => import('@/pages/admin/NckhCycles.vue') },
      { path: 'nckh-cycles/:id/detail', component: () => import('@/pages/admin/CycleDetail.vue') },
      { path: 'system-config',       component: () => import('@/pages/admin/SystemConfig.vue') },
    ]
  },

  // ── GIẢNG VIÊN ──────────────────────────────────
  {
    path: '/gv',
    component: () => import('@/layouts/GVLayout.vue'),
    meta: { requiresRole: 'GIANG_VIEN' },
    children: [
      { path: '',               redirect: '/gv/dashboard' },
      { path: 'dashboard',      component: () => import('@/pages/gv/Dashboard.vue') },
      { path: 'de-tai',         component: () => import('@/pages/gv/DanhSachDetai.vue') },
      { path: 'de-tai/tao-moi', component: () => import('@/pages/gv/TaoDetai.vue') },
      { path: 'de-tai/:id',     component: () => import('@/pages/gv/ChiTietDetai.vue'), meta: { checkGvOwner: true } },
      { path: 'de-tai/:id/bo-sung',  component: () => import('@/pages/gv/BoSungHoSo.vue'), meta: { checkGvOwner: true } },
      { path: 'de-tai/:id/hop-dong', component: () => import('@/pages/gv/XemHopDong.vue'), meta: { checkGvOwner: true } },
    ]
  },

  // ── P.NCKH ───────────────────────────────────────
  {
    path: '/nckh',
    component: () => import('@/layouts/NCKHLayout.vue'),
    meta: { requiresRole: 'NCKH' },
    children: [
      { path: '',               redirect: '/nckh/dashboard' },
      { path: 'dashboard',      component: () => import('@/pages/nckh/Dashboard.vue') },
      { path: 'inbox',          component: () => import('@/pages/nckh/Inbox.vue') },
      { path: 'dang-xu-ly',     component: () => import('@/pages/nckh/DangXuLy.vue') },
      { path: 'de-tai/:id',     component: () => import('@/pages/nckh/ChiTietDetai.vue') },
      { path: 'de-tai/:id/hop-dong', component: () => import('@/pages/nckh/SoanHopDong.vue') },
      // ── Sprint N+1 ──────────────────────────────────────────────
      { path: 'gia-han',              component: () => import('@/pages/nckh/DanhSachGiaHan.vue') },
      { path: 'du-dk-nghiem-thu',     component: () => import('@/pages/nckh/XacNhanDuDKNT.vue') },
      { path: 'dieu-chinh-du-toan',   component: () => import('@/pages/nckh/DieuChinhDuToan.vue') },
      { path: 'rut-de-tai',           component: () => import('@/pages/nckh/DanhSachRutDeTai.vue') },
    ]
  },

  // ── TỔ PHẢN BIỆN ─────────────────────────────────
  {
    path: '/pb',
    component: () => import('@/layouts/PBLayout.vue'),
    meta: { requiresRole: 'TO_PHAN_BIEN' },
    children: [
      { path: '',       redirect: '/pb/de-tai' },
      { path: 'de-tai',     component: () => import('@/pages/pb/DanhSachAssigned.vue') },
      { path: 'de-tai/:id', component: () => import('@/pages/pb/DanhGiaForm.vue') },
    ]
  },

  // ── KẾ TOÁN ─────────────────────────────────────────────────────────────
  {
    path: '/ketoan',
    component: () => import('@/layouts/KeToanLayout.vue'),
    meta: { requiresRole: 'KE_TOAN' },
    children: [
      { path: '',        redirect: '/ketoan/tam-ung' },
      { path: 'tam-ung', component: () => import('@/pages/ketoan/DanhSachTamUng.vue') },
    ]
  },

  // Đường dẫn không tồn tại
  { path: '/:pathMatch(.*)*', component: () => import('@/pages/StatusPage.vue'), meta: { statusKind: 'not-found' } },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  const required = to.meta.requiresRole
  if (!required) return true
  if (!auth.isLoggedIn) return '/login'
  if (!hasRequiredRole(required, auth.role)) return '/forbidden'
  if (to.meta.checkGvOwner && to.params.id) {
    try {
      await api.get(`/de-tai/${to.params.id}`)
    } catch (e) {
      if (e.response?.status === 403) return '/forbidden'
      if (e.response?.status === 404) return '/forbidden'
      return false
    }
  }
  return true
})

export default router
