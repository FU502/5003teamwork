<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { auth, clearAuth } from '@/stores/auth'

const router = useRouter()

const roleLabel = computed(() => (auth.role === 'rider' ? '跑腿骑手' : '末端跑腿员'))

async function onLogout() {
  try {
    await ElMessageBox.confirm('确认退出当前账号？', '退出登录', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return
  }
  clearAuth()
  router.replace({ name: 'login' })
}
</script>

<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="app-header__top">
        <div>
          <p class="app-header__eyebrow">同城接力 · 跑腿与末端配送</p>
          <h1 class="app-header__title">{{ roleLabel }}工作台</h1>
        </div>
        <el-button text @click="onLogout">退出</el-button>
      </div>
      <div class="app-header__meta">
        <span>{{ auth.phone }}</span>
        <span>工号 #{{ auth.accountId }}</span>
      </div>
    </header>

    <main class="app-body">
      <router-view />
    </main>

    <nav class="tabbar">
      <template v-if="auth.role === 'rider'">
        <router-link to="/errands" class="tabbar__item">
          <el-icon><Van /></el-icon>
          跑腿大厅
        </router-link>
        <router-link to="/errands/mine" class="tabbar__item">
          <el-icon><List /></el-icon>
          我的跑腿单
        </router-link>
      </template>
      <template v-else>
        <router-link to="/hall" class="tabbar__item">
          <el-icon><Van /></el-icon>
          接单大厅
        </router-link>
        <router-link to="/tasks" class="tabbar__item">
          <el-icon><List /></el-icon>
          我的任务
        </router-link>
      </template>
    </nav>
  </div>
</template>
