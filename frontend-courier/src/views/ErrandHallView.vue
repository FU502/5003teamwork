<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import ErrandCard from '@/components/ErrandCard.vue'
import { claimErrand, listErrands } from '@/api/errands'
import type { DeliveryOrder } from '@/types'

const router = useRouter()

const orders = ref<DeliveryOrder[]>([])
const loading = ref(false)
const claimingId = ref<number | null>(null)
const hasMore = ref(false)

async function load() {
  loading.value = true
  try {
    const page = await listErrands('available', 1, 20)
    orders.value = page.items
    hasMore.value = page.hasMore
  } catch {
    // interceptor already reported the failure
  } finally {
    loading.value = false
  }
}

async function onClaim(order: DeliveryOrder) {
  try {
    await ElMessageBox.confirm(
      `确认接下跑腿单 #${order.id}？接单后请尽快联系用户取件。`,
      '确认接单',
      { confirmButtonText: '确认接单', cancelButtonText: '再看看', type: 'info' },
    )
  } catch {
    return
  }

  claimingId.value = order.id
  try {
    await claimErrand(order.id)
    ElMessage.success('接单成功，去「我的跑腿单」完成取货')
    await load()
    router.push('/errands/mine')
  } catch {
    // interceptor already reported the failure
  } finally {
    claimingId.value = null
  }
}

onMounted(load)
</script>

<template>
  <section>
    <div class="section-title">
      <h2>跑腿大厅</h2>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>
    <p class="hint">帮买 / 帮送 / 帮取三类跑腿单，接单后可在「我的跑腿单」确认取货并核销送达。</p>

    <div v-if="orders.length === 0" class="empty">
      <div class="empty__icon">🛵</div>
      暂无待接跑腿单，稍后刷新看看
    </div>
    <div v-else class="stack">
      <ErrandCard
        v-for="order in orders"
        :key="order.id"
        :order="order"
        show-actions
        @claim="onClaim(order)"
      />
    </div>

    <p v-if="hasMore" class="hint" style="text-align: center">还有更多订单，请稍后刷新</p>
  </section>
</template>
