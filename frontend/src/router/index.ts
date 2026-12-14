import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const routes = [
  { path: '/', redirect: '/m/home' },
  { path: '/login', component: () => import('../views/user/LoginView.vue') },
  { path: '/admin/login', component: () => import('../views/admin/LoginView.vue') },
  {
    path: '/m',
    component: () => import('../layouts/UserLayout.vue'),
    children: [
      { path: '', redirect: '/m/home' },
      { path: 'home', component: () => import('../views/user/HomeView.vue') },
      { path: 'activity/:id', component: () => import('../views/user/ActivityView.vue') },
      { path: 'community', component: () => import('../views/user/CommunityView.vue') },
      { path: 'community/publish', component: () => import('../views/user/PublishNoteView.vue'), meta: { requiresAuth: true } },
      { path: 'community/:id', component: () => import('../views/user/NoteDetailView.vue') },
      { path: 'users/:id', component: () => import('../views/user/UserProfileView.vue'), meta: { requiresAuth: true } },
      { path: 'coupons', component: () => import('../views/user/CouponsView.vue'), meta: { requiresAuth: true } },
      { path: 'profile', component: () => import('../views/user/ProfileView.vue'), meta: { requiresAuth: true } },
      { path: 'addresses', component: () => import('../views/user/AddressesView.vue'), meta: { requiresAuth: true } },
      { path: 'cart', component: () => import('../views/user/CartView.vue'), meta: { requiresAuth: true } },
      { path: 'orders', component: () => import('../views/user/OrdersView.vue'), meta: { requiresAuth: true } },
      { path: 'orders/:orderNo', component: () => import('../views/user/OrderDetailView.vue'), meta: { requiresAuth: true } },
      { path: 'mine', component: () => import('../views/user/MineView.vue'), meta: { requiresAuth: true } },
      { path: 'leader', component: () => import('../views/user/LeaderCenterView.vue'), meta: { requiresAuth: true } }
    ]
  },
  {
    path: '/admin',
    component: () => import('../layouts/AdminLayout.vue'),
    meta: { admin: true },
    children: [
      { path: '', redirect: '/admin/dashboard' },
      { path: 'dashboard', component: () => import('../views/admin/DashboardView.vue') },
      { path: 'leaders', component: () => import('../views/admin/LeadersView.vue') },
      { path: 'activities', component: () => import('../views/admin/ActivitiesView.vue') },
      { path: 'orders', component: () => import('../views/admin/OrdersView.vue') },
      { path: 'verify', component: () => import('../views/admin/VerifyView.vue') },
      { path: 'refunds', component: () => import('../views/admin/RefundsView.vue') },
      { path: 'bills', component: () => import('../views/admin/BillsView.vue') },
      { path: 'reviews', component: () => import('../views/admin/ReviewsView.vue') },
      { path: 'products', component: () => import('../views/admin/ProductsView.vue') },
      { path: 'staff', component: () => import('../views/admin/StaffView.vue') }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/m/home' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (to.meta.requiresAuth && !auth.accessToken) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.admin) {
    if (!auth.accessToken) return { path: '/admin/login', query: { redirect: to.fullPath } }
    if (!auth.user) {
      try {
        await auth.loadMe()
      } catch {
        return { path: '/admin/login' }
      }
    }
    if (auth.user?.role !== 1) {
      ElMessage.error('该账号不是平台管理员')
      return { path: '/m/home' }
    }
  }
})

export default router
