<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { auth } from '@/stores/auth'
import { fetchStations } from '@/api/accounts'
import {
  availableTrunkOrders,
  currentDispatch,
  deliverDispatch,
  takeTrunkOrders,
} from '@/api/trunk'
import { businessTypeLabel, formatMoney, formatTime, orderStatusMeta } from '@/utils/status'
import type { DeliveryOrder, DispatchRecord, Warehouse } from '@/types'

const stations = ref<Warehouse[]>([])
const destination = ref('')
const available = ref<DeliveryOrder[]>([])
const selected = ref<number[]>([])
const trip = ref<DispatchRecord | null>(null)
const loading = ref(false)
const taking = ref(false)
const delivering = ref(false)
let timer: number | undefined

const stationName = (id?: number | null) => stations.value.find((s) => s.id === id)?.name ?? `#${id ?? '?'}`

const tripOrderIds = computed(() =>
  trip.value ? trip.value.orders.split(',').map((v) => Number(v)).filter((v) => !Number.isNaN(v)) : [],
)

const fromLabel = computed(() => {
  const first = available.value[0]
  if (first?.currentPosition) return stationName(first.currentPosition)
  if (trip.value) return stationName(trip.value.startPosition)
  return 'your station'
})

async function loadTrip() {
  if (!auth.accountId) return
  try {
    trip.value = await currentDispatch(auth.accountId)
  } catch {
    // no active trip is the normal case
    trip.value = null
  }
}

async function loadAvailable() {
  if (!auth.accountId || !destination.value) return
  loading.value = true
  try {
    const list = await availableTrunkOrders(auth.accountId, destination.value)
    available.value = list.sort((a, b) => b.id - a.id)
    selected.value = []
  } catch {
    // interceptor already reported the failure
  } finally {
    loading.value = false
  }
}

/** On first load, pick the first destination that actually has orders. */
async function pickInitialDestination() {
  if (!auth.accountId) return
  for (const station of stations.value) {
    try {
      const orders = await availableTrunkOrders(auth.accountId, station.name)
      if (orders.length > 0) {
        destination.value = station.name
        available.value = orders
        return
      }
    } catch {
      // try the next station
    }
  }
  if (stations.value.length > 0) {
    destination.value = stations.value[0].name
    await loadAvailable()
  }
}

function toggle(id: number) {
  const idx = selected.value.indexOf(id)
  if (idx >= 0) selected.value.splice(idx, 1)
  else selected.value.push(id)
}

async function onTake() {
  if (!auth.accountId) return
  if (selected.value.length === 0) {
    ElMessage.warning('Select at least one order')
    return
  }
  if (trip.value) {
    ElMessage.warning('Finish the current trip before taking another one')
    return
  }
  try {
    await ElMessageBox.confirm(
      `Take ${selected.value.length} order(s) from ${fromLabel.value} to ${destination.value}?`,
      'Confirm batch',
      { confirmButtonText: 'Take', cancelButtonText: 'Cancel', type: 'info' },
    )
  } catch {
    return
  }

  taking.value = true
  try {
    await takeTrunkOrders(auth.accountId, [...selected.value])
    ElMessage.success('Trip started')
    await Promise.all([loadTrip(), loadAvailable()])
  } catch {
    // interceptor already reported the failure
  } finally {
    taking.value = false
  }
}

async function onDeliver() {
  if (!trip.value) return
  try {
    await ElMessageBox.confirm(
      `Confirm arrival at ${stationName(trip.value.endPosition)}? Orders will be handed over to the next rider.`,
      'Confirm delivery',
      { confirmButtonText: 'Confirm delivery', cancelButtonText: 'Cancel', type: 'warning' },
    )
  } catch {
    return
  }

  delivering.value = true
  try {
    await deliverDispatch(trip.value.id)
    ElMessage.success('Segment completed, orders handed over')
    await loadTrip()
    // the rider now stands at the next station, so re-detect the route
    await pickInitialDestination()
  } catch {
    // interceptor already reported the failure
  } finally {
    delivering.value = false
  }
}

onMounted(async () => {
  stations.value = await fetchStations().catch(() => [])
  await loadTrip()
  await pickInitialDestination()
  timer = window.setInterval(loadTrip, 20000)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<template>
  <section>
    <div class="section-title">
      <h2>Trunk Relay</h2>
      <el-button text :loading="loading" @click="loadAvailable">
        <el-icon><Refresh /></el-icon>
        Refresh
      </el-button>
    </div>
    <p class="hint">
      You only carry the parcel from your station to the next one. Choose the next station, batch the orders that
      share that route, then confirm delivery on arrival. Your station updates after each trip, and this page
      re-detects it automatically.
    </p>

    <!-- current trip -->
    <article v-if="trip" class="card trip-card">
      <header class="trip-card__head">
        <div>
          <span class="trip-card__label">Current trip</span>
          <strong class="trip-card__id">#{{ trip.id }}</strong>
        </div>
        <el-tag size="small" type="success" effect="light" round>In progress</el-tag>
      </header>
      <div class="trip-card__route">
        <span>{{ stationName(trip.startPosition) }}</span>
        <el-icon><Right /></el-icon>
        <span>{{ stationName(trip.endPosition) }}</span>
      </div>
      <p class="trip-card__orders">
        Orders:
        <span v-for="id in tripOrderIds" :key="id" class="trip-card__chip">#{{ id }}</span>
      </p>
      <footer class="trip-card__foot">
        <span class="trip-card__time">{{ formatTime(trip.createdAt) }}</span>
        <el-button type="success" size="small" :loading="delivering" @click="onDeliver">
          Confirm delivery
        </el-button>
      </footer>
    </article>

    <!-- destination -->
    <div class="card">
      <p class="field-label">Next station</p>
      <el-select
        v-model="destination"
        placeholder="Select next station"
        size="large"
        style="width: 100%"
        @change="loadAvailable"
      >
        <el-option v-for="s in stations" :key="s.id" :label="s.name" :value="s.name" />
      </el-select>
      <p class="hint" style="margin: 10px 2px 0">
        From <strong>{{ fromLabel }}</strong> to <strong>{{ destination || '—' }}</strong>
      </p>
    </div>

    <!-- available orders -->
    <div v-if="available.length === 0" class="empty">
      <div class="empty__icon">🚚</div>
      No orders from your station to {{ destination || 'this station' }}. Your station updates after each trip.
    </div>
    <div v-else class="stack">
      <article
        v-for="order in available"
        :key="order.id"
        class="card trunk-row"
        :class="{ 'trunk-row--selected': selected.includes(order.id) }"
        @click="toggle(order.id)"
      >
        <el-checkbox
          :model-value="selected.includes(order.id)"
          class="trunk-row__check"
          @click.stop
          @change="toggle(order.id)"
        />
        <div class="trunk-row__body">
          <div class="trunk-row__head">
            <strong>#{{ order.id }}</strong>
            <el-tag size="small" effect="plain">{{ businessTypeLabel(order.businessType) }}</el-tag>
            <el-tag size="small" :type="orderStatusMeta(order.status).type" effect="light" round>
              {{ orderStatusMeta(order.status).label }}
            </el-tag>
          </div>
          <p class="trunk-row__item">{{ order.itemDesc || 'No item description' }}</p>
          <p class="trunk-row__meta">
            <span v-if="order.weightKg">{{ order.weightKg }} kg</span>
            <span v-if="order.expectedFee != null">{{ formatMoney(order.expectedFee) }}</span>
            <span>{{ formatTime(order.createdAt) }}</span>
          </p>
        </div>
      </article>
    </div>

    <div v-if="available.length > 0" class="trunk-takebar">
      <el-button type="primary" size="large" :loading="taking" @click="onTake">
        Take selected ({{ selected.length }})
      </el-button>
    </div>
  </section>
</template>

<style scoped>
.trip-card {
  border: 1px solid rgba(47, 111, 237, 0.25);
}

.trip-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.trip-card__label {
  font-size: 12px;
  color: var(--muted);
  margin-right: 6px;
}

.trip-card__id {
  font-size: 15px;
}

.trip-card__route {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 12px 0;
  padding: 12px 14px;
  background: #f8faff;
  border-radius: 12px;
  font-weight: 500;
}

.trip-card__orders {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--muted);
}

.trip-card__chip {
  display: inline-block;
  margin-right: 6px;
  padding: 2px 8px;
  border-radius: 999px;
  background: #eef3ff;
  color: #2f6fed;
  font-weight: 600;
}

.trip-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.trip-card__time {
  font-size: 12px;
  color: #9aa3b2;
}

.field-label {
  margin: 0 0 8px;
  font-size: 12.5px;
  color: var(--muted);
}

.trunk-row {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.trunk-row--selected {
  border: 1px solid var(--brand);
  box-shadow: 0 8px 24px rgba(47, 111, 237, 0.16);
}

.trunk-row__check {
  margin-top: 2px;
}

.trunk-row__body {
  flex: 1;
  min-width: 0;
}

.trunk-row__head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.trunk-row__item {
  margin: 6px 0 4px;
  font-size: 13.5px;
}

.trunk-row__meta {
  margin: 0;
  display: flex;
  gap: 12px;
  font-size: 12px;
  color: var(--muted);
}

.trunk-takebar {
  position: sticky;
  bottom: 76px;
  margin-top: 12px;
  padding: 10px;
  background: rgba(242, 245, 250, 0.95);
  border-radius: 14px;
  backdrop-filter: blur(6px);
}

.trunk-takebar .el-button {
  width: 100%;
}
</style>
