import axios, { AxiosError } from 'axios'
import { ElMessage } from 'element-plus'
import { auth, clearAuth } from '@/stores/auth'
import type { ApiErrorBody } from '@/types'

export const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || 'http://localhost:8080',
  timeout: 15000,
})

// Every request carries the JWT issued by /api/login/CourierLogin.
http.interceptors.request.use((config) => {
  if (auth.token) {
    config.headers.set('Authorization', `Bearer ${auth.token}`)
  }
  return config
})

let redirectingToLogin = false

// Single place for error translation: the backend returns {code, data, message}
// with 400 for validation errors, 401 for bad credentials / expired token,
// 403 for role violations and 409 for state conflicts.
http.interceptors.response.use(
  (response) => response.data,
  (error: AxiosError<ApiErrorBody>) => {
    const status = error.response?.status
    const message = error.response?.data?.message || error.message || '请求失败'
    const isLoginRequest = Boolean(error.config?.url?.includes('/api/login/'))

    if (status === 401 && !isLoginRequest) {
      clearAuth()
      if (!redirectingToLogin) {
        redirectingToLogin = true
        ElMessage.error('登录已失效，请重新登录')
        window.setTimeout(() => {
          window.location.href = '/login'
        }, 300)
      }
    } else if (status === 400 || status === 401 || status === 403 || status === 409) {
      // login failures (401) and business conflicts keep the backend wording
      ElMessage.error(message)
    } else {
      ElMessage.error(`服务异常：${message}`)
    }

    return Promise.reject(new Error(message))
  },
)
