<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { courierLogin } from '@/api/courier'
import { setAuth } from '@/stores/auth'

type Mode = 'rider' | 'courier'

const router = useRouter()
const route = useRoute()

const mode = ref<Mode>('rider')
const form = reactive({ phone: '19001000001', password: 'Demo5003!' })
const loading = ref(false)

// Accounts created by db/generate_seed.py (see db/README.md)
const demoAccounts: Record<Mode, Array<{ label: string; phone: string }>> = {
  rider: [
    { label: 'Rider · Demo North', phone: '19001000001' },
    { label: 'Rider · Demo Hub', phone: '19001000003' },
  ],
  courier: [
    { label: 'Courier · Demo North', phone: '19002000002' },
    { label: 'Courier · Demo South', phone: '19002000003' },
  ],
}

function switchMode(next: Mode) {
  mode.value = next
  form.phone = demoAccounts[next][0].phone
  form.password = 'Demo5003!'
}

function useDemo(phone: string) {
  form.phone = phone
  form.password = 'Demo5003!'
}

async function submit() {
  if (!form.phone || !form.password) {
    ElMessage.warning('Please enter phone number and password')
    return
  }
  loading.value = true
  try {
    // Both accounts share the LoginResponse shape; the endpoint decides the
    // role inside the JWT (RIDER / COURIER).
    const res = await courierLogin(form.phone, form.password, mode.value)
    setAuth({
      token: res.token,
      role: mode.value,
      accountId: res.UserID,
      phone: form.phone,
    })
    ElMessage.success('Signed in')
    const fallback = mode.value === 'rider' ? '/errands' : '/hall'
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : fallback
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
      <p class="login-brand__eyebrow">SDSC5003 · Relay Logistics Platform</p>
      <h1 class="login-brand__title">Rider Portal</h1>
      <p class="login-brand__desc">Errands · Verification · Last-mile delivery</p>
    </div>

    <section class="login-card">
      <div class="role-switch">
        <button
          class="role-switch__item"
          :class="{ 'role-switch__item--active': mode === 'rider' }"
          @click="switchMode('rider')"
        >
          Errand Rider
          <small>Buy / Send / Collect</small>
        </button>
        <button
          class="role-switch__item"
          :class="{ 'role-switch__item--active': mode === 'courier' }"
          @click="switchMode('courier')"
        >
          Last-mile Courier
          <small>Logistics final leg</small>
        </button>
      </div>

      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="Phone number">
          <el-input v-model="form.phone" placeholder="Registered phone number" clearable size="large" />
        </el-form-item>
        <el-form-item label="Password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="Password"
            show-password
            size="large"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" size="large" class="login-submit" :loading="loading" @click="submit">
          Sign in
        </el-button>
      </el-form>

      <div class="login-demo">
        <p class="login-demo__title">Demo accounts (password: Demo5003!)</p>
        <div class="login-demo__list">
          <button
            v-for="item in demoAccounts[mode]"
            :key="item.phone"
            class="login-demo__chip"
            @click="useDemo(item.phone)"
          >
            {{ item.label }} · {{ item.phone }}
          </button>
        </div>
      </div>
    </section>

    <p class="login-foot">Accounts are created via /api/register/RiderRegister or /api/register/CourierRegister</p>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  padding: 48px 20px 32px;
  background: linear-gradient(160deg, #2f6fed 0%, #6d5efc 42%, #f2f5fa 42.1%, #f2f5fa 100%);
  display: flex;
  flex-direction: column;
  align-items: center;
}

.login-brand {
  width: 100%;
  max-width: 420px;
  color: #fff;
  margin-bottom: 22px;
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
  padding: 18px 20px 16px;
}

.role-switch {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin-bottom: 16px;
}

.role-switch__item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 10px 8px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: #f8faff;
  color: #475569;
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.15s ease;
}

.role-switch__item small {
  font-size: 11px;
  font-weight: 400;
  color: #94a3b8;
}

.role-switch__item--active {
  border-color: var(--brand);
  background: rgba(47, 111, 237, 0.08);
  color: var(--brand);
}

.role-switch__item--active small {
  color: var(--brand);
}

.login-submit {
  width: 100%;
  margin-top: 2px;
}

.login-demo {
  margin-top: 18px;
  padding-top: 14px;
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
  margin: 20px 0 0;
  font-size: 11.5px;
  color: #94a3b8;
  text-align: center;
}
</style>
