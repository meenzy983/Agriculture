<template>
  <div class="vd-page">
    <!-- Top Executive KPI Bento Row -->
    <section class="kpi-row">
      <article class="vd-card kpi-card brand-kpi">
        <div class="kpi-copy">
          <span class="kpi-eyebrow">{{ timeGreeting }}，{{ username }}</span>
          <h2 class="kpi-headline">{{ operationAdvice.title }}</h2>
          <p class="kpi-desc">{{ operationAdvice.detail }}</p>
        </div>
        <div class="health-ring-box">
          <svg viewBox="0 0 80 80" class="health-svg">
            <circle cx="40" cy="40" r="33" class="ring-track" />
            <circle
              cx="40"
              cy="40"
              r="33"
              class="ring-value"
              :stroke-dasharray="207.3"
              :stroke-dashoffset="ringOffset"
            />
          </svg>
          <div class="ring-center">
            <strong class="num">{{ healthScore }}</strong>
            <span>健康分</span>
          </div>
        </div>
      </article>

      <article class="vd-card kpi-stat">
        <div class="stat-head">
          <span>温室舱室总数</span>
          <div class="stat-icon accent"><UiIcon name="greenhouse" :size="17" /></div>
        </div>
        <strong class="stat-num num">{{ overview.length }}</strong>
        <span class="stat-foot">全域纳入环控监测</span>
      </article>

      <article class="vd-card kpi-stat">
        <div class="stat-head">
          <span>实时在线舱室</span>
          <div class="stat-icon success"><UiIcon name="activity" :size="17" /></div>
        </div>
        <strong class="stat-num num success-text">{{ onlineCount }}</strong>
        <span class="stat-foot">{{ offlineCount ? `${offlineCount} 座舱室处于离线待命` : '所有网关遥测链路正常' }}</span>
      </article>

      <article class="vd-card kpi-stat">
        <div class="stat-head">
          <span>待处置告警</span>
          <div class="stat-icon" :class="activeWarnings.length ? 'warn' : 'neutral'">
            <UiIcon name="bell" :size="17" />
          </div>
        </div>
        <strong class="stat-num num" :class="{ 'warn-text': activeWarnings.length }">
          {{ activeWarnings.length }}
        </strong>
        <span class="stat-foot">{{ activeWarnings.length ? '建议优先核查越界指标' : '当前无未闭环阈值告警' }}</span>
      </article>
    </section>

    <!-- Main 2-Column Operations Layout -->
    <section class="home-bento">
      <!-- Left: Live Greenhouse Bay Matrix -->
      <div class="vd-card vd-card-pad">
        <div class="vd-card-header">
          <div>
            <div class="vd-card-title">
              <UiIcon name="greenhouse" :size="17" />
              <span>温室舱室实时运行矩阵</span>
            </div>
            <div class="vd-card-sub">每 15 秒同步各舱室最新环境快照与四路执行器工况</div>
          </div>
          <router-link to="/overview" class="vd-btn vd-btn-secondary vd-btn-sm">
            <span>管理舱室</span>
            <UiIcon name="arrow-right" :size="14" />
          </router-link>
        </div>

        <div v-if="overview.length" class="bay-matrix">
          <div
            v-for="gh in overview"
            :key="gh.greenhouseId"
            class="bay-tile"
            :class="{ warning: gh.hasWarning, offline: gh.deviceStatus !== 'online' }"
          >
            <div class="bay-top">
              <div>
                <div class="bay-name">{{ gh.name }}</div>
                <div class="bay-code mono">{{ gh.greenhouseId }}</div>
              </div>
              <span
                class="vd-badge"
                :class="gh.hasWarning ? 'vd-badge-warn' : gh.deviceStatus === 'online' ? 'vd-badge-success' : 'vd-badge-neutral'"
              >
                <span
                  class="vd-dot"
                  :class="gh.hasWarning ? 'vd-dot-warn' : gh.deviceStatus === 'online' ? 'vd-dot-online' : 'vd-dot-offline'"
                ></span>
                {{ gh.hasWarning ? '存在告警' : gh.deviceStatus === 'online' ? '在线运行' : '网关离线' }}
              </span>
            </div>

            <div class="bay-readings">
              <div class="reading-cell">
                <span class="r-label">空气温度</span>
                <strong class="num">{{ fmt(gh.latestData?.temperature) }}<small>°C</small></strong>
              </div>
              <div class="reading-cell">
                <span class="r-label">空气湿度</span>
                <strong class="num">{{ fmt(gh.latestData?.humidity) }}<small>%</small></strong>
              </div>
              <div class="reading-cell">
                <span class="r-label">光照强度</span>
                <strong class="num">{{ fmtInt(gh.latestData?.luminance) }}<small>lx</small></strong>
              </div>
              <div class="reading-cell">
                <span class="r-label">土壤含水</span>
                <strong class="num">{{ fmt(gh.latestData?.soilMoisture) }}<small>%</small></strong>
              </div>
            </div>

            <div class="bay-footer">
              <div class="actuator-pills">
                <span :class="{ on: gh.latestData?.lightStatus === 'ON' }">补光</span>
                <span :class="{ on: gh.latestData?.motorStatus === 'ON' }">通风</span>
                <span :class="{ on: gh.latestData?.pumpStatus === 'ON' }">滴灌</span>
                <span :class="{ on: gh.latestData?.curtainStatus === 'ON' }">遮阳</span>
              </div>
              <div class="bay-links">
                <button class="link-chip" @click="goToGreenhouse(gh.greenhouseId, '/dashboard')">趋势</button>
                <button class="link-chip primary" @click="goToGreenhouse(gh.greenhouseId, '/device-control')">控制</button>
              </div>
            </div>
          </div>
        </div>
        <div v-else class="vd-empty">
          <UiIcon name="greenhouse" :size="28" />
          <span>暂未接入温室舱室，可前往「温室矩阵」页面新建并绑定采集网关</span>
        </div>
      </div>

      <!-- Right Column: Active Alerts + Quick Navigation -->
      <aside class="side-stack">
        <div class="vd-card vd-card-pad">
          <div class="vd-card-header">
            <div class="vd-card-title">
              <UiIcon name="bell" :size="17" />
              <span>活跃告警处置台</span>
            </div>
            <router-link to="/linkage-log" class="vd-card-sub link-hover">查看全部 →</router-link>
          </div>

          <div v-if="activeWarnings.length" class="warning-feed">
            <div v-for="w in activeWarnings.slice(0, 5)" :key="w.id" class="warning-item">
              <div class="warning-meta">
                <span class="mono warn-gh">{{ w.deviceName || 'gh_01' }}</span>
                <span class="mono warn-time">{{ formatShortTime(w.time) }}</span>
              </div>
              <p class="warning-text">{{ formatWarningContent(w.content) }}</p>
              <div class="warning-actions">
                <button
                  v-if="w.status === 'active' || !w.status"
                  class="vd-btn vd-btn-secondary vd-btn-sm"
                  @click="ackWarning(w.id)"
                >
                  确认知悉
                </button>
                <button class="vd-btn vd-btn-soft vd-btn-sm" @click="closeWarning(w.id)">
                  标记消警
                </button>
              </div>
            </div>
          </div>
          <div v-else class="calm-banner">
            <UiIcon name="check" :size="20" />
            <div>
              <strong>环境指标处于安全阈值内</strong>
              <p>所有已启用告警规则均未触发越界事件</p>
            </div>
          </div>
        </div>

        <div class="vd-card vd-card-pad">
          <div class="vd-card-header">
            <div class="vd-card-title">
              <UiIcon name="workflow" :size="17" />
              <span>常用作业入口</span>
            </div>
          </div>
          <div class="quick-grid">
            <router-link v-for="q in quickLinks" :key="q.to" :to="q.to" class="quick-tile">
              <div class="quick-icon"><UiIcon :name="q.icon" :size="18" /></div>
              <div class="quick-text">
                <strong>{{ q.title }}</strong>
                <span>{{ q.desc }}</span>
              </div>
            </router-link>
          </div>
        </div>
      </aside>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { getOverview, getWarningList, acknowledgeWarning, resolveWarning } from '../api.js'
import UiIcon from './UiIcon.vue'
import { useToast } from '../composables/useToast.js'

const router = useRouter()
const toast = useToast()
const username = ref('用户')
const overview = ref([])
const activeWarnings = ref([])
let timer = null

const quickLinks = [
  { to: '/dashboard', icon: 'activity', title: '环境遥测看板', desc: '多指标时序曲线与导出' },
  { to: '/device-control', icon: 'sliders', title: '现场回路控制', desc: '四路执行设备即时开关' },
  { to: '/strategy', icon: 'workflow', title: '自动化与阈值', desc: '联动策略与越界规则' },
  { to: '/report', icon: 'report', title: '周期统计报表', desc: '日 / 周 / 月农艺数据汇总' }
]

const onlineCount = computed(() => overview.value.filter(g => g.deviceStatus === 'online').length)
const offlineCount = computed(() => Math.max(0, overview.value.length - onlineCount.value))

const healthScore = computed(() => {
  if (!overview.value.length) return 100
  const onlineRatio = onlineCount.value / overview.value.length
  const penalty = Math.min(activeWarnings.value.length * 8, 40)
  return Math.max(45, Math.round(onlineRatio * 100 - penalty))
})

const ringOffset = computed(() => {
  const circumference = 207.3
  const pct = Math.min(100, Math.max(0, Number(healthScore.value) || 0))
  return circumference * (1 - pct / 100)
})

const operationAdvice = computed(() => {
  if (activeWarnings.value.length > 0) {
    return {
      title: `检测到 ${activeWarnings.value.length} 条环境越界告警待处置`,
      detail: '建议先核查右侧告警详情，必要时切入现场控制开启通风、滴灌或遮阳调节。'
    }
  }
  if (offlineCount.value > 0) {
    return {
      title: `部分温室采集节点离线（${onlineCount.value}/${overview.value.length} 在线）`,
      detail: '请检查现场采集网关供电及 MQTT 通信状态，确保自动化联动持续有效。'
    }
  }
  return {
    title: '全域温室集群运行稳健',
    detail: '各项温湿度与光照指标平稳，自动化策略与实时监测链路持续巡航中。'
  }
})

const timeGreeting = computed(() => {
  const h = new Date().getHours()
  return h < 6 ? '凌晨好' : h < 9 ? '早上好' : h < 12 ? '上午好' : h < 14 ? '中午好' : h < 18 ? '下午好' : '晚上好'
})

function fmt(v) {
  return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'
}

function fmtInt(v) {
  return v != null && !isNaN(v) ? Math.round(Number(v)) : '--'
}

function formatShortTime(t) {
  if (!t) return '--'
  return String(t).replace('T', ' ').substring(5, 16)
}

function formatWarningContent(raw) {
  if (!raw) return '环境指标超出预设安全阈值'
  try {
    const obj = typeof raw === 'string' ? JSON.parse(raw) : raw
    if (obj.message) return obj.message
    if (obj.indicator) {
      const map = { Temperature: '温度', Humidity: '湿度', Luminance: '光照', SoilMoisture: '土壤湿度' }
      return `${map[obj.indicator] || obj.indicator} 当前值 ${obj.value ?? ''} 超出阈值范围`
    }
    return typeof raw === 'string' ? raw : JSON.stringify(raw)
  } catch {
    return String(raw)
  }
}

function goToGreenhouse(ghId, path) {
  localStorage.setItem('currentGreenhouseId', ghId)
  router.push(path)
}

async function refreshAll() {
  try {
    const [ovRes, warnRes] = await Promise.allSettled([
      getOverview(),
      getWarningList({ page: 1, size: 10 })
    ])
    if (ovRes.status === 'fulfilled' && ovRes.value?.data) {
      overview.value = ovRes.value.data
    }
    if (warnRes.status === 'fulfilled' && warnRes.value?.data?.records) {
      activeWarnings.value = warnRes.value.data.records.filter(w => w.status !== 'resolved')
    }
  } catch {}
}

async function ackWarning(id) {
  try {
    await acknowledgeWarning(id)
    toast.success('告警已确认知悉')
    await refreshAll()
  } catch (e) {
    toast.error(e.message)
  }
}

async function closeWarning(id) {
  try {
    await resolveWarning(id)
    toast.success('已完成消警闭环')
    await refreshAll()
  } catch (e) {
    toast.error(e.message)
  }
}

onMounted(() => {
  username.value = localStorage.getItem('username') || '环控员'
  refreshAll()
  timer = setInterval(refreshAll, 15000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.kpi-row {
  display: grid;
  grid-template-columns: 1.8fr repeat(3, 1fr);
  gap: 16px;
}

.kpi-card.brand-kpi {
  padding: 22px 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  background: linear-gradient(135deg, var(--accent-soft), transparent 72%), var(--bg-surface);
  border-color: var(--accent-border);
}

.kpi-eyebrow {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--accent);
}

.kpi-headline {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.02em;
  margin: 4px 0 6px;
  color: var(--text-primary);
}

.kpi-desc {
  font-size: 13px;
  color: var(--text-secondary);
  max-width: 460px;
}

.health-ring-box {
  position: relative;
  width: 78px;
  height: 78px;
  flex-shrink: 0;
}

.health-svg {
  width: 100%;
  height: 100%;
  transform: rotate(-90deg);
}

.ring-track {
  fill: none;
  stroke: var(--border-strong);
  stroke-width: 6;
}

.ring-value {
  fill: none;
  stroke: var(--accent);
  stroke-width: 6;
  stroke-linecap: round;
  transition: stroke-dashoffset 0.5s ease;
}

.ring-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  line-height: 1.1;
}

.ring-center strong {
  font-size: 19px;
  font-weight: 800;
  color: var(--text-primary);
}

.ring-center span {
  font-size: 10px;
  color: var(--text-tertiary);
}

.kpi-stat {
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.stat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  font-weight: 550;
  color: var(--text-secondary);
}

.stat-icon {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: grid;
  place-items: center;
}
.stat-icon.accent  { background: var(--accent-soft); color: var(--accent); }
.stat-icon.success { background: var(--c-success-soft); color: var(--c-success); }
.stat-icon.warn    { background: var(--c-warn-soft); color: var(--c-warn); }
.stat-icon.neutral { background: var(--bg-subtle); color: var(--text-tertiary); }

.stat-num {
  font-size: 30px;
  font-weight: 750;
  letter-spacing: -0.03em;
  margin: 10px 0 4px;
  line-height: 1.1;
}

.success-text { color: var(--c-success); }
.warn-text { color: var(--c-warn); }

.stat-foot {
  font-size: 12px;
  color: var(--text-tertiary);
}

.home-bento {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(320px, 1fr);
  gap: 20px;
  align-items: start;
}

.bay-matrix {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(290px, 1fr));
  gap: 14px;
}

.bay-tile {
  padding: 16px;
  border-radius: var(--radius-md);
  border: 1px solid var(--border-subtle);
  background: var(--bg-canvas);
  display: flex;
  flex-direction: column;
  gap: 14px;
  transition: border-color 0.16s ease, transform 0.16s ease;
}

.bay-tile:hover {
  border-color: var(--border-strong);
  transform: translateY(-2px);
}

.bay-tile.warning {
  border-color: rgba(204, 122, 20, 0.36);
}

.bay-tile.offline {
  opacity: 0.72;
}

.bay-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.bay-name {
  font-size: 15px;
  font-weight: 700;
  color: var(--text-primary);
}

.bay-code {
  font-size: 11.5px;
  color: var(--text-tertiary);
}

.bay-readings {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
}

.reading-cell {
  padding: 9px 11px;
  border-radius: 9px;
  background: var(--bg-surface);
  border: 1px solid var(--border-subtle);
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.r-label {
  font-size: 11px;
  color: var(--text-tertiary);
}

.reading-cell strong {
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.reading-cell small {
  font-size: 11px;
  font-weight: 500;
  color: var(--text-tertiary);
  margin-left: 2px;
}

.bay-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 4px;
}

.actuator-pills {
  display: flex;
  gap: 5px;
  flex-wrap: wrap;
}

.actuator-pills span {
  padding: 2px 7px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  background: var(--bg-subtle);
  color: var(--text-tertiary);
}

.actuator-pills span.on {
  background: var(--c-success-soft);
  color: var(--c-success);
}

.bay-links {
  display: flex;
  gap: 6px;
}

.link-chip {
  padding: 4px 10px;
  border-radius: 7px;
  font-size: 12px;
  font-weight: 600;
  background: var(--bg-surface);
  border: 1px solid var(--border-strong);
  color: var(--text-secondary);
  transition: all 0.15s ease;
}

.link-chip:hover {
  color: var(--text-primary);
  background: var(--bg-subtle);
}

.link-chip.primary {
  background: var(--accent-soft);
  border-color: var(--accent-border);
  color: var(--accent);
}
.link-chip.primary:hover {
  background: var(--accent);
  color: var(--text-inverse);
}

.side-stack {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.link-hover:hover {
  color: var(--accent);
}

.warning-feed {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.warning-item {
  padding: 12px 14px;
  border-radius: 11px;
  background: var(--c-warn-soft);
  border: 1px solid rgba(204, 122, 20, 0.22);
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.warning-meta {
  display: flex;
  justify-content: space-between;
  font-size: 11.5px;
}

.warn-gh {
  font-weight: 700;
  color: var(--c-warn);
}

.warn-time {
  color: var(--text-tertiary);
}

.warning-text {
  font-size: 13px;
  color: var(--text-primary);
}

.warning-actions {
  display: flex;
  gap: 8px;
  margin-top: 2px;
}

.calm-banner {
  padding: 20px 16px;
  border-radius: 12px;
  background: var(--c-success-soft);
  color: var(--c-success);
  display: flex;
  align-items: center;
  gap: 12px;
}

.calm-banner strong {
  display: block;
  font-size: 13.5px;
  color: var(--text-primary);
}

.calm-banner p {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 2px;
}

.quick-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.quick-tile {
  padding: 13px;
  border-radius: 11px;
  border: 1px solid var(--border-subtle);
  background: var(--bg-canvas);
  display: flex;
  align-items: flex-start;
  gap: 10px;
  transition: all 0.15s ease;
}

.quick-tile:hover {
  border-color: var(--accent-border);
  background: var(--accent-soft);
}

.quick-icon {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: var(--bg-surface);
  border: 1px solid var(--border-subtle);
  color: var(--accent);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.quick-text strong {
  display: block;
  font-size: 13px;
  font-weight: 650;
  color: var(--text-primary);
}

.quick-text span {
  display: block;
  font-size: 11.5px;
  color: var(--text-tertiary);
  margin-top: 2px;
}

@media (max-width: 1180px) {
  .kpi-row {
    grid-template-columns: 1fr 1fr;
  }
  .kpi-card.brand-kpi {
    grid-column: 1 / -1;
  }
  .home-bento {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .kpi-row,
  .quick-grid {
    grid-template-columns: 1fr;
  }
}
</style>
