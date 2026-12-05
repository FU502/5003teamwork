import { http } from './http'
import type { DeliveryOrder, OrderDetail, OrderPage } from '@/types'

// ---- rider (errand line) ------------------------------------------------
export function listErrands(scope: 'available' | 'mine', page = 1, pageSize = 20) {
  return http.get('/api/orders/errands', {
    params: { scope, page, pageSize },
  }) as unknown as Promise<OrderPage>
}

export function claimErrand(orderId: number) {
  return http.post(`/api/orders/errands/${orderId}/claim`) as unknown as Promise<DeliveryOrder>
}

export function pickupErrand(orderId: number) {
  return http.put(`/api/orders/errands/${orderId}/pickup`) as unknown as Promise<DeliveryOrder>
}

export function deliverErrand(orderId: number, verifyCode: string) {
  return http.put(`/api/orders/errands/${orderId}/deliver`, {
    verifyCode,
  }) as unknown as Promise<DeliveryOrder>
}

// ---- user-side helper (used by the demo/e2e to read the code) -----------
export function fetchOrderDetail(orderId: number) {
  return http.get(`/api/orders/${orderId}`) as unknown as Promise<OrderDetail>
}
