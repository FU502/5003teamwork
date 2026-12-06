<script setup lang="ts">
import { computed } from 'vue'
import StatusTag from './StatusTag.vue'
import { businessTypeLabel, businessTypeTag, formatMoney, formatTime } from '@/utils/status'
import type { DeliveryOrder } from '@/types'

const props = defineProps<{
  order: DeliveryOrder
  mode: 'pickup' | 'delivery'
  loading?: boolean
}>()

defineEmits<{ (e: 'take'): void }>()

// pickup  : customer address -> station
// delivery: station -> customer address
const fromLabel = computed(() => (props.mode === 'pickup' ? 'Pickup' : 'From station'))
const toLabel = computed(() => (props.mode === 'pickup' ? 'Deliver to station' : 'Deliver to customer'))
const fromAddress = computed(() =>
  props.mode === 'pickup' ? props.order.pickupRealAddress || props.order.pickupAddress : props.order.deliveryAddress,
)
const toAddress = computed(() =>
  props.mode === 'pickup' ? props.order.pickupAddress : props.order.deliveryRealAddress || props.order.deliveryAddress,
)
</script>

<template>
  <article class="card order-card">
    <header class="order-card__head">
      <div class="order-card__id">
        <span class="order-card__hash">#{{ order.id }}</span>
        <el-tag size="small" effect="plain" :type="businessTypeTag(order.businessType)">
          {{ businessTypeLabel(order.businessType) }}
        </el-tag>
      </div>
      <StatusTag :status="order.status" />
    </header>

    <div class="route">
      <div class="route__row">
        <span class="route__dot route__dot--start" />
        <div>
          <p class="route__label">{{ fromLabel }}</p>
          <p class="route__address">{{ fromAddress || '--' }}</p>
        </div>
      </div>
      <div class="route__gap" />
      <div class="route__row">
        <span class="route__dot route__dot--end" />
        <div>
          <p class="route__label">{{ toLabel }}</p>
          <p class="route__address">{{ toAddress || '--' }}</p>
        </div>
      </div>
    </div>

    <ul class="order-card__meta">
      <li>{{ order.itemDesc || 'No item description' }}</li>
      <li v-if="order.weightKg">{{ order.weightKg }} kg</li>
      <li v-if="order.expectedFee !== null && order.expectedFee !== undefined" class="fee">
        {{ formatMoney(order.expectedFee) }}
      </li>
    </ul>

    <footer class="order-card__foot">
      <span class="order-card__time">{{ formatTime(order.createdAt) }}</span>
      <el-button type="primary" size="small" :loading="loading" @click="$emit('take')">
        {{ mode === 'pickup' ? 'Take pickup order' : 'Take delivery order' }}
      </el-button>
    </footer>
  </article>
</template>

<style scoped>
.order-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.order-card__id {
  display: flex;
  align-items: center;
  gap: 8px;
}

.order-card__hash {
  font-weight: 700;
  font-size: 15px;
  color: var(--text);
}

.route {
  margin: 14px 0 12px;
  padding: 12px 14px;
  background: #f8faff;
  border-radius: 12px;
}

.route__row {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.route__dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  margin-top: 6px;
  flex: 0 0 auto;
}

.route__dot--start {
  background: #2f6fed;
  box-shadow: 0 0 0 3px rgba(47, 111, 237, 0.15);
}

.route__dot--end {
  background: #16a34a;
  box-shadow: 0 0 0 3px rgba(22, 163, 74, 0.15);
}

.route__gap {
  height: 14px;
  margin-left: 4px;
  border-left: 2px dashed #cbd5e1;
}

.route__label {
  margin: 0;
  font-size: 11.5px;
  color: var(--muted);
  letter-spacing: 0.04em;
}

.route__address {
  margin: 2px 0 0;
  font-size: 14px;
  font-weight: 500;
  line-height: 1.4;
}

.order-card__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0 0 12px;
  padding: 0;
  list-style: none;
  font-size: 12.5px;
  color: var(--muted);
}

.order-card__meta li {
  background: #f1f4f9;
  border-radius: 999px;
  padding: 3px 10px;
}

.order-card__meta .fee {
  color: #b45309;
  background: #fef3c7;
  font-weight: 600;
}

.order-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.order-card__time {
  font-size: 12px;
  color: #9aa3b2;
}
</style>
