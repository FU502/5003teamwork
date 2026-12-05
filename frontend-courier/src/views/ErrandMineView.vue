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
    await ElMessageBox.confirm(`确认已取到订单 #${order.id} 的物品？`, '确认取货', {
      confirmButtonText: '确认取货',
      cancelButtonText: '取消',
      type: 'info',
    })
  } catch {
    return
  }
  actingId.value = order.id
  try {
    await pickupErrand(order.id)
    ElMessage.success('已确认取货，请尽快送达')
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
    ElMessage.warning('请输入 4 位数字核销码')
    return
  }
  submitting.value = true
  try {
    await deliverErrand(activeOrder.value.id, code.value)
    ElMessage.success('核销成功，订单已送达')
    dialogVisible.value = false
    await load()
  } catch {
    // 400 with 「核销码错误」 is surfaced by the interceptor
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
      <h2>我的跑腿单</h2>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>
    <p class="hint">送达时需要用户提供 4 位核销码，核销成功订单才变为「已送达」。</p>

    <div v-if="orders.length === 0" class="empty">
      <div class="empty__icon">📦</div>
      还没有接过跑腿单，去大厅看看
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

    <el-dialog v-model="dialogVisible" title="核销送达" width="320px" align-center>
      <p class="dialog-hint">请输入用户提供的 4 位核销码</p>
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
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmsDeliver">确认送达</el-button>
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
