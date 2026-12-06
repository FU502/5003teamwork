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

// The backend speaks Chinese; the rider UI is English. Translate the messages
// the rider can realistically trigger, keep the rest as-is for debugging.
const BACKEND_MESSAGES: Record<string, string> = {
  '手机号或密码错误': 'Invalid phone number or password',
  '核销码错误': 'Invalid verification code',
  '订单不存在': 'Order not found',
  '骑手不存在': 'Rider not found',
  '快递员不存在': 'Courier not found',
  '任务不存在': 'Task not found',
  '您当前忙碌，无法接新单': 'You are busy and cannot take a new order',
  '骑手当前忙碌，无法接新单': 'Rider is busy and cannot take a new order',
  '该订单当前不可取件': 'This order cannot be picked up right now',
  '该订单当前不可配送': 'This order cannot be delivered right now',
  '订单当前状态不允许该操作': 'This action is not allowed in the current order status',
  '该任务已完成，请勿重复操作': 'This task is already completed',
  '该订单不在您所属站点的服务范围内': 'This order is outside your station area',
  '只能操作自己的账号': 'You can only operate your own account',
  '当前账号角色不能执行该操作': 'Your role cannot perform this action',
  // registration
  '该手机号已注册': 'This phone number is already registered',
  '请输入有效手机号': 'Please enter a valid phone number',
  '密码不能为空且不能超过 72 字节': 'Password is required and must be at most 72 bytes',
  '名称不能超过 50 个字符': 'Name must be at most 50 characters',
  '请选择注册仓库': 'Please select a station',
  '无注册地点': 'Station not found',
  '所属站点不存在': 'Station not found',
  '该骑手目前没有进行中的派送任务': 'No active trunk trip',
  '部分订单不存在': 'Some orders no longer exist',
  '订单状态不可接': 'This order cannot be taken',
  '所选订单路线不一致，无法合并配送': 'Selected orders have different routes',
  '订单不在您当前所在站点': 'The order is not at your station',
  '请选择要接的订单': 'Please select at least one order',
}

function translate(message: string): string {
  return BACKEND_MESSAGES[message] ?? message
}

let redirectingToLogin = false

http.interceptors.response.use(
  (response) => response.data,
  (error: AxiosError<ApiErrorBody>) => {
    const status = error.response?.status
    const raw = error.response?.data?.message || error.message || 'Request failed'
    const message = translate(raw)
    const isLoginRequest = Boolean(error.config?.url?.includes('/api/login/'))
    // Some calls (e.g. "current trunk trip") are expected to fail with 404/400
    // when there is nothing to show; they opt out of the toast.
    const silent = Boolean((error.config as { silent?: boolean } | undefined)?.silent)

    if (silent) {
      return Promise.reject(new Error(message))
    }

    if (status === 401 && !isLoginRequest) {
      clearAuth()
      if (!redirectingToLogin) {
        redirectingToLogin = true
        ElMessage.error('Session expired, please sign in again')
        window.setTimeout(() => {
          window.location.href = '/login'
        }, 300)
      }
    } else if (status === 400 || status === 401 || status === 403 || status === 409) {
      ElMessage.error(message)
    } else {
      ElMessage.error(`Service error: ${message}`)
    }

    return Promise.reject(new Error(message))
  },
)
