<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { auth, clearAuth } from '@/stores/auth'

const router = useRouter()

const roleLabel = computed(() => (auth.role === 'rider' ? 'Rider' : 'Last-mile Courier'))

async function onLogout() {
  try {
    await ElMessageBox.confirm('Sign out of this account?', 'Sign out', {
      confirmButtonText: 'Sign out',
      cancelButtonText: 'Cancel',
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
          <p class="app-header__eyebrow">Relay · Errands &amp; Last-mile</p>
          <h1 class="app-header__title">{{ roleLabel }} Workbench</h1>
        </div>
        <el-button text @click="onLogout">Sign out</el-button>
      </div>
      <div class="app-header__meta">
        <span>{{ auth.phone }}</span>
        <span>ID #{{ auth.accountId }}</span>
      </div>
    </header>

    <main class="app-body">
      <router-view />
    </main>

    <nav class="tabbar" :class="{ 'tabbar--triple': auth.role === 'rider' }">
      <template v-if="auth.role === 'rider'">
        <router-link to="/errands" class="tabbar__item">
          <el-icon><Van /></el-icon>
          Errands
        </router-link>
        <router-link to="/errands/mine" class="tabbar__item">
          <el-icon><List /></el-icon>
          My Errands
        </router-link>
        <router-link to="/trunk" class="tabbar__item">
          <el-icon><Position /></el-icon>
          Trunk
        </router-link>
      </template>
      <template v-else>
        <router-link to="/hall" class="tabbar__item">
          <el-icon><Van /></el-icon>
          Order Hall
        </router-link>
        <router-link to="/tasks" class="tabbar__item">
          <el-icon><List /></el-icon>
          My Tasks
        </router-link>
      </template>
    </nav>
  </div>
</template>
