import { http } from './http'
import type { CourierTask, DeliveryOrder, LoginResponse, Warehouse } from '@/types'

// ---- auth ---------------------------------------------------------------
/**
 * Both rider and courier accounts return the same {UserID, token} shape.
 * The endpoint decides which role ends up inside the JWT.
 */
export function courierLogin(phone: string, password: string, mode: 'rider' | 'courier' = 'courier') {
  const path = mode === 'rider' ? '/api/login/RiderLogin' : '/api/login/CourierLogin'
  return http.post(path, { phone, password }) as unknown as Promise<LoginResponse>
}

// ---- reference data -----------------------------------------------------
export function fetchWarehouses() {
  return http.get('/api/warehouse/getWarehouse') as unknown as Promise<Warehouse[]>
}

// ---- courier hall -------------------------------------------------------
export function fetchPendingPickup(courierId: number) {
  return http.get(`/api/courier/${courierId}/pending-pickup`) as unknown as Promise<DeliveryOrder[]>
}

export function fetchPendingDelivery(courierId: number) {
  return http.get(`/api/courier/${courierId}/pending-delivery`) as unknown as Promise<DeliveryOrder[]>
}

// ---- courier actions ----------------------------------------------------
export function takePickup(courierId: number, orderId: number) {
  return http.post(`/api/courier/${courierId}/take-pickup/${orderId}`) as unknown as Promise<CourierTask>
}

export function completePickup(taskId: number) {
  return http.put(`/api/courier/task/${taskId}/complete-pickup`) as unknown as Promise<string>
}

export function takeDelivery(courierId: number, orderId: number) {
  return http.post(`/api/courier/${courierId}/take-delivery/${orderId}`) as unknown as Promise<CourierTask>
}

export function completeDelivery(taskId: number) {
  return http.put(`/api/courier/task/${taskId}/complete-delivery`) as unknown as Promise<string>
}

// ---- my tasks -----------------------------------------------------------
export function fetchMyTasks(courierId: number) {
  return http.get(`/api/courier/${courierId}/tasks`) as unknown as Promise<CourierTask[]>
}
