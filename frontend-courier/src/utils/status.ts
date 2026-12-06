import type { OrderStatus, TaskType } from '@/types'

type TagType = 'primary' | 'success' | 'warning' | 'danger' | 'info'

interface StatusMeta {
  label: string
  type: TagType
}

// Eight logistics states + three errand states. Labels are English so the
// rider app matches the customer-facing frontend.
const ORDER_STATUS: Record<OrderStatus, StatusMeta> = {
  WAITING_PICKUP_COURIER: { label: 'Waiting for pickup', type: 'warning' },
  PICKING_UP: { label: 'Picking up', type: 'primary' },
  PENDING: { label: 'Waiting for trunk', type: 'info' },
  ACCEPTED: { label: 'In trunk transit', type: 'primary' },
  WAITING_DELIVERY_COURIER: { label: 'Waiting for delivery', type: 'warning' },
  DELIVERING: { label: 'Delivering', type: 'primary' },
  DELIVERED: { label: 'Delivered', type: 'success' },
  CANCELLED: { label: 'Cancelled', type: 'danger' },
  ERRAND_PENDING: { label: 'Pending', type: 'warning' },
  ERRAND_ACCEPTED: { label: 'Accepted', type: 'primary' },
  ERRAND_IN_TRANSIT: { label: 'In transit', type: 'primary' },
}

export function orderStatusMeta(status: string): StatusMeta {
  return ORDER_STATUS[status as OrderStatus] ?? { label: status || 'Unknown', type: 'info' }
}

export function businessTypeLabel(type?: string | null): string {
  if (type === '1' || type === 'ERRAND') return 'Errand'
  if (type === '0' || type === 'LOGISTICS') return 'Logistics'
  return 'Unknown'
}

export function businessTypeTag(type?: string | null): TagType {
  return type === '1' || type === 'ERRAND' ? 'primary' : 'success'
}

/** Courier task type: pickup from customer / deliver to customer. */
export function taskTypeLabel(type: TaskType | string): string {
  return type === 'PICKUP_FROM_HOME' ? 'Pickup from customer' : 'Deliver to customer'
}

export function taskActionLabel(type: TaskType | string): string {
  return type === 'PICKUP_FROM_HOME' ? 'Complete pickup' : 'Confirm delivery'
}

/** buy = Buy for me, send = Send for me, collect = Collect for me */
export function errandTypeLabel(type?: string | null): string {
  switch (type) {
    case 'buy':
      return 'Buy'
    case 'send':
      return 'Send'
    case 'collect':
      return 'Collect'
    default:
      return 'Errand'
  }
}

export function formatMoney(value?: number | null): string {
  if (value === null || value === undefined) return '--'
  return `HK$ ${Number(value).toFixed(2)}`
}

export function formatTime(value?: string | null): string {
  if (!value) return '--'
  // Backend returns LocalDateTime without a zone, e.g. 2026-12-05T16:59:01.93
  const parsed = new Date(value)
  if (Number.isNaN(parsed.getTime())) return value
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(parsed.getMonth() + 1)}-${pad(parsed.getDate())} ${pad(parsed.getHours())}:${pad(parsed.getMinutes())}`
}
