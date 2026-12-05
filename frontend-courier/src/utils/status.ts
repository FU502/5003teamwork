import type { OrderStatus, TaskType } from '@/types'

type TagType = 'primary' | 'success' | 'warning' | 'danger' | 'info'

interface StatusMeta {
  label: string
  type: TagType
}

// The backend uses eight order states; the courier only acts on four of them,
// but the tag map keeps every value readable in case an order is shown mid-flow.
const ORDER_STATUS: Record<OrderStatus, StatusMeta> = {
  WAITING_PICKUP_COURIER: { label: '待上门取件', type: 'warning' },
  PICKING_UP: { label: '取件中', type: 'primary' },
  PENDING: { label: '待干线接单', type: 'info' },
  ACCEPTED: { label: '干线运输中', type: 'primary' },
  WAITING_DELIVERY_COURIER: { label: '待送货到家', type: 'warning' },
  DELIVERING: { label: '送货中', type: 'primary' },
  DELIVERED: { label: '已送达', type: 'success' },
  CANCELLED: { label: '已取消', type: 'danger' },
  ERRAND_PENDING: { label: '待接单', type: 'warning' },
  ERRAND_ACCEPTED: { label: '已接单', type: 'primary' },
  ERRAND_IN_TRANSIT: { label: '配送中', type: 'primary' },
}

export function orderStatusMeta(status: string): StatusMeta {
  return ORDER_STATUS[status as OrderStatus] ?? { label: status || '未知', type: 'info' }
}

export function businessTypeLabel(type?: string | null): string {
  if (type === '1' || type === 'ERRAND') return '跑腿'
  if (type === '0' || type === 'LOGISTICS') return '物流'
  return '未知'
}

export function businessTypeTag(type?: string | null): TagType {
  return type === '1' || type === 'ERRAND' ? 'primary' : 'success'
}

export function taskTypeLabel(type: TaskType | string): string {
  return type === 'PICKUP_FROM_HOME' ? '上门取件' : '送货到家'
}

export function taskActionLabel(type: TaskType | string): string {
  return type === 'PICKUP_FROM_HOME' ? '完成取件' : '确认送达'
}

/** buy = 帮买, send = 帮送, collect = 帮取 */
export function errandTypeLabel(type?: string | null): string {
  switch (type) {
    case 'buy':
      return '帮买'
    case 'send':
      return '帮送'
    case 'collect':
      return '帮取'
    default:
      return '跑腿'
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
