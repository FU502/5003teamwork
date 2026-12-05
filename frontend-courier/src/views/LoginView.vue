<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { courierLogin } from '@/api/courier'
import { setAuth } from '@/stores/auth'

const router = useRouter()
const route = useRoute()

const form = reactive({ phone: '13900139002', password: '123456' })
const loading = ref(false)

const demoAccounts = [
  { label: '中环站', phone: '13900139002' },
  { label: '铜锣湾站', phone: '13900139003' },
  { label: '港岛枢纽', phone: '13900139000' },
]

function useDemo(phone: string) {
  form.phone = phone
  form.password = '123456'
}

async function submit() {
  if (!form.phone || !form.password) {
    ElMessage.warning('请输入手机号和密码')
    return
  }
  loading.value = true
  try {
    const res = await courierLogin(form.phone, form.password)
    setAuth({
      token: res.token,
      role: 'courier',
      accountId: res.UserID,
      phone: form.phone,
    })
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/hall'
    router.replace(redirect)
  } catch {
    // the HTTP interceptor already surfaced the backend message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-brand">
      <p class="login-brand__eyebrow">SDSC5003 · 同城接力物流调度平台</p>
      <h1 class="login-brand__title">跑腿骑手端</h1>
      <p class="login-brand__desc">上门取件 · 站点交接 · 送货到家</p>
    </div>

    <section class="login-card">
      <h2>骑手登录</h2>
      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="手机号">
          <el-input v-model="form.phone" placeholder="请输入注册手机号" clearable size="large" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            show-password
            size="large"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" size="large" class="login-submit" :loading="loading" @click="submit">
          登录
        </el-button>
      </el-form>

      <div class="login-demo">
        <p class="login-demo__title">演示账号（密码均为 123456）</p>
        <div class="login-demo__list">
          <button v-for="item in demoAccounts" :key="item.phone" class="login-demo__chip" @click="useDemo(item.phone)">
            {{ item.label }} · {{ item.phone }}
          </button>
        </div>
      </div>
    </section>

    <p class="login-foot">账号由管理端通过 /api/register/CourierRegister 创建</p>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  padding: 56px 20px 32px;
  background: linear-gradient(160deg, #2f6fed 0%, #6d5efc 45%, #f2f5fa 45.1%, #f2f5fa 100%);
  display: flex;
  flex-direction: column;
  align-items: center;
}

.login-brand {
  width: 100%;
  max-width: 420px;
  color: #fff;
  margin-bottom: 26px;
}

.login-brand__eyebrow {
  margin: 0 0 8px;
  font-size: 12px;
  letter-spacing: 0.12em;
  opacity: 0.85;
}

.login-brand__title {
  margin: 0;
  font-size: 30px;
  font-weight: 700;
}

.login-brand__desc {
  margin: 8px 0 0;
  font-size: 14px;
  opacity: 0.9;
}

.login-card {
  width: 100%;
  max-width: 420px;
  background: #fff;
  border-radius: 20px;
  box-shadow: 0 16px 40px rgba(31, 41, 55, 0.14);
  padding: 22px 22px 18px;
}

.login-card h2 {
  margin: 0 0 16px;
  font-size: 18px;
}

.login-submit {
  width: 100%;
  margin-top: 4px;
}

.login-demo {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px dashed var(--line);
}

.login-demo__title {
  margin: 0 0 10px;
  font-size: 12px;
  color: var(--muted);
}

.login-demo__list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.login-demo__chip {
  border: 1px solid var(--line);
  background: #f8faff;
  color: #334155;
  border-radius: 999px;
  padding: 6px 12px;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.login-demo__chip:hover {
  border-color: var(--brand);
  color: var(--brand);
  background: rgba(47, 111, 237, 0.06);
}

.login-foot {
  margin: 22px 0 0;
  font-size: 11.5px;
  color: #94a3b8;
  text-align: center;
}
</style>
