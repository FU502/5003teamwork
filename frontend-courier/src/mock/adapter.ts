/**
 * Offline mock adapter.
 *
 * Lets the courier/rider UI be demonstrated without the Spring Boot backend.
 * It mirrors the two lines that the app talks to:
 *   - courier line : /api/courier/**  (logistics last mile, businessType "0")
 *   - errand line  : /api/orders/errands/**  (businessType "1", verify code)
 *
 * Limitations (intentional, documented):
 *   - the trunk relay is skipped: a completed pickup appears directly in the
 *     delivery list of the same courier;
 *   - the errand verify code is not checked: any 4 digits are accepted.
 */
import type { AxiosInstance, AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import type { CourierTask, DeliveryOrder, OrderPage, Warehouse } from '@/types'

const MOCK_COURIER_ID = 3
const MOCK_RIDER_ID = 1
const MOCK_USER_ID = 1

const warehouses: Warehouse[] = [
  { id: 1, name: '港岛枢纽', longitude: 114.158, latitude: 22.281, level: 1, parentId: null },
  { id: 2, name: '九龙枢纽', longitude: 114.1694, latitude: 22.3193, level: 1, parentId: null },
  { id: 3, name: '中环站', longitude: 114.1582, latitude: 22.2819, level: 2, parentId: 1 },
  { id: 4, name: '铜锣湾站', longitude: 114.185, latitude: 22.28, level: 2, parentId: 1 },
  { id: 5, name: '尖沙咀站', longitude: 114.1722, latitude: 22.2976, level: 2, parentId: 2 },
  { id: 6, name: '旺角站', longitude: 114.169, latitude: 22.317, level: 2, parentId: 2 },
]

function baseOrder(patch: Partial<DeliveryOrder>): DeliveryOrder {
  return {
    id: 0,
    userId: MOCK_USER_ID,
    businessType: '0',
    pickupAddress: '中环站',
    deliveryAddress: '铜锣湾站',
    pickupRealAddress: '中环皇后大道中1号',
    deliveryRealAddress: '铜锣湾轩尼诗道500号',
    itemDesc: '文件一份',
    weightKg: 5,
    status: 'WAITING_PICKUP_COURIER',
    riderId: -1,
    expectedFee: 30,
    createdAt: '2026-12-05T16:59:01',
    ...patch,
  } as DeliveryOrder
}

let courierOrders: DeliveryOrder[] = [
  baseOrder({
    id: 101,
    businessType: '0',
    pickupRealAddress: '中环皇后大道中1号',
    pickupWarehouseId: 3,
    deliveryAddress: '铜锣湾站',
    deliveryWarehouseId: 4,
    status: 'WAITING_PICKUP_COURIER',
  }),
  baseOrder({
    id: 102,
    businessType: '0',
    pickupRealAddress: '中环德辅道中88号',
    pickupWarehouseId: 3,
    deliveryAddress: '尖沙咀站',
    deliveryWarehouseId: 5,
    itemDesc: '电子配件一箱',
    weightKg: 12,
    expectedFee: 40,
  }),
  baseOrder({
    id: 103,
    businessType: '0',
    pickupAddress: '旺角站',
    pickupRealAddress: '旺角西洋菜南街20号',
    deliveryAddress: '中环站',
    deliveryRealAddress: '中环士丹利街20号',
    deliveryWarehouseId: 3,
    status: 'WAITING_DELIVERY_COURIER',
  }),
]

let errands: DeliveryOrder[] = [
  baseOrder({
    id: 201,
    businessType: '1',
    errandType: 'send',
    pickupCode: '轻拿轻放',
    itemDesc: '合同文件',
    status: 'ERRAND_PENDING',
    pickupAddress: '中环皇后大道中1号',
    deliveryAddress: '铜锣湾轩尼诗道500号',
    expectedFee: undefined,
    weightKg: undefined,
  }),
  baseOrder({
    id: 202,
    businessType: '1',
    errandType: 'buy',
    pickupCode: '便利店买咖啡',
    itemDesc: '两杯美式',
    status: 'ERRAND_PENDING',
    pickupAddress: '中环街市',
    deliveryAddress: '中环皇后大道中1号',
    expectedFee: undefined,
    weightKg: undefined,
  }),
]

let tasks: CourierTask[] = []
let nextTaskId = 1

function delay(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

function respond<T>(config: InternalAxiosRequestConfig, data: T, status = 200): AxiosResponse<T> {
  return { data, status, statusText: 'OK', headers: {}, config }
}

function fail(config: InternalAxiosRequestConfig, message: string, status = 400): never {
  const error = new Error(message) as Error & { isAxiosError: boolean; response: unknown }
  error.isAxiosError = true
  error.response = { status, data: { code: status, data: null, message }, headers: {}, config }
  throw error
}

function nowIso() {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

function page<T>(items: T[]): OrderPage {
  return { items: items as unknown as DeliveryOrder[], page: 1, pageSize: 20, hasMore: false }
}

function makeTask(order: DeliveryOrder, taskType: CourierTask['taskType']): CourierTask {
  const task: CourierTask = {
    id: nextTaskId++,
    courierId: MOCK_COURIER_ID,
    orderId: order.id,
    taskType,
    fromAddress: taskType === 'PICKUP_FROM_HOME' ? order.pickupRealAddress : order.pickupAddress,
    toAddress: taskType === 'PICKUP_FROM_HOME' ? order.pickupAddress : order.deliveryRealAddress,
    status: 'DISPATCHED',
    createdAt: nowIso(),
    finishTime: null,
  }
  tasks.push(task)
  return task
}

export function installMock(instance: AxiosInstance) {
  instance.defaults.adapter = async (config: InternalAxiosRequestConfig) => {
    const method = (config.method ?? 'get').toLowerCase()
    const url = config.url ?? ''
    const payload =
      typeof config.data === 'string' && config.data.length > 0 ? JSON.parse(config.data) : config.data

    await delay(220)

    // ---- auth --------------------------------------------------------
    if (method === 'post' && (url === '/api/login/CourierLogin' || url === '/api/login/RiderLogin')) {
      if (!payload?.phone || !payload?.password) return fail(config, '手机号和密码不能为空')
      const isRider = url.endsWith('RiderLogin')
      return respond(config, {
        UserID: isRider ? MOCK_RIDER_ID : MOCK_COURIER_ID,
        token: isRider ? 'mock-rider-token' : 'mock-courier-token',
      })
    }

    if (method === 'get' && url === '/api/warehouse/getWarehouse') {
      return respond(config, warehouses)
    }

    // ---- courier line ------------------------------------------------
    let match = url.match(/^\/api\/courier\/(\d+)\/pending-pickup$/)
    if (method === 'get' && match) {
      return respond(
        config,
        courierOrders.filter(
          (o) => o.status === 'WAITING_PICKUP_COURIER' && o.pickupWarehouseId === Number(match![1]),
        ),
      )
    }

    match = url.match(/^\/api\/courier\/(\d+)\/pending-delivery$/)
    if (method === 'get' && match) {
      return respond(
        config,
        courierOrders.filter(
          (o) => o.status === 'WAITING_DELIVERY_COURIER' && o.deliveryWarehouseId === Number(match![1]),
        ),
      )
    }

    match = url.match(/^\/api\/courier\/(\d+)\/tasks$/)
    if (method === 'get' && match) {
      return respond(
        config,
        tasks.filter((t) => t.courierId === Number(match![1]) && t.status === 'DISPATCHED'),
      )
    }

    match = url.match(/^\/api\/courier\/(\d+)\/take-pickup\/(\d+)$/)
    if (method === 'post' && match) {
      const order = courierOrders.find((o) => o.id === Number(match![2]))
      if (!order) return fail(config, '订单不存在')
      if (order.status !== 'WAITING_PICKUP_COURIER') return fail(config, '该订单当前不可取件')
      order.status = 'PICKING_UP'
      return respond(config, makeTask(order, 'PICKUP_FROM_HOME'))
    }

    match = url.match(/^\/api\/courier\/(\d+)\/take-delivery\/(\d+)$/)
    if (method === 'post' && match) {
      const order = courierOrders.find((o) => o.id === Number(match![2]))
      if (!order) return fail(config, '订单不存在')
      if (order.status !== 'WAITING_DELIVERY_COURIER') return fail(config, '该订单当前不可配送')
      order.status = 'DELIVERING'
      return respond(config, makeTask(order, 'DELIVER_TO_HOME'))
    }

    match = url.match(/^\/api\/courier\/task\/(\d+)\/complete-pickup$/)
    if (method === 'put' && match) {
      const task = tasks.find((t) => t.id === Number(match![1]))
      if (!task) return fail(config, '任务不存在')
      if (task.status === 'COMPLETED') return fail(config, '该任务已完成，请勿重复操作')
      task.status = 'COMPLETED'
      task.finishTime = nowIso()
      const order = courierOrders.find((o) => o.id === task.orderId)
      if (order) {
        order.status = 'WAITING_DELIVERY_COURIER'
        order.deliveryWarehouseId = MOCK_COURIER_ID
      }
      return respond(config, '取件完成')
    }

    match = url.match(/^\/api\/courier\/task\/(\d+)\/complete-delivery$/)
    if (method === 'put' && match) {
      const task = tasks.find((t) => t.id === Number(match![1]))
      if (!task) return fail(config, '任务不存在')
      if (task.status === 'COMPLETED') return fail(config, '该任务已完成，请勿重复操作')
      task.status = 'COMPLETED'
      task.finishTime = nowIso()
      const order = courierOrders.find((o) => o.id === task.orderId)
      if (order) order.status = 'DELIVERED'
      return respond(config, '订单已送达')
    }

    // ---- errand line --------------------------------------------------
    if (method === 'get' && url === '/api/orders/errands') {
      const scope = (config.params?.scope as string) ?? 'available'
      const items =
        scope === 'mine'
          ? errands.filter((o) => o.riderId === MOCK_RIDER_ID && o.status !== 'ERRAND_PENDING')
          : errands.filter((o) => o.status === 'ERRAND_PENDING')
      return respond(config, page(items))
    }

    match = url.match(/^\/api\/orders\/errands\/(\d+)\/claim$/)
    if (method === 'post' && match) {
      const order = errands.find((o) => o.id === Number(match![1]))
      if (!order) return fail(config, '订单不存在')
      if (order.status !== 'ERRAND_PENDING') return fail(config, '订单当前状态不允许该操作', 409)
      order.status = 'ERRAND_ACCEPTED'
      order.riderId = MOCK_RIDER_ID
      return respond(config, order)
    }

    match = url.match(/^\/api\/orders\/errands\/(\d+)\/pickup$/)
    if (method === 'put' && match) {
      const order = errands.find((o) => o.id === Number(match![1]))
      if (!order) return fail(config, '订单不存在')
      if (order.status !== 'ERRAND_ACCEPTED') return fail(config, '订单当前状态不允许该操作', 409)
      order.status = 'ERRAND_IN_TRANSIT'
      return respond(config, order)
    }

    match = url.match(/^\/api\/orders\/errands\/(\d+)\/deliver$/)
    if (method === 'put' && match) {
      const order = errands.find((o) => o.id === Number(match![1]))
      if (!order) return fail(config, '订单不存在')
      if (order.status !== 'ERRAND_IN_TRANSIT') return fail(config, '订单当前状态不允许该操作', 409)
      const code = payload?.verifyCode
      if (!code || !/^\d{4}$/.test(code)) return fail(config, '核销码错误')
      order.status = 'DELIVERED'
      return respond(config, order)
    }

    return fail(config, `mock 未实现该接口: ${method.toUpperCase()} ${url}`, 404)
  }
}
