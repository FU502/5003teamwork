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
      `Accept errand #${order.id}? Please contact the customer for pickup.`,
      'Confirm order',
      { confirmButtonText: 'Accept', cancelButtonText: 'Not now', type: 'info' },
    )
  } catch {
    return
  }

  claimingId.value = order.id
  try {
    await claimErrand(order.id)
    ElMessage.success('Errand accepted. Complete pickup in My Errands.')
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
      <h2>Errand Hall</h2>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        Refresh
      </el-button>
    </div>
    <p class="hint">Buy / Send / Collect errands. Accept one, then pick up and verify delivery in My Errands.</p>

    <div v-if="orders.length === 0" class="empty">
      <div class="empty__icon">🛵</div>
      No errands available. Refresh to check again.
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

    <p v-if="hasMore" class="hint" style="text-align: center">More errands available. Refresh later.</p>
  </section>
</template>
