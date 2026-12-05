/**
 * Test data helpers.
 *
 * Each test builds its own order by driving the real backend through its
 * public HTTP API (no direct SQL), so the suite doubles as an API smoke test.
 */

const API = process.env.API_BASE ?? 'http://localhost:8080'

interface Warehouse {
  id: number
  name: string
}

interface DeliveryOrder {
  id: number
  status: string
}

async function call<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${API}${path}`, {
    ...init,
    headers: { 'Content-Type': 'application/json', ...(init?.headers ?? {}) },
  })
  const text = await res.text()
  if (!res.ok) {
    throw new Error(`API ${path} failed (${res.status}): ${text}`)
  }
  if (!text) return null as T
  try {
    return JSON.parse(text) as T
  } catch {
    // several courier actions answer with a plain Chinese sentence
    return text as unknown as T
  }
}

export function listWarehouses(): Promise<Warehouse[]> {
  return call<Warehouse[]>('/api/warehouse/getWarehouse')
}

/** Coordinates sitting next to the 中环站 / 铜锣湾站 seed rows. */
const PICKUP_POINT = { lon: 114.1582, lat: 22.2819 }
const DELIVERY_POINT = { lon: 114.185, lat: 22.28 }

export async function createErrandOrder(): Promise<number> {
  const user = await call<{ UserID: number }>('/api/login/UserLogin', {
    method: 'POST',
    body: JSON.stringify({ phone: '13800138000', password: '123456' }),
  })

  const order = await call<{ id: number }>('/api/orders/createOrder', {
    method: 'POST',
    body: JSON.stringify({
      userId: user.UserID,
      businessType: '1',
      pickupRealAddress: '中环皇后大道中1号',
      pickupLongitude: PICKUP_POINT.lon,
      pickupLatitude: PICKUP_POINT.lat,
      deliveryRealAddress: '铜锣湾轩尼诗道500号',
      deliveryLongitude: DELIVERY_POINT.lon,
      deliveryLatitude: DELIVERY_POINT.lat,
      itemDesc: 'E2E 测试文件',
      weightKg: 5,
    }),
  })
  return order.id
}

/** A fresh order waiting for the 中环站 courier to pick it up. */
export function preparePendingPickupOrder(): Promise<number> {
  return createErrandOrder()
}

/**
 * Drives one order all the way to WAITING_DELIVERY_COURIER at 铜锣湾站 (id 4).
 *
 * Rider ids are stable in the seed: rider 1 -> station 1, 2 -> 2, 3 -> 3.
 * For the 3-1-4 route the trunk needs three hops: 3->1, then a hop that keeps
 * the order at station 1 (see the nextPosition defect reported to the team),
 * then 1->4 which hands over to the last-mile courier.
 */
export async function preparePendingDeliveryOrder(): Promise<number> {
  const orderId = await createErrandOrder()

  const task = await call<{ id: number }>(`/api/courier/3/take-pickup/${orderId}`, { method: 'POST' })
  await call(`/api/courier/task/${task.id}/complete-pickup`, { method: 'PUT' })

  const riderSequence = [3, 1, 1]
  for (const riderId of riderSequence) {
    const dispatch = await call<{ id: number }>(`/api/orders/dispatch-batch?riderId=${riderId}`, {
      method: 'POST',
      body: JSON.stringify([orderId]),
    })
    await call(`/api/orders/dispatch/${dispatch.id}/deliver`, { method: 'PUT' })

    const pending = await call<DeliveryOrder[]>('/api/courier/4/pending-delivery')
    if (pending.some((o) => o.id === orderId)) {
      return orderId
    }
  }

  throw new Error(`order ${orderId} never reached WAITING_DELIVERY_COURIER`)
}
