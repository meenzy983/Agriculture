<template>
  <div class="vd-page">
    <!-- Top Action & Filter Toolbar -->
    <section class="vd-card vd-card-pad">
      <div class="vd-toolbar">
        <div class="vd-segmented">
          <button
            v-for="f in filters"
            :key="f.key"
            :class="{ active: activeFilter === f.key }"
            @click="activeFilter = f.key"
          >
            <span>{{ f.label }}</span>
            <span class="count-pill num">{{ countByFilter(f.key) }}</span>
          </button>
        </div>

        <form @submit.prevent="addGh" class="create-bar">
          <input
            v-model="ghForm.id"
            placeholder="舱室编码 (如 gh_02)"
            class="vd-input mono"
            required
          />
          <input
            v-model="ghForm.name"
            placeholder="温室名称 (如 2号草莓育苗棚)"
            class="vd-input name-inp"
            required
          />
          <button type="submit" class="vd-btn vd-btn-primary" :disabled="loading">
            <UiIcon name="plus" :size="15" />
            <span>新建舱室</span>
          </button>
        </form>
      </div>
    </section>

    <!-- Greenhouse Cards Matrix -->
    <section v-if="filteredList.length" class="matrix-grid">
      <article
        v-for="gh in filteredList"
        :key="gh.greenhouseId"
        class="vd-card gh-unit"
        :class="{ warn: gh.hasWarning, offline: gh.deviceStatus !== 'online' }"
      >
        <div class="unit-head">
          <div>
            <h3 class="unit-title">{{ gh.name }}</h3>
            <code class="unit-id mono">{{ gh.greenhouseId }}</code>
          </div>
          <span
            class="vd-badge"
            :class="gh.hasWarning ? 'vd-badge-warn' : gh.deviceStatus === 'online' ? 'vd-badge-success' : 'vd-badge-neutral'"
          >
            <span
              class="vd-dot"
              :class="gh.hasWarning ? 'vd-dot-warn' : gh.deviceStatus === 'online' ? 'vd-dot-online' : 'vd-dot-offline'"
            ></span>
            {{ gh.hasWarning ? '告警待核查' : gh.deviceStatus === 'online' ? '在线' : '离线' }}
          </span>
        </div>

        <div class="unit-metrics">
          <div class="m-box">
            <div class="m-top"><UiIcon name="thermometer" :size="14" /><span>温度</span></div>
            <strong class="num">{{ fmt(gh.latestData?.temperature) }}<small>°C</small></strong>
          </div>
          <div class="m-box">
            <div class="m-top"><UiIcon name="droplet" :size="14" /><span>湿度</span></div>
            <strong class="num">{{ fmt(gh.latestData?.humidity) }}<small>%</small></strong>
          </div>
          <div class="m-box">
            <div class="m-top"><UiIcon name="sun" :size="14" /><span>光照</span></div>
            <strong class="num">{{ fmtInt(gh.latestData?.luminance) }}<small>lx</small></strong>
          </div>
          <div class="m-box">
            <div class="m-top"><UiIcon name="sprout" :size="14" /><span>土壤</span></div>
            <strong class="num">{{ fmt(gh.latestData?.soilMoisture) }}<small>%</small></strong>
          </div>
        </div>

        <div class="unit-actuators">
          <div class="act-chip" :class="{ on: gh.latestData?.lightStatus === 'ON' }">
            <UiIcon name="lamp" :size="14" /><span>补光灯</span>
          </div>
          <div class="act-chip" :class="{ on: gh.latestData?.motorStatus === 'ON' }">
            <UiIcon name="fan" :size="14" /><span>环流风</span>
          </div>
          <div class="act-chip" :class="{ on: gh.latestData?.pumpStatus === 'ON' }">
            <UiIcon name="pump" :size="14" /><span>滴灌泵</span>
          </div>
          <div class="act-chip" :class="{ on: gh.latestData?.curtainStatus === 'ON' }">
            <UiIcon name="curtain" :size="14" /><span>遮阳帘</span>
          </div>
        </div>

        <div class="unit-actions">
          <div class="left-btns">
            <button class="vd-btn vd-btn-secondary vd-btn-sm" @click="jump(gh.greenhouseId, '/dashboard')">
              环境看板
            </button>
            <button class="vd-btn vd-btn-soft vd-btn-sm" @click="jump(gh.greenhouseId, '/device-control')">
              现场控制
            </button>
          </div>
          <button
            class="vd-btn vd-btn-ghost vd-btn-sm danger-hover"
            @click="deleteTarget = gh"
            :disabled="loading"
            title="删除该温室舱室"
          >
            <UiIcon name="trash" :size="14" />
          </button>
        </div>
      </article>
    </section>

    <section v-else class="vd-card vd-empty">
      <UiIcon name="greenhouse" :size="30" />
      <span>当前筛选条件下暂无温室舱室记录</span>
    </section>

    <!-- Delete Confirmation Modal -->
    <div v-if="deleteTarget" class="vd-modal-backdrop" @click.self="deleteTarget = null">
      <div class="vd-modal">
        <h3 class="vd-modal-title">确认移除温室舱室？</h3>
        <p class="vd-modal-desc">
          即将移除 <b>{{ deleteTarget.name }}</b>（<code class="mono">{{ deleteTarget.greenhouseId }}</code>）及其关联的设备绑定映射，此操作不可撤销。
        </p>
        <div class="modal-actions">
          <button class="vd-btn vd-btn-secondary" @click="deleteTarget = null">取消</button>
          <button class="vd-btn vd-btn-danger" :disabled="loading" @click="executeDelete">
            确认移除
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { getOverview } from '../api.js'
import http from '../utils/http.js'
import UiIcon from './UiIcon.vue'
import { useToast } from '../composables/useToast.js'

const router = useRouter()
const toast = useToast()

const overviewData = ref([])
const activeFilter = ref('all')
const loading = ref(false)
const deleteTarget = ref(null)
const ghForm = ref({ id: '', name: '' })
let timer = null

const filters = [
  { key: 'all', label: '全部舱室' },
  { key: 'online', label: '在线' },
  { key: 'offline', label: '离线' },
  { key: 'warning', label: '告警' }
]

function countByFilter(key) {
  if (key === 'online') return overviewData.value.filter(g => g.deviceStatus === 'online').length
  if (key === 'offline') return overviewData.value.filter(g => g.deviceStatus !== 'online').length
  if (key === 'warning') return overviewData.value.filter(g => g.hasWarning).length
  return overviewData.value.length
}

const filteredList = computed(() => {
  const list = overviewData.value
  if (activeFilter.value === 'online') return list.filter(g => g.deviceStatus === 'online')
  if (activeFilter.value === 'offline') return list.filter(g => g.deviceStatus !== 'online')
  if (activeFilter.value === 'warning') return list.filter(g => g.hasWarning)
  return list
})

function fmt(v) {
  return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'
}

function fmtInt(v) {
  return v != null && !isNaN(v) ? Math.round(Number(v)) : '--'
}

function jump(ghId, path) {
  localStorage.setItem('currentGreenhouseId', ghId)
  router.push(path)
}

async function refresh() {
  try {
    const res = await getOverview()
    if (res?.data) overviewData.value = res.data
  } catch {}
}

async function addGh() {
  if (loading.value) return
  loading.value = true
  try {
    await http.post('/greenhouse', {
      greenhouseId: ghForm.value.id.trim(),
      name: ghForm.value.name.trim()
    })
    toast.success(`温室舱室「${ghForm.value.name}」已创建`)
    ghForm.value = { id: '', name: '' }
    await refresh()
  } catch (e) {
    toast.error('创建失败：' + e.message)
  } finally {
    loading.value = false
  }
}

async function executeDelete() {
  if (!deleteTarget.value || loading.value) return
  const target = deleteTarget.value
  loading.value = true
  try {
    await http.delete('/greenhouse/' + encodeURIComponent(target.greenhouseId))
    toast.success(`已移除温室「${target.name}」`)
    deleteTarget.value = null
    await refresh()
  } catch (e) {
    toast.error('移除失败：' + e.message)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  refresh()
  timer = setInterval(refresh, 20000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.count-pill {
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 11px;
  background: var(--bg-muted);
  color: var(--text-secondary);
}

.vd-segmented button.active .count-pill {
  background: var(--accent-soft);
  color: var(--accent);
}

.create-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.name-inp {
  min-width: 200px;
}

.matrix-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(330px, 1fr));
  gap: 16px;
}

.gh-unit {
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.gh-unit:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-sm);
  border-color: var(--border-strong);
}

.gh-unit.warn {
  border-color: rgba(204, 122, 20, 0.38);
}

.gh-unit.offline {
  opacity: 0.72;
}

.unit-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.unit-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.unit-id {
  font-size: 12px;
  color: var(--text-tertiary);
}

.unit-metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
}

.m-box {
  padding: 10px 8px;
  border-radius: 10px;
  background: var(--bg-canvas);
  border: 1px solid var(--border-subtle);
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.m-top {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  color: var(--text-tertiary);
}

.m-box strong {
  font-size: 15.5px;
  font-weight: 750;
  color: var(--text-primary);
}

.m-box small {
  font-size: 10.5px;
  font-weight: 500;
  color: var(--text-tertiary);
  margin-left: 1px;
}

.unit-actuators {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
}

.act-chip {
  padding: 6px 8px;
  border-radius: 8px;
  background: var(--bg-subtle);
  color: var(--text-tertiary);
  font-size: 11.5px;
  font-weight: 550;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
}

.act-chip.on {
  background: var(--c-success-soft);
  color: var(--c-success);
  font-weight: 650;
}

.unit-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 12px;
  border-top: 1px solid var(--border-subtle);
}

.left-btns {
  display: flex;
  gap: 8px;
}

.danger-hover:hover {
  background: var(--c-danger-soft);
  color: var(--c-danger);
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 720px) {
  .unit-metrics,
  .unit-actuators {
    grid-template-columns: repeat(2, 1fr);
  }
  .create-bar {
    width: 100%;
  }
  .create-bar input {
    flex: 1;
  }
}
</style>
