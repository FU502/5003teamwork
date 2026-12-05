/**
 * Offline mock adapter.
 *
 * Purpose: the courier UI can be demonstrated / screenshotted without the
 * Spring Boot backend running. It keeps a tiny in-memory state machine that
 * mirrors the real CourierService rules.
 *
 * Limitation (intentional and documented): the trunk relay is skipped, so a
 * completed pickup immediately reappears in the same courier's
 * "waiting for delivery" list. The real backend hands the order to a rider
 * first.
 */
import type { AxiosInstance, AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import type { CourierTask, DeliveryOrder, Warehouse } from '@/types'

const MOCK_COURIER_ID = 3

const warehouses: Warehouse[] = [
  { id: 1, name: '港岛枢纽', longitude: 114.158, latitude: 22.281, level: 1, parentId: null },
  { id: 2, name: '九龙枢纽', longitude: 114.1694, latitude: 22.3193, level: 1, parentId: null },
  { id: 3, name: '中环站', longitude: 114.1582, latitude: 22.2819, level: 2, parentId: 1 },
  { id: 4, name: '铜锣湾站', longitude: 114.185, latitude: 22.28, level: 2, parentId: 1 },
  { id: 5, name: '尖沙咀站', longitude: 114.1722, latitude: 22.2976, level: 2, parentId: 2 },
  { id: 6, name: '旺角站', longitude: 114.169, latitude: 22.317, level: 2, parentId: 2 },
]

function seedOrders(): DeliveryOrder[] {
  return [
    {
      id: 101,
      userId: 1,
      businessType: '1',
      pickupAddress: '中环站',
      deliveryAddress: '铜锣湾站',
      pickupRealAddress: '中环皇后大道中1号',
      pickupLongitude: 114.1582,
      pickupLatitude: 22.2819,
      deliveryRealAddress: '铜锣湾轩尼诗道500号',
      deliveryLongitude: 114.185,
      deliveryLatitude: 22.28,
      pickupWarehouseId: 3,
      deliveryWarehouseId: 4,
      itemDesc: '文件一份',
      weightKg: 5,
      status: 'WAITING_PICKUP_COURIER',
      riderId: -1,
      expectedFee: 30,
      createdAt: '2026-12-05T16:59:01',
      route: '3-1-4',
      nfRoute: '3-1-4',
      currentPosition: 3,
      nextPosition: 1,
    },
    {
      id: 102,
      userId: 1,
      businessType: '0',
      pickupAddress: '中环站',
      deliveryAddress: '尖沙咀站',
      pickupRealAddress: '中环德辅道中88号',
      pickupLongitude: 114.1575,
      pickupLatitude: 22.2825,
      deliveryRealAddress: '尖沙咀弥敦道100号',
      deliveryLongitude: 114.1722,
      deliveryLatitude: 22.2976,
      pickupWarehouseId: 3,
      deliveryWarehouseId: 5,
      itemDesc: '电子配件一箱',
      weightKg: 12,
      status: 'WAITING_PICKUP_COURIER',
      riderId: -1,
      expectedFee: 40,
      createdAt: '2026-12-05T17:02:11',
      route: '3-1-2-5',
      nfRoute: '3-1-2-5',
      currentPosition: 3,
      nextPosition: 1,
    },
    {
      id: 103,
      userId: 1,
      businessType: '1',
      pickupAddress: '旺角站',
      deliveryAddress: '中环站',
      pickupRealAddress: '旺角西洋菜南街20号',
      deliveryRealAddress: '中环士丹利街20号',
      pickupWarehouseId: 6,
      deliveryWarehouseId: 3,
      itemDesc: '药品一袋',
      weightKg: 2,
      status: 'WAITING_DELIVERY_COURIER',
      riderId: 1,
      expectedFee: 30,
      createdAt: '2026-12-05T15:40:00',
      route: '6-2-1-3',
      nfRoute: '3',
      currentPosition: 3,
      nextPosition: null,
    },
    {
      id: 104,
      userId: 1,
      businessType: '0',
      pickupAddress: '铜锣湾站',
      deliveryAddress: '中环站',
      pickupRealAddress: '铜锣湾怡和街30号',
      deliveryRealAddress: '中环干诺道中8号',
      pickupWarehouseId: 4,
      deliveryWarehouseId: 3,
      itemDesc: '衣服两件',
      weightKg: 3,
      status: 'WAITING_DELIVERY_COURIER',
      riderId: 2,
      expectedFee: 20,
      createdAt: '2026-12-05T16:10:00',
      route: '4-1-3',
      nfRoute: '3',
      currentPosition: 3,
      nextPosition: null,
    },
  ]
}

let orders = seedOrders()
let tasks: CourierTask[] = []
let nextTaskId = 1

function delay(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

function respond<T>(config: InternalAxiosRequestConfig, data: T, status = 200): AxiosResponse<T> {
  return { data, status, statusText: 'OK', headers: {}, config }
}

function fail(config: InternalAxiosRequestConfig, message: string, status = 400): never {
  const error = new Error(message) as Error & {
    isAxiosError: boolean
    response: unknown
  }
  error.isAxiosError = true
  error.response = {
    status,
    data: { code: status, data: null, message },
    headers: {},
    config,
  }
  throw error
}

function nowIso() {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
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

    await delay(250)

    if (method === 'post' && url === '/api/login/CourierLogin') {
      if (!payload?.phone || !payload?.password) return fail(config, '手机号和密码不能为空')
      return respond(config, { UserID: MOCK_COURIER_ID, token: 'mock-token', phone: payload.phone })
    }

    if (method === 'get' && url === '/api/warehouse/getWarehouse') {
      return respond(config, warehouses)
    }

    let match = url.match(/^\/api\/courier\/(\d+)\/pending-pickup$/)
    if (method === 'get' && match) {
      return respond(
        config,
        orders.filter(
          (o) => o.status === 'WAITING_PICKUP_COURIER' && o.pickupWarehouseId === Number(match![1]),
        ),
      )
    }

    match = url.match(/^\/api\/courier\/(\d+)\/pending-delivery$/)
    if (method === 'get' && match) {
      return respond(
        config,
        orders.filter(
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
      const order = orders.find((o) => o.id === Number(match![2]))
      if (!order) return fail(config, '订单不存在')
      if (order.status !== 'WAITING_PICKUP_COURIER') return fail(config, '该订单当前不可取件')
      order.status = 'PICKING_UP'
      return respond(config, makeTask(order, 'PICKUP_FROM_HOME'))
    }

    match = url.match(/^\/api\/courier\/(\d+)\/take-delivery\/(\d+)$/)
    if (method === 'post' && match) {
      const order = orders.find((o) => o.id === Number(match![2]))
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
      const order = orders.find((o) => o.id === task.orderId)
      if (order) {
        // mock shortcut: trunk relay skipped, hand over to this station directly
        order.status = 'WAITING_DELIVERY_COURIER'
        order.deliveryWarehouseId = MOCK_COURIER_ID
        order.currentPosition = MOCK_COURIER_ID
        order.nextPosition = null
        order.nfRoute = String(MOCK_COURIER_ID)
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
      const order = orders.find((o) => o.id === task.orderId)
      if (order) order.status = 'DELIVERED'
      return respond(config, '订单已送达')
    }

    return fail(config, `mock 未实现该接口: ${method.toUpperCase()} ${url}`, 404)
  }
}
