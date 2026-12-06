<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import OrderCard from '@/components/OrderCard.vue'
import { fetchPendingDelivery, fetchPendingPickup, takeDelivery, takePickup } from '@/api/courier'
import { auth } from '@/stores/auth'
import type { DeliveryOrder } from '@/types'

const router = useRouter()

const pickupOrders = ref<DeliveryOrder[]>([])
const deliveryOrders = ref<DeliveryOrder[]>([])
const activeTab = ref<'pickup' | 'delivery'>('pickup')
const loading = ref(false)
const takingId = ref<number | null>(null)

async function load() {
  const courierId = auth.accountId
  if (!courierId) return
  loading.value = true
  try {
    const [pickup, delivery] = await Promise.all([
      fetchPendingPickup(courierId),
      fetchPendingDelivery(courierId),
    ])
    // newest first, matching the errand hall
    pickupOrders.value = pickup.sort((a, b) => b.id - a.id)
    deliveryOrders.value = delivery.sort((a, b) => b.id - a.id)
  } catch {
    // interceptor already reported the failure
  } finally {
    loading.value = false
  }
}

async function onTake(order: DeliveryOrder, mode: 'pickup' | 'delivery') {
  const courierId = auth.accountId
  if (!courierId) return
  const action = mode === 'pickup' ? 'Take pickup order' : 'Take delivery order'
  try {
    await ElMessageBox.confirm(`Confirm ${action.toLowerCase()}: order #${order.id}? It will move to My Tasks.`, 'Confirm order', {
      confirmButtonText: 'Take',
      cancelButtonText: 'Not now',
      type: 'info',
    })
  } catch {
    return
  }

  takingId.value = order.id
  try {
    if (mode === 'pickup') {
      await takePickup(courierId, order.id)
    } else {
      await takeDelivery(courierId, order.id)
    }
    ElMessage.success('Order accepted')
    await load()
    router.push('/tasks')
  } catch {
    // interceptor already reported the failure
  } finally {
    takingId.value = null
  }
}

onMounted(load)
</script>

<template>
  <section>
    <div class="section-title">
      <h2>Logistics Hall</h2>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        Refresh
      </el-button>
    </div>
    <p class="hint">Only orders from your station are listed. Pickup = customer → station, Delivery = station → customer.</p>

    <el-tabs v-model="activeTab" class="hall-tabs">
      <el-tab-pane name="pickup">
        <template #label>Pickup · {{ pickupOrders.length }}</template>
        <div v-if="pickupOrders.length === 0" class="empty">
          <div class="empty__icon">📦</div>
          No pickup orders yet. Refresh to check again.
        </div>
        <div v-else class="stack">
          <OrderCard
            v-for="order in pickupOrders"
            :key="order.id"
            :order="order"
            mode="pickup"
            :loading="takingId === order.id"
            @take="onTake(order, 'pickup')"
          />
        </div>
      </el-tab-pane>

      <el-tab-pane name="delivery">
        <template #label>Delivery · {{ deliveryOrders.length }}</template>
        <div v-if="deliveryOrders.length === 0" class="empty">
          <div class="empty__icon">🏠</div>
          No delivery orders yet. Refresh to check again.
        </div>
        <div v-else class="stack">
          <OrderCard
            v-for="order in deliveryOrders"
            :key="order.id"
            :order="order"
            mode="delivery"
            :loading="takingId === order.id"
            @take="onTake(order, 'delivery')"
          />
        </div>
      </el-tab-pane>
    </el-tabs>
  </section>
</template>

<style scoped>
.hall-tabs :deep(.el-tabs__item) {
  font-size: 13.5px;
}
</style>
