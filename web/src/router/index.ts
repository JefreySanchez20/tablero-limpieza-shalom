import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import type { Role } from '@/api/types'
import { homeFor, useAuthStore } from '@/stores/auth'

declare module 'vue-router' {
  interface RouteMeta {
    role?: Role
    public?: boolean
    title?: string
  }
}

const routes: RouteRecordRaw[] = [
  { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { public: true } },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { role: 'ADMIN' },
    children: [
      { path: '', redirect: '/admin/tablero' },
      { path: 'tablero', name: 'admin-board', component: () => import('@/views/admin/BoardView.vue'), meta: { role: 'ADMIN', title: 'Tablero' } },
      { path: 'zonas', name: 'admin-zones', component: () => import('@/views/admin/ZonesView.vue'), meta: { role: 'ADMIN', title: 'Zonas' } },
      { path: 'trabajadores', name: 'admin-workers', component: () => import('@/views/admin/WorkersView.vue'), meta: { role: 'ADMIN', title: 'Trabajadores' } },
      { path: 'ausencias', name: 'admin-absences', component: () => import('@/views/admin/AbsencesView.vue'), meta: { role: 'ADMIN', title: 'Ausencias' } },
      { path: 'resumen', name: 'admin-stats', component: () => import('@/views/admin/StatsView.vue'), meta: { role: 'ADMIN', title: 'Resumen' } },
      { path: 'cuenta', name: 'admin-account', component: () => import('@/views/admin/AccountView.vue'), meta: { role: 'ADMIN', title: 'Cuenta' } },
    ],
  },
  {
    path: '/',
    component: () => import('@/layouts/WorkerLayout.vue'),
    meta: { role: 'WORKER' },
    children: [
      { path: 'hoy', name: 'today', component: () => import('@/views/worker/TodayView.vue'), meta: { role: 'WORKER', title: 'Hoy' } },
      { path: 'hoy/:id', name: 'task', component: () => import('@/views/worker/TaskDetailView.vue'), meta: { role: 'WORKER', title: 'Tarea' } },
      { path: 'semana', name: 'week', component: () => import('@/views/worker/WeekView.vue'), meta: { role: 'WORKER', title: 'Mi semana' } },
      { path: 'cuenta', name: 'account', component: () => import('@/views/worker/AccountView.vue'), meta: { role: 'WORKER', title: 'Cuenta' } },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const auth = useAuthStore()

  if (to.path === '/') {
    return auth.isLoggedIn ? homeFor(auth.role) : '/login'
  }
  if (to.meta.public) {
    return auth.isLoggedIn ? homeFor(auth.role) : true
  }
  if (!auth.isLoggedIn) {
    if (auth.token) auth.logout() // token vencido
    return '/login'
  }
  const required = to.matched.find((r) => r.meta.role)?.meta.role
  if (required && required !== auth.role) {
    return homeFor(auth.role)
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · Limpieza` : 'Tablero de Limpieza'
})

export default router
