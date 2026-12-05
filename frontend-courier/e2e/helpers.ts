/**
 * Test data helpers.
 *
 * Every test builds its own order by driving the real backend through its
 * public HTTP API (no direct SQL). The backend now requires a JWT on the
 * order/courier routes, so this module keeps a tiny token cache.
 */

const API = process.env.API_BASE ?? 'http://localhost:8080'

export type Role = 'user' | 'rider' | 'courier'

export interface Session {
  id: number
  token: string
}

const CACHE = new Map<string, Session>()

async function call<T>(
  path: string,
  options: { method?: string; body?: unknown; token?: string } = {},
): Promise<T> {
  const { method = 'GET', body, token } = options
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`

  const res = await fetch(`${API}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const text = await res.text()
  if (!res.ok) {
    throw new Error(`API ${method} ${path} failed (${res.status}): ${text}`)
  }
  if (!text) return null as T
  try {
    return JSON.parse(text) as T
  } catch {
    return text as unknown as T
  }
}

/** Seeded accounts (see db/README.md for how they are created). */
const PHONES: Record<Role, string> = {
  user: '13800138000',
  rider: '13700137001', // 九龙枢纽 rider, id 2 - reserved for errand tests
  courier: '13900139002', // 中环站 courier, id 3
}

export async function login(role: Role, phone?: string): Promise<Session> {
  const key = phone ?? PHONES[role]
  const cached = CACHE.get(key)
  if (cached) return cached

  const endpoint =
    role === 'user' ? 'UserLogin' : role === 'rider' ? 'RiderLogin' : 'CourierLogin'
  const res = await call<{ UserID: number; token: string }>(`/api/login/${endpoint}`, {
    method: 'POST',
    body: { phone: key, password: '123456' },
  })
  const session = { id: res.UserID, token: res.token }
  CACHE.set(key, session)
  return session
}

// ---- orders -------------------------------------------------------------

const PICKUP_POINT = { lon: 114.1582, lat: 22.2819 } // next to 中环站
const DELIVERY_POINT = { lon: 114.185, lat: 22.28 } // next to 铜锣湾站

export async function createLogisticsOrder(): Promise<number> {
  const user = await login('user')
  const order = await call<{ id: number }>('/api/orders/createOrder', {
    method: 'POST',
    token: user.token,
    body: {
      businessType: '0',
      weightKg: 5,
      itemDesc: 'E2E 物流件',
      pickupRealAddress: '中环德辅道中88号',
      pickupLongitude: PICKUP_POINT.lon,
      pickupLatitude: PICKUP_POINT.lat,
      deliveryRealAddress: '铜锣湾轩尼诗道500号',
      deliveryLongitude: DELIVERY_POINT.lon,
      deliveryLatitude: DELIVERY_POINT.lat,
    },
  })
  return order.id
}

export async function createErrandOrder(): Promise<{ orderId: number; verifyCode: string }> {
  const user = await login('user')
  const order = await call<{ id: number }>('/api/orders/createOrder', {
    method: 'POST',
    token: user.token,
    body: {
      businessType: '1',
      errandType: 'send',
      pickupCode: '轻拿轻放',
      itemDesc: 'E2E 跑腿件',
      pickupRealAddress: '中环皇后大道中1号',
      pickupLongitude: PICKUP_POINT.lon,
      pickupLatitude: PICKUP_POINT.lat,
      deliveryRealAddress: '铜锣湾轩尼诗道500号',
      deliveryLongitude: DELIVERY_POINT.lon,
      deliveryLatitude: DELIVERY_POINT.lat,
    },
  })
  const detail = await call<{ verifyCode: string }>(`/api/orders/${order.id}`, {
    token: user.token,
  })
  return { orderId: order.id, verifyCode: detail.verifyCode }
}

// ---- logistics preparation ---------------------------------------------

/** Fresh logistics order waiting for the 中环站 courier. */
export function preparePendingPickupOrder(): Promise<number> {
  return createLogisticsOrder()
}

/**
 * Drives a logistics order to WAITING_DELIVERY_COURIER at 铜锣湾站 (id 4).
 *
 * Route for 中环 -> 铜锣湾 is 3-1-4, so two trunk hops are needed:
 *   rider at station 3 (id 3) : 3 -> 1
 *   rider at station 1 (id 1) : 1 -> 4
 * The helper stops as soon as the order shows up for courier 4.
 */
export async function preparePendingDeliveryOrder(): Promise<number> {
  const orderId = await createLogisticsOrder()
  const courier4 = await login('courier', '13900139003') // 铜锣湾站
  const courier3 = await login('courier', '13900139002') // 中环站
  const riderAtPickup = await login('rider', '13700137000') // 中环站, id 1
  const riderAtHub = await login('rider', '13700137002') // 港岛枢纽, id 3

  const task = await call<{ id: number }>(`/api/courier/${courier3.id}/take-pickup/${orderId}`, {
    method: 'POST',
    token: courier3.token,
  })
  await call(`/api/courier/task/${task.id}/complete-pickup`, {
    method: 'PUT',
    token: courier3.token,
  })

  for (const rider of [riderAtPickup, riderAtHub]) {
    const dispatch = await call<{ id: number }>(
      `/api/orders/dispatch-batch?riderId=${rider.id}`,
      { method: 'POST', token: rider.token, body: [orderId] },
    )
    await call(`/api/orders/dispatch/${dispatch.id}/deliver`, {
      method: 'PUT',
      token: rider.token,
    })
  }

  const pending = await call<Array<{ id: number }>>(`/api/courier/${courier4.id}/pending-delivery`, {
    token: courier4.token,
  })
  if (!pending.some((o) => o.id === orderId)) {
    throw new Error(`order ${orderId} never reached WAITING_DELIVERY_COURIER`)
  }
  return orderId
}
