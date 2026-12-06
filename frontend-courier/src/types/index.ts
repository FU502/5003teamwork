// Mirrors the Java entities so the client and server stay readable side by side.

export type OrderStatus =
  | 'WAITING_PICKUP_COURIER'
  | 'PICKING_UP'
  | 'PENDING'
  | 'ACCEPTED'
  | 'WAITING_DELIVERY_COURIER'
  | 'DELIVERING'
  | 'DELIVERED'
  | 'CANCELLED'
  // errand line (member2 order-workflow)
  | 'ERRAND_PENDING'
  | 'ERRAND_ACCEPTED'
  | 'ERRAND_IN_TRANSIT'

export type ErrandType = 'buy' | 'send' | 'collect'

export type TaskType = 'PICKUP_FROM_HOME' | 'DELIVER_TO_HOME'
export type TaskStatus = 'DISPATCHED' | 'COMPLETED'

export interface DeliveryOrder {
  id: number
  userId: number
  businessType: string
  errandType?: ErrandType | null
  pickupCode?: string | null
  pickupAddress: string
  deliveryAddress: string
  pickupRealAddress?: string | null
  pickupLongitude?: number | null
  pickupLatitude?: number | null
  deliveryRealAddress?: string | null
  deliveryLongitude?: number | null
  deliveryLatitude?: number | null
  pickupWarehouseId?: number | null
  deliveryWarehouseId?: number | null
  itemDesc?: string | null
  weightKg?: number | null
  status: OrderStatus
  riderId: number
  expectedFee?: number | null
  createdAt?: string
  updatedAt?: string
  route?: string | null
  nfRoute?: string | null
  currentPosition?: number | null
  nextPosition?: number | null
}

export interface CourierTask {
  id: number
  courierId: number
  orderId: number
  taskType: TaskType
  fromAddress?: string | null
  toAddress?: string | null
  status: TaskStatus
  createdAt?: string
  finishTime?: string | null
}

/** One trunk trip; `orders` is a legacy CSV string such as "12,13". */
export interface DispatchRecord {
  id: number
  riderId: number
  orders: string
  startPosition: number
  endPosition: number
  status: 'DISPATCHED' | 'COMPLETED'
  createdAt?: string
  finishTime?: string | null
}

export interface Warehouse {
  id: number
  name: string
  longitude?: number | null
  latitude?: number | null
  level: number
  parentId?: number | null
}

export interface LoginResponse {
  UserID: number
  token: string
}

/** Pagination envelope returned by /api/orders and /api/orders/errands. */
export interface OrderPage {
  items: DeliveryOrder[]
  page: number
  pageSize: number
  hasMore: boolean
}

/** Only the ordering user receives the errand verification code. */
export interface OrderDetail {
  order: DeliveryOrder
  verifyCode: string | null
}

export interface ApiErrorBody {
  code: number
  data: null
  message: string
}
