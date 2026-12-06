import { createRouter, createWebHistory } from 'vue-router'
import { auth, hasSession } from '@/stores/auth'

function homeFor(role: string): string {
  return role === 'rider' ? '/errands' : '/hall'
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { public: true },
    },
    {
      path: '/',
      component: () => import('@/layouts/AppLayout.vue'),
      children: [
        { path: '', redirect: () => homeFor(auth.role) },
        // rider (errand line)
        {
          path: 'errands',
          name: 'errands',
          component: () => import('@/views/ErrandHallView.vue'),
          meta: { role: 'rider' },
        },
        {
          path: 'errands/mine',
          name: 'errands-mine',
          component: () => import('@/views/ErrandMineView.vue'),
          meta: { role: 'rider' },
        },
        {
          path: 'trunk',
          name: 'trunk',
          component: () => import('@/views/TrunkView.vue'),
          meta: { role: 'rider' },
        },
        // courier (logistics last mile)
        {
          path: 'hall',
          name: 'hall',
          component: () => import('@/views/HallView.vue'),
          meta: { role: 'courier' },
        },
        {
          path: 'tasks',
          name: 'tasks',
          component: () => import('@/views/TasksView.vue'),
          meta: { role: 'courier' },
        },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/login' },
  ],
})

router.beforeEach((to) => {
  if (to.meta.public) {
    if (to.name === 'login' && hasSession()) {
      return homeFor(auth.role)
    }
    return true
  }
  if (!hasSession()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  const required = to.meta.role as string | undefined
  if (required && auth.role !== required) {
    return homeFor(auth.role)
  }
  return true
})

export default router
