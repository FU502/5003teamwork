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
    pickupOrders.value = pickup
    deliveryOrders.value = delivery
  } catch {
    // interceptor already reported the failure
  } finally {
    loading.value = false
  }
}

async function onTake(order: DeliveryOrder, mode: 'pickup' | 'delivery') {
  const courierId = auth.accountId
  if (!courierId) return
  const action = mode === 'pickup' ? '接取件单' : '接送货单'
  try {
    await ElMessageBox.confirm(`确认${action}：订单 #${order.id}？接单后该订单会进入「我的任务」。`, '确认接单', {
      confirmButtonText: '确认接单',
      cancelButtonText: '再看看',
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
    ElMessage.success('接单成功')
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
      <h2>接单大厅</h2>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>
    <p class="hint">大厅只展示「属于我所属站点」的订单：待取件是客户家 → 站点，待送货是站点 → 客户家。</p>

    <el-tabs v-model="activeTab" class="hall-tabs">
      <el-tab-pane name="pickup">
        <template #label>待取件 · {{ pickupOrders.length }}</template>
        <div v-if="pickupOrders.length === 0" class="empty">
          <div class="empty__icon">📦</div>
          暂无待取件订单，稍后刷新看看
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
        <template #label>待送货 · {{ deliveryOrders.length }}</template>
        <div v-if="deliveryOrders.length === 0" class="empty">
          <div class="empty__icon">🏠</div>
          暂无待送货订单，稍后刷新看看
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
