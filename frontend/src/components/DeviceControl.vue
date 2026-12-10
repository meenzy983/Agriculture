<template>
  <div class="vd-page">
    <!-- Context Header with Live Environmental Snapshot -->
    <section class="vd-card vd-card-pad">
      <div class="control-context">
        <div class="target-picker">
          <span class="vd-label">当前受控温室舱室</span>
          <select v-model="currentGreenhouseId" class="vd-select">
            <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">
              {{ g.name }} ({{ g.greenhouseId }})
            </option>
          </select>
        </div>

        <div class="context-readings">
          <div class="ctx-pill">
            <UiIcon name="thermometer" :size="15" />
            <span>温度</span>
            <strong class="num">{{ fmt(env.Temperature) }}°C</strong>
          </div>
          <div class="ctx-pill">
            <UiIcon name="droplet" :size="15" />
            <span>湿度</span>
            <strong class="num">{{ fmt(env.Humidity) }}%</strong>
          </div>
          <div class="ctx-pill">
            <UiIcon name="sun" :size="15" />
            <span>光照</span>
            <strong class="num">{{ fmtInt(env.Luminance) }} lx</strong>
          </div>
          <div class="ctx-pill">
            <UiIcon name="sprout" :size="15" />
            <span>土壤</span>
            <strong class="num">{{ fmt(env.SoilMoisture) }}%</strong>
          </div>
        </div>
      </div>
    </section>

    <!-- 4 Tactile Industrial Actuator Cards -->
    <section class="actuator-grid">
      <article
        v-for="d in devices"
        :key="d.key"
        class="vd-card actuator-card"
        :class="{ active: d.on, busy: pendingOperations.has(d.key) }"
      >
        <div class="ac-head">
          <span class="mono ac-code">CIRCUIT // {{ d.key.toUpperCase() }}</span>
          <span class="vd-badge" :class="d.on ? 'vd-badge-success' : 'vd-badge-neutral'">
            <span class="vd-dot" :class="d.on ? 'vd-dot-online' : 'vd-dot-offline'"></span>
            {{ d.on ? '运行中' : '待命关闭' }}
          </span>
        </div>

        <div class="ac-main">
          <div class="ac-icon-box" :class="{ on: d.on }">
            <UiIcon :name="d.icon" :size="26" />
          </div>
          <div>
            <h3 class="ac-title">{{ d.name }}</h3>
            <p class="ac-desc">{{ d.desc }}</p>
          </div>
        </div>

        <div class="ac-footer">
          <div class="ac-hint">
            {{ pendingOperations.has(d.key) ? '指令下发确认中...' : (d.on ? '回路已闭合通电' : '回路已断开待命') }}
          </div>
          <button
            class="tactile-switch"
            :class="{ on: d.on }"
            :disabled="pendingOperations.has(d.key)"
            @click="toggle(d)"
          >
            <span class="switch-knob"></span>
            <span class="switch-label">{{ d.on ? '关闭设备' : '启动设备' }}</span>
          </button>
        </div>
      </article>
    </section>

    <!-- Safety Notice & Strategy Shortcut -->
    <section class="vd-card safety-bar">
      <div class="safety-copy">
        <UiIcon name="shield" :size="18" />
        <span>
          手动控制指令将通过 MQTT 即时下发至现场控制器。若当前温室启用了自动联动策略，下一采样周期可能由策略引擎接管。
        </span>
      </div>
      <router-link to="/strategy" class="vd-btn vd-btn-secondary vd-btn-sm">
        配置自动化策略 →
      </router-link>
    </section>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted, watch } from 'vue'
import { controlDevice, getSensorData } from '../api.js'
import { useGreenhouse } from '../composables/useGreenhouse.js'
import { useToast } from '../composables/useToast.js'
import { sensorWS, normalizeData } from '../utils/websocket.js'
import UiIcon from './UiIcon.vue'

const { greenhouses, currentGreenhouseId, initGreenhouseSelect } = useGreenhouse()
const toast = useToast()

const env = ref({})
const pendingOperations = ref(new Set())
let debounceTimer = null
let pollingTimer = null

const devices = reactive([
  { key: 'Light', name: '植物补光灯组', icon: 'lamp', desc: '全光谱 LED 补光阵列，阴雨或弱光时段补充光合辐射', on: false },
  { key: 'Motor', name: '负压环流风机', icon: 'fan', desc: '促进舱室空气对流换热，快速排湿降温并补充二氧化碳', on: false },
  { key: 'Pump', name: '水肥精准滴灌泵', icon: 'pump', desc: '根区定压滴灌供水回路，维持基质体积含水率平衡', on: false },
  { key: 'Curtain', name: '电动外遮阳幕帘', icon: 'curtain', desc: '正午强光高温时段展开遮光降温，夜间保温减损', on: false }
])

function fmt(v) {
  return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'
}

function fmtInt(v) {
  return v != null && !isNaN(v) ? Math.round(Number(v)) : '--'
}

function updateFromData(d) {
  if (!d) return
  env.value = d
  if (!pendingOperations.value.has('Light')) devices[0].on = d.LightStatus === 'ON' || d.LightStatus === 1
  if (!pendingOperations.value.has('Motor')) devices[1].on = d.MotorStatus === 'ON' || d.MotorStatus === 1
  if (!pendingOperations.value.has('Pump')) devices[2].on = d.PumpStatus === 'ON' || d.PumpStatus === 1
  if (!pendingOperations.value.has('Curtain')) devices[3].on = d.CurtainStatus === 'ON' || d.CurtainStatus === 1
}

function handleWsUpdate(raw) {
  if (debounceTimer) clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => {
    const payload = raw && raw.type === 'sensor_data' && raw.data ? raw.data : raw
    const data = normalizeData(payload)
    if (data) updateFromData(data)
  }, 250)
}

async function refresh() {
  if (!currentGreenhouseId.value) return
  try {
    const r = await getSensorData(currentGreenhouseId.value)
    if (r?.data) updateFromData(r.data)
  } catch {}
}

async function toggle(d) {
  if (pendingOperations.value.has(d.key) || !currentGreenhouseId.value) return
  const targetState = !d.on
  pendingOperations.value.add(d.key)

  try {
    const res = await controlDevice(currentGreenhouseId.value, d.key, targetState)
    if (res.code === 200) {
      d.on = targetState
      toast.success(`${d.name} 已${targetState ? '开启' : '关闭'}`)
    } else {
      toast.error(res.message || '设备控制失败')
      await refresh()
    }
  } catch (e) {
    toast.error(e.message || '设备控制失败')
    await refresh()
  } finally {
    setTimeout(() => {
      pendingOperations.value.delete(d.key)
    }, 900)
  }
}

watch(currentGreenhouseId, (id) => {
  if (id) {
    sensorWS.connect(id)
    refresh()
  }
})

onMounted(async () => {
  await initGreenhouseSelect()
  await refresh()
  sensorWS.onData(handleWsUpdate)
  if (currentGreenhouseId.value) {
    sensorWS.connect(currentGreenhouseId.value)
  }
  pollingTimer = setInterval(refresh, 5000)
})

onUnmounted(() => {
  sensorWS.onData(null)
  if (debounceTimer) clearTimeout(debounceTimer)
  if (pollingTimer) clearInterval(pollingTimer)
})
</script>

<style scoped>
.control-context {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
}

.target-picker {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 240px;
}

.context-readings {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.ctx-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 8px 14px;
  border-radius: 10px;
  background: var(--bg-canvas);
  border: 1px solid var(--border-subtle);
  font-size: 12.5px;
  color: var(--text-secondary);
}

.ctx-pill strong {
  color: var(--text-primary);
  font-size: 13.5px;
}

.actuator-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.actuator-card {
  padding: 22px 24px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 20px;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.actuator-card.active {
  border-color: var(--accent-border);
  background: linear-gradient(145deg, var(--accent-soft), transparent 65%), var(--bg-surface);
}

.actuator-card.busy {
  opacity: 0.72;
}

.ac-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.ac-code {
  font-size: 11px;
  letter-spacing: 0.08em;
  color: var(--text-tertiary);
}

.ac-main {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.ac-icon-box {
  width: 54px;
  height: 54px;
  border-radius: 14px;
  background: var(--bg-subtle);
  color: var(--text-secondary);
  display: grid;
  place-items: center;
  flex-shrink: 0;
  transition: all 0.2s ease;
}

.ac-icon-box.on {
  background: var(--accent);
  color: var(--text-inverse);
  box-shadow: 0 6px 16px var(--accent-soft);
}

.ac-title {
  font-size: 16.5px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 4px;
}

.ac-desc {
  font-size: 13px;
  color: var(--text-secondary);
  line-height: 1.5;
}

.ac-footer {
  padding-top: 14px;
  border-top: 1px solid var(--border-subtle);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.ac-hint {
  font-size: 12px;
  color: var(--text-tertiary);
}

.tactile-switch {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  height: 38px;
  padding: 0 16px 0 10px;
  border-radius: var(--radius-pill);
  background: var(--bg-subtle);
  border: 1px solid var(--border-strong);
  color: var(--text-primary);
  font-size: 13px;
  font-weight: 650;
  transition: all 0.18s ease;
}

.tactile-switch:hover:not(:disabled) {
  border-color: var(--accent);
}

.tactile-switch.on {
  background: var(--accent);
  border-color: var(--accent);
  color: var(--text-inverse);
}

.switch-knob {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: var(--text-tertiary);
  transition: all 0.18s ease;
}

.tactile-switch.on .switch-knob {
  background: #ffffff;
}

.safety-bar {
  padding: 15px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.safety-copy {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
  color: var(--text-secondary);
}

@media (max-width: 860px) {
  .actuator-grid {
    grid-template-columns: 1fr;
  }
}
</style>
