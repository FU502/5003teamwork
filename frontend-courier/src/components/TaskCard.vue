<script setup lang="ts">
import { computed } from 'vue'
import { formatTime, taskActionLabel, taskTypeLabel } from '@/utils/status'
import type { CourierTask } from '@/types'

const props = defineProps<{
  task: CourierTask
  loading?: boolean
}>()

defineEmits<{ (e: 'complete'): void }>()

const isPickup = computed(() => props.task.taskType === 'PICKUP_FROM_HOME')
</script>

<template>
  <article class="card task-card">
    <header class="task-card__head">
      <div class="task-card__title">
        <el-tag size="small" :type="isPickup ? 'warning' : 'success'" effect="light" round>
          {{ taskTypeLabel(task.taskType) }}
        </el-tag>
        <span class="task-card__order">Order #{{ task.orderId }}</span>
      </div>
      <span class="task-card__status">In progress</span>
    </header>

    <div class="task-card__route">
      <div class="task-card__point">
        <span class="task-card__label">From</span>
        <span class="task-card__value">{{ task.fromAddress || '--' }}</span>
      </div>
      <el-icon class="task-card__arrow"><Right /></el-icon>
      <div class="task-card__point">
        <span class="task-card__label">To</span>
        <span class="task-card__value">{{ task.toAddress || '--' }}</span>
      </div>
    </div>

    <footer class="task-card__foot">
      <span class="task-card__time">Accepted at {{ formatTime(task.createdAt) }}</span>
      <el-button type="primary" size="small" :loading="loading" @click="$emit('complete')">
        {{ taskActionLabel(task.taskType) }}
      </el-button>
    </footer>
  </article>
</template>

<style scoped>
.task-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.task-card__title {
  display: flex;
  align-items: center;
  gap: 8px;
}

.task-card__order {
  font-size: 13px;
  color: var(--muted);
}

.task-card__status {
  font-size: 12px;
  color: #2563eb;
  background: rgba(37, 99, 235, 0.1);
  border-radius: 999px;
  padding: 3px 10px;
}

.task-card__route {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 14px 0;
  padding: 12px 14px;
  background: #f8faff;
  border-radius: 12px;
}

.task-card__point {
  flex: 1;
  min-width: 0;
}

.task-card__label {
  display: block;
  font-size: 11.5px;
  color: var(--muted);
}

.task-card__value {
  display: block;
  margin-top: 2px;
  font-size: 13.5px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-card__arrow {
  color: #94a3b8;
  flex: 0 0 auto;
}

.task-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.task-card__time {
  font-size: 12px;
  color: #9aa3b2;
}
</style>
