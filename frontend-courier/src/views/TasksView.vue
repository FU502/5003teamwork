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
    const list = await fetchMyTasks(courierId)
    tasks.value = list.sort((a, b) => b.id - a.id)
  } catch {
    // interceptor already reported the failure
  } finally {
    loading.value = false
  }
}

async function onComplete(task: CourierTask) {
  const isPickup = task.taskType === 'PICKUP_FROM_HOME'
  const action = isPickup ? 'Complete pickup' : 'Confirm delivery'
  try {
    await ElMessageBox.confirm(
      isPickup
        ? `Confirm order #${task.orderId} has been handed to ${task.toAddress || 'the station'}?`
        : `Confirm order #${task.orderId} has been delivered to the customer?`,
      action,
      { confirmButtonText: action, cancelButtonText: 'Cancel', type: 'warning' },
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
    ElMessage.success(isPickup ? 'Pickup completed, order handed to the station' : 'Order delivered')
    await load()
  } catch {
    // interceptor already reported the failure
  } finally {
    actingId.value = null
  }
}

onMounted(() => {
  load()
  // keep the task list fresh while the courier is on this page
  timer = window.setInterval(load, 20000)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<template>
  <section>
    <div class="section-title">
      <h2>My Tasks</h2>
      <el-button text :loading="loading" @click="load">
        <el-icon><Refresh /></el-icon>
        Refresh
      </el-button>
    </div>
    <p class="hint">Completed tasks disappear and release your status. The list refreshes every 20 seconds.</p>

    <div v-if="tasks.length === 0" class="empty">
      <div class="empty__icon">🛵</div>
      No active tasks. Check the order hall.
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
