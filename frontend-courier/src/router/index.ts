import { createRouter, createWebHistory } from 'vue-router'
import { hasCourierSession } from '@/stores/auth'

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
        { path: '', redirect: '/hall' },
        { path: 'hall', name: 'hall', component: () => import('@/views/HallView.vue') },
        { path: 'tasks', name: 'tasks', component: () => import('@/views/TasksView.vue') },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/hall' },
  ],
})

router.beforeEach((to) => {
  if (to.meta.public) {
    if (to.name === 'login' && hasCourierSession()) {
      return { name: 'hall' }
    }
    return true
  }
  if (!hasCourierSession()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
