<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { auth, clearAuth } from '@/stores/auth'

const router = useRouter()

async function onLogout() {
  try {
    await ElMessageBox.confirm('确认退出当前骑手账号？', '退出登录', {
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
          <p class="app-header__eyebrow">同城接力 · 末端配送</p>
          <h1 class="app-header__title">骑手工作台</h1>
        </div>
        <el-button text @click="onLogout">退出</el-button>
      </div>
      <div class="app-header__meta">
        <span>骑手 {{ auth.phone }}</span>
        <span>工号 #{{ auth.accountId }}</span>
      </div>
    </header>

    <main class="app-body">
      <router-view />
    </main>

    <nav class="tabbar">
      <router-link to="/hall" class="tabbar__item">
        <el-icon><Van /></el-icon>
        接单大厅
      </router-link>
      <router-link to="/tasks" class="tabbar__item">
        <el-icon><List /></el-icon>
        我的任务
      </router-link>
    </nav>
  </div>
</template>
