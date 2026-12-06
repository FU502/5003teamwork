<script setup lang="ts">
import { computed } from 'vue'
import StatusTag from './StatusTag.vue'
import { errandTypeLabel, formatTime } from '@/utils/status'
import type { DeliveryOrder } from '@/types'

const props = defineProps<{
  order: DeliveryOrder
  showActions?: boolean
}>()

defineEmits<{ (e: 'claim'): void; (e: 'pickup'): void; (e: 'deliver'): void }>()

const isAvailable = computed(() => props.order.status === 'ERRAND_PENDING')
const canPickup = computed(() => props.order.status === 'ERRAND_ACCEPTED')
const canDeliver = computed(() => props.order.status === 'ERRAND_IN_TRANSIT')
</script>

<template>
  <article class="card errand-card">
    <header class="errand-card__head">
      <div class="errand-card__title">
        <span class="errand-card__id">#{{ order.id }}</span>
        <el-tag size="small" effect="light" round type="primary">{{ errandTypeLabel(order.errandType) }}</el-tag>
      </div>
      <StatusTag :status="order.status" />
    </header>

    <div class="errand-card__route">
      <div class="errand-card__row">
        <span class="errand-card__dot errand-card__dot--start" />
        <div>
          <p class="errand-card__label">Pickup</p>
          <p class="errand-card__address">{{ order.pickupRealAddress || '--' }}</p>
        </div>
      </div>
      <div class="errand-card__gap" />
      <div class="errand-card__row">
        <span class="errand-card__dot errand-card__dot--end" />
        <div>
          <p class="errand-card__label">Delivery</p>
          <p class="errand-card__address">{{ order.deliveryRealAddress || '--' }}</p>
        </div>
      </div>
    </div>

    <ul class="errand-card__meta">
      <li v-if="order.itemDesc">{{ order.itemDesc }}</li>
      <li v-if="order.pickupCode" class="note">Note: {{ order.pickupCode }}</li>
      <li v-if="order.expectedFee != null">HK$ {{ Number(order.expectedFee).toFixed(2) }}</li>
    </ul>

    <footer class="errand-card__foot">
      <span class="errand-card__time">{{ formatTime(order.createdAt) }}</span>
      <div v-if="showActions" class="errand-card__actions">
        <el-button v-if="isAvailable" type="primary" size="small" @click="$emit('claim')">Accept</el-button>
        <el-button v-if="canPickup" type="primary" size="small" @click="$emit('pickup')">Confirm pickup</el-button>
        <el-button v-if="canDeliver" type="success" size="small" @click="$emit('deliver')">Verify &amp; deliver</el-button>
      </div>
    </footer>
  </article>
</template>

<style scoped>
.errand-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.errand-card__title {
  display: flex;
  align-items: center;
  gap: 8px;
}

.errand-card__id {
  font-weight: 700;
  font-size: 15px;
}

.errand-card__route {
  margin: 14px 0 12px;
  padding: 12px 14px;
  background: #f8faff;
  border-radius: 12px;
}

.errand-card__row {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.errand-card__dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  margin-top: 6px;
  flex: 0 0 auto;
}

.errand-card__dot--start {
  background: #2f6fed;
  box-shadow: 0 0 0 3px rgba(47, 111, 237, 0.15);
}

.errand-card__dot--end {
  background: #16a34a;
  box-shadow: 0 0 0 3px rgba(22, 163, 74, 0.15);
}

.errand-card__gap {
  height: 14px;
  margin-left: 4px;
  border-left: 2px dashed #cbd5e1;
}

.errand-card__label {
  margin: 0;
  font-size: 11.5px;
  color: var(--muted);
}

.errand-card__address {
  margin: 2px 0 0;
  font-size: 14px;
  font-weight: 500;
  line-height: 1.4;
}

.errand-card__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0 0 12px;
  padding: 0;
  list-style: none;
  font-size: 12.5px;
  color: var(--muted);
}

.errand-card__meta li {
  background: #f1f4f9;
  border-radius: 999px;
  padding: 3px 10px;
}

.errand-card__meta .note {
  background: #fef3c7;
  color: #92400e;
}

.errand-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.errand-card__time {
  font-size: 12px;
  color: #9aa3b2;
}
</style>
