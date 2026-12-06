import { http } from './http'
import type { DeliveryOrder, DispatchRecord } from '@/types'

/**
 * Trunk relay: a rider carries one or several orders one station forward, then
 * hands them over. Orders are batched only when they share the same next stop.
 */
export function availableTrunkOrders(riderId: number, destWarehouseName: string) {
  return http.get(`/api/orders/rider/${riderId}/available`, {
    params: { destWarehouseName },
  }) as unknown as Promise<DeliveryOrder[]>
}

export function takeTrunkOrders(riderId: number, orderIds: number[]) {
  return http.post(`/api/orders/dispatch-batch?riderId=${riderId}`, orderIds) as unknown as Promise<DispatchRecord>
}

/** Expected to fail when the rider has no trip; the caller handles it. */
export function currentDispatch(riderId: number) {
  return http.get(`/api/orders/rider/${riderId}/current-dispatch`, {
    silent: true,
  } as never) as unknown as Promise<DispatchRecord>
}

export function deliverDispatch(dispatchId: number) {
  return http.put(`/api/orders/dispatch/${dispatchId}/deliver`) as unknown as Promise<string>
}
