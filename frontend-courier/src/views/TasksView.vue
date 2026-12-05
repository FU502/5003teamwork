<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import TaskCard from '@/components/TaskCard.vue'
import { completeDelivery, completePickup, fetchMyTasks } from '@/api/courier'
import { auth } from '@/stores/auth'
import type { CourierTask } from '@/types'

const tasks = ref<CourierTask[]>([])
const loading = ref(false)
const actingId = ref<number | null>(null)
let timer: number | undefined

async function load() {
  const courierId = auth.accountId
  if (!courierId) return
  loading.value = true
  try {
    tasks.value = await fetchMyTasks(courierId)
  } catch {
    // interceptor already reported the failure
  } finally {
    loading.value = false
  }
}

async function onComplete(task: CourierTask) {
  const isPickup = task.taskType === 'PICKUP_FROM_HOME'
  const action = isPickup ? '完成取件' : '确认送达'
  try {
    await ElMessageBox.confirm(
      isPickup
        ? `确认已把订单 #${task.orderId} 送到 ${task.toAddress || '站点'}？`
        : `确认订单 #${task.orderId} 已送到客户手中？`,
      action,
      { confirmButtonText: action, cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }

  actingId.value = task.id
  try {
    if (isPickup) {
      await completePickup(task.id)
    } else {
      await completeDelivery(task.id)
    }
    ElMessage.success(isPickup ? '取件完成，订单已交接到站点' : '订单已送达')
    await load()
  } catch {
    // interceptor already reported the failure
  } finally {
    actingId.value = null
  }
}

onMounted(() => {
  load()
  // keep the task list fresh while the rider is on this page
  timer = window.setInterval(load, 20000)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<template>
  <section>
    <div class="section-title">
      <h2>我的任务</h2>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>
    <p class="hint">任务完成后会自动从列表消失并释放骑手状态；页面每 20 秒自动刷新一次。</p>

    <div v-if="tasks.length === 0" class="empty">
      <div class="empty__icon">🛵</div>
      当前没有进行中的任务，去接单大厅看看
    </div>
    <div v-else class="stack">
      <TaskCard
        v-for="task in tasks"
        :key="task.id"
        :task="task"
        :loading="actingId === task.id"
        @complete="onComplete(task)"
      />
    </div>
  </section>
</template>
