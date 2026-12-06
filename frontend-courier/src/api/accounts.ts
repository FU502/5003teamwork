import { http } from './http'
import type { Warehouse } from '@/types'

export interface RegisterPayload {
  phone: string
  password: string
  name?: string
  /** Station name, must match warehouse.name exactly. */
  position: string
}

/** Errand riders and last-mile couriers share the same request shape. */
export function registerRider(payload: RegisterPayload) {
  return http.post('/api/register/RiderRegister', payload)
}

export function registerCourier(payload: RegisterPayload) {
  return http.post('/api/register/CourierRegister', payload)
}

export function fetchStations() {
  return http.get('/api/warehouse/getWarehouse') as unknown as Promise<Warehouse[]>
}
