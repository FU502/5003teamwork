<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import ErrandCard from '@/components/ErrandCard.vue'
import { deliverErrand, listErrands, pickupErrand } from '@/api/errands'
import type { DeliveryOrder } from '@/types'

const orders = ref<DeliveryOrder[]>([])
const loading = ref(false)
const actingId = ref<number | null>(null)
const dialogVisible = ref(false)
const code = ref('')
const submitting = ref(false)
const activeOrder = ref<DeliveryOrder | null>(null)
let timer: number | undefined

async function load() {
  loading.value = true
  try {
    const page = await listErrands('mine', 1, 20)
    orders.value = page.items
  } catch {
    // interceptor already reported the failure
  } finally {
    loading.value = false
  }
}

async function onPickup(order: DeliveryOrder) {
  try {
    await ElMessageBox.confirm(`Confirm you picked up order #${order.id}?`, 'Confirm pickup', {
      confirmButtonText: 'Confirm pickup',
      cancelButtonText: 'Cancel',
      type: 'info',
    })
  } catch {
    return
  }
  actingId.value = order.id
  try {
    await pickupErrand(order.id)
    ElMessage.success('Pickup confirmed. Deliver as soon as possible.')
    await load()
  } catch {
    // interceptor already reported the failure
  } finally {
    actingId.value = null
  }
}

function openDeliver(order: DeliveryOrder) {
  activeOrder.value = order
  code.value = ''
  dialogVisible.value = true
}

async function confirmsDeliver() {
  if (!activeOrder.value) return
  if (!/^\d{4}$/.test(code.value)) {
    ElMessage.warning('Please enter the 4-digit verification code')
    return
  }
  submitting.value = true
  try {
    await deliverErrand(activeOrder.value.id, code.value)
    ElMessage.success('Verified. Order delivered.')
    dialogVisible.value = false
    await load()
  } catch {
    // invalid code is surfaced by the interceptor as "Invalid verification code"
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  load()
  timer = window.setInterval(load, 20000)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<template>
  <section>
    <div class="section-title">
      <h2>My Errands</h2>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        Refresh
      </el-button>
    </div>
    <p class="hint">Delivery requires the 4-digit code from the customer. The order is completed only after verification.</p>

    <div v-if="orders.length === 0" class="empty">
      <div class="empty__icon">📦</div>
      No errands yet. Check the errand hall.
    </div>
    <div v-else class="stack">
      <ErrandCard
        v-for="order in orders"
        :key="order.id"
        :order="order"
        :class="{ 'is-acting': actingId === order.id }"
        show-actions
        @pickup="onPickup(order)"
        @deliver="openDeliver(order)"
      />
    </div>

    <el-dialog v-model="dialogVisible" title="Verify delivery" width="320px" align-center>
      <p class="dialog-hint">Enter the 4-digit code provided by the customer</p>
      <el-input
        v-model="code"
        maxlength="4"
        size="large"
        placeholder="0000"
        class="code-input"
        inputmode="numeric"
        @keyup.enter="confirmsDeliver"
      />
      <template #footer>
        <el-button @click="dialogVisible = false">Cancel</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmsDeliver">Confirm delivery</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.dialog-hint {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--muted);
}

.code-input :deep(.el-input__inner) {
  text-align: center;
  letter-spacing: 0.6em;
  font-size: 22px;
  font-weight: 600;
}

.is-acting {
  opacity: 0.7;
}
</style>
