/**
 * Test data helpers.
 *
 * The suite must run against any seeded database (the team re-seeds it with
 * db/generate_seed.py), so nothing here hard-codes ids or station names.
 * Every test registers its own accounts through the public API and resolves
 * stations from /api/warehouse/getWarehouse.
 */

const API = process.env.API_BASE ?? 'http://localhost:8080'
export const TEST_PASSWORD = 'Demo5003!'

export interface Session {
  id: number
  token: string
}

interface Warehouse {
  id: number
  name: string
  level: number
  longitude: number | null
  latitude: number | null
}

interface DeliveryOrder {
  id: number
  status: string
  currentPosition: number | null
  pickupAddress: string
  deliveryAddress: string
  pickupWarehouseId: number | null
  deliveryWarehouseId: number | null
}

let phoneSeq = 0

/** 13-digit unique phone matching the backend's [0-9]{6,19} rule. */
function uniquePhone(prefix: string): string {
  const tail = String(Date.now()).slice(-9)
  const seq = String(phoneSeq++).padStart(2, '0')
  return `${prefix}${tail}${seq}`
}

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

// ---- accounts -----------------------------------------------------------

async function login(role: 'user' | 'rider' | 'courier', phone: string): Promise<Session> {
  const endpoint = role === 'user' ? 'UserLogin' : role === 'rider' ? 'RiderLogin' : 'CourierLogin'
  const res = await call<{ UserID: number; token: string }>(`/api/login/${endpoint}`, {
    method: 'POST',
    body: { phone, password: TEST_PASSWORD },
  })
  return { id: res.UserID, token: res.token }
}

export interface Account extends Session {
  phone: string
}

async function registerUser(): Promise<Account> {
  const phone = uniquePhone('15')
  await call('/api/register/UserRegister', {
    method: 'POST',
    body: { phone, password: TEST_PASSWORD, name: 'E2E User' },
  })
  return { phone, ...(await login('user', phone)) }
}

async function registerRider(position: string): Promise<Account> {
  const phone = uniquePhone('16')
  await call('/api/register/RiderRegister', {
    method: 'POST',
    body: { phone, password: TEST_PASSWORD, name: 'E2E Rider', position },
  })
  return { phone, ...(await login('rider', phone)) }
}

async function registerCourier(position: string): Promise<Account> {
  const phone = uniquePhone('17')
  await call('/api/register/CourierRegister', {
    method: 'POST',
    body: { phone, password: TEST_PASSWORD, name: 'E2E Courier', position },
  })
  return { phone, ...(await login('courier', phone)) }
}

// ---- warehouses ---------------------------------------------------------

async function warehouses(): Promise<Warehouse[]> {
  return call<Warehouse[]>('/api/warehouse/getWarehouse')
}

function stationByName(list: Warehouse[], name: string): Warehouse {
  const found = list.find((w) => w.name === name)
  if (!found) throw new Error(`warehouse ${name} not found`)
  return found
}

function stationById(list: Warehouse[], id: number): Warehouse {
  const found = list.find((w) => w.id === id)
  if (!found) throw new Error(`warehouse id ${id} not found`)
  return found
}

/** Two distinct leaf stations, so the route needs the trunk. */
async function twoLeafStations(): Promise<[Warehouse, Warehouse]> {
  const leaves = (await warehouses()).filter((w) => w.level >= 2)
  if (leaves.length < 2) throw new Error('need at least two leaf stations in the seed data')
  return [leaves[0], leaves[1]]
}

// ---- orders -------------------------------------------------------------

async function createOrder(
  user: Account,
  businessType: '0' | '1',
  pickup: Warehouse,
  delivery: Warehouse,
  extra: Record<string, unknown> = {},
): Promise<DeliveryOrder> {
  return call<DeliveryOrder>('/api/orders/createOrder', {
    method: 'POST',
    token: user.token,
    body: {
      businessType,
      itemDesc: 'Sample parcel',
      pickupRealAddress: `${pickup.name} pickup point`,
      pickupLongitude: pickup.longitude,
      pickupLatitude: pickup.latitude,
      deliveryRealAddress: `${delivery.name} drop-off point`,
      deliveryLongitude: delivery.longitude,
      deliveryLatitude: delivery.latitude,
      ...extra,
    },
  })
}

async function orderDetail(user: Account, orderId: number) {
  return call<{ order: DeliveryOrder; verifyCode: string | null }>(`/api/orders/${orderId}`, {
    token: user.token,
  })
}

// ---- logistics preparation ---------------------------------------------

export interface PreparedOrder {
  orderId: number
  phone: string
}

/** A logistics order waiting for a courier at its pickup station. */
export async function preparePendingPickupOrder(): Promise<PreparedOrder> {
  const [pickup, delivery] = await twoLeafStations()
  const user = await registerUser()
  const order = await createOrder(user, '0', pickup, delivery, { weightKg: 5 })
  const courier = await registerCourier(order.pickupAddress)
  return { orderId: order.id, phone: courier.phone }
}

/**
 * A logistics order that already passed the trunk and waits for a courier at
 * the destination station. Each hop registers a fresh rider at the station the
 * order currently sits in, so no id/station assumptions are needed.
 */
export async function preparePendingDeliveryOrder(): Promise<PreparedOrder> {
  const [pickup, delivery] = await twoLeafStations()
  const user = await registerUser()
  const order = await createOrder(user, '0', pickup, delivery, { weightKg: 5 })

  const pickupCourier = await registerCourier(order.pickupAddress)
  const task = await call<{ id: number }>(
    `/api/courier/${pickupCourier.id}/take-pickup/${order.id}`,
    { method: 'POST', token: pickupCourier.token },
  )
  await call(`/api/courier/task/${task.id}/complete-pickup`, {
    method: 'PUT',
    token: pickupCourier.token,
  })

  const all = await warehouses()
  for (let hop = 0; hop < 6; hop++) {
    const { order: current } = await orderDetail(user, order.id)
    if (current.status === 'WAITING_DELIVERY_COURIER') break
    if (current.status !== 'PENDING' || current.currentPosition === null) {
      throw new Error(`unexpected order state ${current.status} while relaying`)
    }
    const station = stationById(all, current.currentPosition)
    const rider = await registerRider(station.name)
    const dispatch = await call<{ id: number }>(
      `/api/orders/dispatch-batch?riderId=${rider.id}`,
      { method: 'POST', token: rider.token, body: [order.id] },
    )
    await call(`/api/orders/dispatch/${dispatch.id}/deliver`, {
      method: 'PUT',
      token: rider.token,
    })
  }

  const { order: finalOrder } = await orderDetail(user, order.id)
  if (finalOrder.status !== 'WAITING_DELIVERY_COURIER') {
    throw new Error(`order ${order.id} never reached WAITING_DELIVERY_COURIER`)
  }

  const deliveryCourier = await registerCourier(finalOrder.deliveryAddress)
  return { orderId: order.id, phone: deliveryCourier.phone }
}

// ---- errand preparation -------------------------------------------------

export interface PreparedErrand {
  orderId: number
  verifyCode: string
  phone: string
  rider: Account
}

export async function prepareErrandOrder(): Promise<PreparedErrand> {
  const [pickup, delivery] = await twoLeafStations()
  const user = await registerUser()
  const order = await createOrder(user, '1', pickup, delivery, {
    errandType: 'send',
    pickupCode: 'Handle with care',
  })
  const detail = await orderDetail(user, order.id)
  if (!detail.verifyCode) throw new Error('backend did not return a verify code')

  const rider = await registerRider(pickup.name)
  return { orderId: order.id, verifyCode: detail.verifyCode, phone: rider.phone, rider }
}

// ---- trunk preparation --------------------------------------------------

export interface PreparedTrunk {
  orderId: number
  phone: string
  /** Immediate next station of the order (the trunk API matches nextPosition). */
  nextStation: string
  /** Final delivery station of the order. */
  finalStation: string
}

/**
 * A logistics order that already left the pickup station and waits for a trunk
 * rider to carry it to the next station.
 */
export async function prepareTrunkOrder(): Promise<PreparedTrunk> {
  const [pickup, delivery] = await twoLeafStations()
  const user = await registerUser()
  const order = await createOrder(user, '0', pickup, delivery, { weightKg: 5 })

  const courier = await registerCourier(order.pickupAddress)
  const task = await call<{ id: number }>(`/api/courier/${courier.id}/take-pickup/${order.id}`, {
    method: 'POST',
    token: courier.token,
  })
  await call(`/api/courier/task/${task.id}/complete-pickup`, {
    method: 'PUT',
    token: courier.token,
  })

  const rider = await registerRider(order.pickupAddress)
  const { order: current } = await orderDetail(user, order.id)
  const all = await warehouses()
  const nextStation = current.nextPosition
    ? stationById(all, current.nextPosition).name
    : order.deliveryAddress
  return { orderId: order.id, phone: rider.phone, nextStation, finalStation: order.deliveryAddress }
}
