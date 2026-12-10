<template>
  <div class="vd-page">
    <!-- Sticky Telemetry Toolbar -->
    <section class="vd-card vd-card-pad">
      <div class="vd-toolbar">
        <div class="vd-toolbar-group">
          <select v-model="currentGreenhouseId" class="vd-select">
            <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">
              {{ g.name }} ({{ g.greenhouseId }})
            </option>
          </select>

          <div class="vd-segmented">
            <button
              v-for="r in timeRanges"
              :key="r.value"
              :class="{ active: timeRange === r.value }"
              @click="timeRange = r.value"
            >
              {{ r.label }}
            </button>
          </div>
        </div>

        <div class="vd-toolbar-group">
          <span class="sync-indicator num">
            <span class="vd-dot" :class="wsConnected ? 'vd-dot-online' : 'vd-dot-offline'"></span>
            {{ wsConnected ? 'WS 实时推送' : 'HTTP 轮询' }} · {{ updateTime }}
          </span>
          <button class="vd-btn vd-btn-secondary" @click="showCompare = !showCompare">
            <UiIcon name="history" :size="15" />
            <span>{{ showCompare ? '收起对比' : '跨时段比对' }}</span>
          </button>
          <button class="vd-btn vd-btn-primary" @click="exportData">
            <UiIcon name="download" :size="15" />
            <span>导出 CSV</span>
          </button>
        </div>
      </div>
    </section>

    <!-- 4 Precision Sensor KPI Cards -->
    <section class="sensor-kpis">
      <article v-for="card in sensorCards" :key="card.key" class="vd-card sensor-card">
        <div class="sc-top">
          <div class="sc-label">
            <div class="sc-icon" :style="{ background: card.soft, color: card.color }">
              <UiIcon :name="card.icon" :size="16" />
            </div>
            <span>{{ card.title }}</span>
          </div>
          <span class="vd-badge" :class="card.badgeClass">{{ card.statusText }}</span>
        </div>

        <div class="sc-value">
          <strong class="num">{{ card.current }}</strong>
          <span class="sc-unit">{{ card.unit }}</span>
        </div>

        <div class="sc-meter">
          <div
            class="sc-meter-fill"
            :style="{ width: card.pct + '%', background: card.color }"
          ></div>
        </div>

        <div class="sc-foot">
          <span>时段均值 <b class="num">{{ card.average }}{{ card.unit }}</b></span>
          <span class="num">参考区间 {{ card.ideal }}</span>
        </div>
      </article>
    </section>

    <!-- Period Comparison Drawer -->
    <section v-if="showCompare" class="vd-card vd-card-pad">
      <div class="vd-card-header">
        <div>
          <div class="vd-card-title">
            <UiIcon name="history" :size="17" />
            <span>双时段环境均值对比分析</span>
          </div>
          <div class="vd-card-sub">选取任意两个历史时间窗口，量化对比四项微气候指标偏移幅度</div>
        </div>
      </div>

      <div class="compare-controls">
        <div class="cmp-group">
          <span class="vd-label">基准时段 A</span>
          <div class="cmp-inputs">
            <input v-model="compare.a.start" type="datetime-local" class="vd-input mono" />
            <span>至</span>
            <input v-model="compare.a.end" type="datetime-local" class="vd-input mono" />
          </div>
        </div>
        <div class="cmp-group">
          <span class="vd-label">对照时段 B</span>
          <div class="cmp-inputs">
            <input v-model="compare.b.start" type="datetime-local" class="vd-input mono" />
            <span>至</span>
            <input v-model="compare.b.end" type="datetime-local" class="vd-input mono" />
          </div>
        </div>
        <button class="vd-btn vd-btn-primary" @click="runCompare">执行对比计算</button>
      </div>

      <div v-if="compareResult" class="vd-table-wrap" style="margin-top: 16px">
        <table class="vd-table">
          <thead>
            <tr>
              <th>环境指标</th>
              <th>时段 A 均值</th>
              <th>时段 B 均值</th>
              <th>变化量 (B - A)</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in compareRows" :key="row.label">
              <td>{{ row.label }}</td>
              <td class="num">{{ fmt(row.a) }} {{ row.unit }}</td>
              <td class="num">{{ fmt(row.b) }} {{ row.unit }}</td>
              <td class="num" :class="diffClass(row.b - row.a)">
                {{ diffFmt(row.b - row.a) }} {{ row.unit }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- Charts Grid (2x2 Bento) -->
    <section class="charts-bento">
      <div class="vd-card vd-card-pad">
        <div class="vd-card-header">
          <div class="vd-card-title">
            <UiIcon name="thermometer" :size="16" />
            <span>空气温度变化曲线 (°C)</span>
          </div>
          <span class="vd-card-sub num">聚合粒度: {{ currentIntervalLabel }}</span>
        </div>
        <div ref="tempChartEl" class="chart-canvas"></div>
      </div>

      <div class="vd-card vd-card-pad">
        <div class="vd-card-header">
          <div class="vd-card-title">
            <UiIcon name="droplet" :size="16" />
            <span>空气与土壤湿度趋势 (%)</span>
          </div>
          <span class="vd-card-sub">双曲线协同参照</span>
        </div>
        <div ref="humChartEl" class="chart-canvas"></div>
      </div>

      <div class="vd-card vd-card-pad">
        <div class="vd-card-header">
          <div class="vd-card-title">
            <UiIcon name="sun" :size="16" />
            <span>光合有效光照强度 (Lux)</span>
          </div>
        </div>
        <div ref="lightChartEl" class="chart-canvas"></div>
      </div>

      <div class="vd-card vd-card-pad">
        <div class="vd-card-header">
          <div class="vd-card-title">
            <UiIcon name="sliders" :size="16" />
            <span>现场执行器实时运行状态</span>
          </div>
          <router-link to="/device-control" class="vd-btn vd-btn-soft vd-btn-sm">前往控制</router-link>
        </div>
        <div ref="devChartEl" class="chart-canvas"></div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart, BarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, ToolboxComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

import { getSensorData, getHistoryData, getExportUrl } from '../api.js'
import { useGreenhouse } from '../composables/useGreenhouse.js'
import { useTheme } from '../composables/useTheme.js'
import { useToast } from '../composables/useToast.js'
import { sensorWS, normalizeData } from '../utils/websocket.js'
import UiIcon from './UiIcon.vue'

echarts.use([LineChart, BarChart, GridComponent, TooltipComponent, ToolboxComponent, LegendComponent, CanvasRenderer])

const { greenhouses, currentGreenhouseId, initGreenhouseSelect } = useGreenhouse()
const { theme } = useTheme()
const toast = useToast()

const timeRanges = [
  { value: '1h', label: '近 1 小时', interval: '5m', intervalLabel: '5 分钟' },
  { value: '6h', label: '近 6 小时', interval: '30m', intervalLabel: '30 分钟' },
  { value: '24h', label: '近 24 小时', interval: 'hour', intervalLabel: '1 小时' },
  { value: '7d', label: '近 7 天', interval: 'day', intervalLabel: '1 天' }
]
const timeRange = ref('6h')
const updateTime = ref('--:--:--')
const rt = ref({})
const historyPoints = ref([])
const avg = ref({ temp: null, hum: null, light: null, soil: null })
const wsConnected = ref(false)
const lastWsUpdate = ref(0)

const tempChartEl = ref(null)
const humChartEl = ref(null)
const lightChartEl = ref(null)
const devChartEl = ref(null)
let chartInstances = {}
let isDestroyed = false
let refreshTimer = null
let httpPollingTimer = null

const currentIntervalLabel = computed(() =>
  timeRanges.find(r => r.value === timeRange.value)?.intervalLabel || '1 小时'
)

function fmt(v) {
  return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'
}

function clampPct(val, max) {
  if (val == null || isNaN(val)) return 0
  return Math.min(100, Math.max(4, Math.round((Number(val) / max) * 100)))
}

const sensorCards = computed(() => {
  const t = Number(rt.value.Temperature)
  const h = Number(rt.value.Humidity)
  const l = Number(rt.value.Luminance)
  const s = Number(rt.value.SoilMoisture)

  const tempStatus = isNaN(t)
    ? { text: '待采样', cls: 'vd-badge-neutral' }
    : t > 32 ? { text: '偏高预警', cls: 'vd-badge-warn' }
    : t < 14 ? { text: '偏低注意', cls: 'vd-badge-info' }
    : { text: '适宜区间', cls: 'vd-badge-success' }

  const humStatus = isNaN(h)
    ? { text: '待采样', cls: 'vd-badge-neutral' }
    : h > 85 ? { text: '高湿注意', cls: 'vd-badge-warn' }
    : h < 35 ? { text: '偏干补湿', cls: 'vd-badge-warn' }
    : { text: '适宜区间', cls: 'vd-badge-success' }

  const lightStatus = isNaN(l)
    ? { text: '待采样', cls: 'vd-badge-neutral' }
    : l < 200 ? { text: '弱光状态', cls: 'vd-badge-info' }
    : { text: '光照充足', cls: 'vd-badge-success' }

  const soilStatus = isNaN(s)
    ? { text: '待采样', cls: 'vd-badge-neutral' }
    : s < 25 ? { text: '需滴灌补水', cls: 'vd-badge-warn' }
    : { text: '墒情良好', cls: 'vd-badge-success' }

  return [
    {
      key: 'temp',
      title: '空气温度',
      icon: 'thermometer',
      current: fmt(rt.value.Temperature),
      average: fmt(avg.value.temp),
      unit: '°C',
      ideal: '16 ~ 30°C',
      pct: clampPct(t, 45),
      color: 'var(--c-temp)',
      soft: 'var(--c-temp-soft)',
      statusText: tempStatus.text,
      badgeClass: tempStatus.cls
    },
    {
      key: 'hum',
      title: '空气相对湿度',
      icon: 'droplet',
      current: fmt(rt.value.Humidity),
      average: fmt(avg.value.hum),
      unit: '%',
      ideal: '45 ~ 80%',
      pct: clampPct(h, 100),
      color: 'var(--c-hum)',
      soft: 'var(--c-hum-soft)',
      statusText: humStatus.text,
      badgeClass: humStatus.cls
    },
    {
      key: 'light',
      title: '环境光照度',
      icon: 'sun',
      current: rt.value.Luminance != null && !isNaN(rt.value.Luminance) ? String(Math.round(Number(rt.value.Luminance))) : '--',
      average: avg.value.light != null ? String(Math.round(avg.value.light)) : '--',
      unit: ' lx',
      ideal: '300 ~ 1200 lx',
      pct: clampPct(l, 1500),
      color: 'var(--c-light)',
      soft: 'var(--c-light-soft)',
      statusText: lightStatus.text,
      badgeClass: lightStatus.cls
    },
    {
      key: 'soil',
      title: '土壤体积含水率',
      icon: 'sprout',
      current: fmt(rt.value.SoilMoisture),
      average: fmt(avg.value.soil),
      unit: '%',
      ideal: '30 ~ 70%',
      pct: clampPct(s, 100),
      color: 'var(--c-soil)',
      soft: 'var(--c-soil-soft)',
      statusText: soilStatus.text,
      badgeClass: soilStatus.cls
    }
  ]
})

// ---- Period Compare ----
const showCompare = ref(false)
const compare = ref({ a: { start: '', end: '' }, b: { start: '', end: '' } })
const compareResult = ref(null)

const compareRows = computed(() => {
  if (!compareResult.value) return []
  const r = compareResult.value
  return [
    { label: '空气温度', a: r.tempA, b: r.tempB, unit: '°C' },
    { label: '空气湿度', a: r.humA, b: r.humB, unit: '%' },
    { label: '光照强度', a: r.lightA, b: r.lightB, unit: 'lx' },
    { label: '土壤湿度', a: r.soilA, b: r.soilB, unit: '%' }
  ]
})

function diffFmt(v) {
  return v != null && !isNaN(v) ? (v > 0 ? '+' : '') + v.toFixed(1) : '--'
}

function diffClass(v) {
  if (v == null || isNaN(v) || v === 0) return ''
  return v > 0 ? 'diff-pos' : 'diff-neg'
}

function avgOf(arr, key) {
  const vs = arr.map(d => d[key]).filter(v => v != null && !isNaN(v))
  return vs.length ? vs.reduce((a, b) => a + b, 0) / vs.length : null
}

async function runCompare() {
  const { a, b } = compare.value
  if (!a.start || !a.end || !b.start || !b.end) {
    toast.info('请先完整选择两个对比时段的起止时间')
    return
  }
  try {
    const [resA, resB] = await Promise.all([
      getHistoryData(currentGreenhouseId.value, a.start, a.end, 'hour'),
      getHistoryData(currentGreenhouseId.value, b.start, b.end, 'hour')
    ])
    const dataA = resA?.data || []
    const dataB = resB?.data || []
    compareResult.value = {
      tempA: avgOf(dataA, 'avg_temperature'),
      tempB: avgOf(dataB, 'avg_temperature'),
      humA: avgOf(dataA, 'avg_humidity'),
      humB: avgOf(dataB, 'avg_humidity'),
      lightA: avgOf(dataA, 'avg_light') ?? avgOf(dataA, 'avg_luminance'),
      lightB: avgOf(dataB, 'avg_light') ?? avgOf(dataB, 'avg_luminance'),
      soilA: avgOf(dataA, 'avg_soil_moisture'),
      soilB: avgOf(dataB, 'avg_soil_moisture')
    }
  } catch (e) {
    toast.error('对比查询失败：' + e.message)
  }
}

function exportData() {
  if (!currentGreenhouseId.value) return
  const hours = { '1h': 1, '6h': 6, '24h': 24, '7d': 168 }
  const now = new Date()
  const start = new Date(now.getTime() - (hours[timeRange.value] || 6) * 3600 * 1000)
  const url = getExportUrl(currentGreenhouseId.value, start.toISOString(), now.toISOString(), 'csv')
  const link = document.createElement('a')
  link.href = url
  link.download = `sensor_${currentGreenhouseId.value}_${timeRange.value}.csv`
  link.click()
  toast.success('正在导出传感器 CSV 数据')
}

// ---- Theme-Adaptive ECharts ----
function getPalette() {
  const isDark = theme.value === 'dark'
  return {
    text: isDark ? '#97a89e' : '#58675e',
    gridLine: isDark ? 'rgba(236, 242, 238, 0.07)' : 'rgba(20, 33, 26, 0.07)',
    axisLine: isDark ? 'rgba(236, 242, 238, 0.14)' : 'rgba(20, 33, 26, 0.14)',
    tooltipBg: isDark ? '#18231d' : '#ffffff',
    tooltipBorder: isDark ? 'rgba(236,242,238,0.16)' : 'rgba(20,33,26,0.12)',
    tooltipText: isDark ? '#ecf2ee' : '#14211a',
    temp: isDark ? '#f07b58' : '#d95d39',
    hum: isDark ? '#46b0d0' : '#1b7895',
    soil: isDark ? '#34b37e' : '#177a54',
    light: isDark ? '#e5a93c' : '#c88719',
    offBar: isDark ? '#2a3830' : '#dce1d8'
  }
}

function initCharts() {
  disposeCharts()
  if (tempChartEl.value) chartInstances.temp = echarts.init(tempChartEl.value)
  if (humChartEl.value) chartInstances.hum = echarts.init(humChartEl.value)
  if (lightChartEl.value) chartInstances.light = echarts.init(lightChartEl.value)
  if (devChartEl.value) chartInstances.dev = echarts.init(devChartEl.value)
  renderCharts()
}

function renderCharts() {
  const p = getPalette()
  const baseAxis = {
    axisLine: { lineStyle: { color: p.axisLine } },
    axisLabel: { color: p.text, fontSize: 11 },
    splitLine: { lineStyle: { color: p.gridLine } }
  }
  const baseTooltip = {
    trigger: 'axis',
    backgroundColor: p.tooltipBg,
    borderColor: p.tooltipBorder,
    textStyle: { color: p.tooltipText, fontSize: 12 }
  }
  const toolbox = {
    show: true,
    right: 6,
    top: 0,
    feature: { saveAsImage: { title: '保存PNG', pixelRatio: 2 } },
    iconStyle: { borderColor: p.text }
  }

  const data = historyPoints.value
  const mapSeries = (key, fallbackKey) =>
    data
      .map(d => [d.time?.replace(' ', 'T'), d[key] ?? (fallbackKey ? d[fallbackKey] : null)])
      .filter(pt => pt[1] != null)

  const tempData = mapSeries('avg_temperature')
  const humData = mapSeries('avg_humidity')
  const soilData = mapSeries('avg_soil_moisture')
  const lightData = mapSeries('avg_light', 'avg_luminance')

  if (chartInstances.temp) {
    const sparse = tempData.length <= 3
    chartInstances.temp.setOption({
      backgroundColor: 'transparent',
      tooltip: baseTooltip,
      toolbox,
      grid: { top: 28, right: 18, bottom: 28, left: 44 },
      xAxis: { type: 'time', ...baseAxis },
      yAxis: { type: 'value', ...baseAxis },
      series: [{
        name: '空气温度',
        type: 'line',
        smooth: true,
        symbol: sparse ? 'circle' : 'none',
        symbolSize: 6,
        lineStyle: { color: p.temp, width: 2.4 },
        itemStyle: { color: p.temp },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: p.temp + '36' },
            { offset: 1, color: p.temp + '02' }
          ])
        },
        data: tempData
      }]
    }, true)
  }

  if (chartInstances.hum) {
    const sparse = humData.length <= 3
    chartInstances.hum.setOption({
      backgroundColor: 'transparent',
      tooltip: baseTooltip,
      legend: { top: 0, right: 36, textStyle: { color: p.text, fontSize: 11 } },
      toolbox,
      grid: { top: 32, right: 18, bottom: 28, left: 44 },
      xAxis: { type: 'time', ...baseAxis },
      yAxis: { type: 'value', min: 0, max: 100, ...baseAxis },
      series: [
        {
          name: '空气湿度',
          type: 'line',
          smooth: true,
          symbol: sparse ? 'circle' : 'none',
          lineStyle: { color: p.hum, width: 2.2 },
          itemStyle: { color: p.hum },
          data: humData
        },
        {
          name: '土壤含水率',
          type: 'line',
          smooth: true,
          symbol: sparse ? 'circle' : 'none',
          lineStyle: { color: p.soil, width: 2.2, type: 'dashed' },
          itemStyle: { color: p.soil },
          data: soilData
        }
      ]
    }, true)
  }

  if (chartInstances.light) {
    const sparse = lightData.length <= 3
    chartInstances.light.setOption({
      backgroundColor: 'transparent',
      tooltip: baseTooltip,
      toolbox,
      grid: { top: 28, right: 18, bottom: 28, left: 50 },
      xAxis: { type: 'time', ...baseAxis },
      yAxis: { type: 'value', ...baseAxis },
      series: [{
        name: '光照度',
        type: 'line',
        smooth: true,
        symbol: sparse ? 'circle' : 'none',
        lineStyle: { color: p.light, width: 2.4 },
        itemStyle: { color: p.light },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: p.light + '36' },
            { offset: 1, color: p.light + '02' }
          ])
        },
        data: lightData
      }]
    }, true)
  }

  renderActuatorChart()
}

function renderActuatorChart() {
  if (!chartInstances.dev) return
  const p = getPalette()
  const devs = [
    { name: '补光灯回路', on: rt.value.LightStatus === 'ON' || rt.value.LightStatus === 1 },
    { name: '环流风机组', on: rt.value.MotorStatus === 'ON' || rt.value.MotorStatus === 1 },
    { name: '滴灌水泵站', on: rt.value.PumpStatus === 'ON' || rt.value.PumpStatus === 1 },
    { name: '电动遮阳帘', on: rt.value.CurtainStatus === 'ON' || rt.value.CurtainStatus === 1 }
  ]
  chartInstances.dev.setOption({
    backgroundColor: 'transparent',
    grid: { top: 16, right: 68, bottom: 20, left: 86 },
    xAxis: { type: 'value', min: 0, max: 1, show: false },
    yAxis: {
      type: 'category',
      data: devs.map(d => d.name),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: p.text, fontSize: 12 }
    },
    series: [{
      type: 'bar',
      barWidth: 16,
      showBackground: true,
      backgroundStyle: { color: p.offBar, borderRadius: 8 },
      data: devs.map(d => ({
        value: d.on ? 1 : 0.08,
        itemStyle: {
          color: d.on ? p.soil : p.offBar,
          borderRadius: 8
        }
      })),
      label: {
        show: true,
        position: 'right',
        color: p.text,
        fontSize: 12,
        formatter: (_, idx) => (devs[idx]?.on ? '运行中' : '待命')
      }
    }]
  }, true)
}

function disposeCharts() {
  Object.values(chartInstances).forEach(c => c?.dispose())
  chartInstances = {}
}

function handleResize() {
  Object.values(chartInstances).forEach(c => c?.resize())
}

async function refreshRealtime() {
  if (!currentGreenhouseId.value || isDestroyed) return
  if (wsConnected.value && Date.now() - lastWsUpdate.value < 5000) return
  try {
    const r = await getSensorData(currentGreenhouseId.value)
    if (r?.data && !isDestroyed) {
      rt.value = r.data
      updateTime.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
      renderActuatorChart()
    }
  } catch {}
}

async function refreshHistory() {
  if (!currentGreenhouseId.value || isDestroyed) return
  try {
    const hoursMap = { '1h': 1, '6h': 6, '24h': 24, '7d': 168 }
    const interval = timeRanges.find(r => r.value === timeRange.value)?.interval || 'hour'
    const now = new Date()
    const start = new Date(now.getTime() - (hoursMap[timeRange.value] || 6) * 3600 * 1000)
    const res = await getHistoryData(currentGreenhouseId.value, start.toISOString(), now.toISOString(), interval)
    const data = res?.data || []
    if (isDestroyed) return
    historyPoints.value = data
    avg.value = {
      temp: avgOf(data, 'avg_temperature'),
      hum: avgOf(data, 'avg_humidity'),
      light: avgOf(data, 'avg_light') ?? avgOf(data, 'avg_luminance'),
      soil: avgOf(data, 'avg_soil_moisture')
    }
    renderCharts()
  } catch {}
}

async function refreshAll() {
  await Promise.all([refreshRealtime(), refreshHistory()])
}

watch(theme, () => renderCharts())

watch(currentGreenhouseId, (id) => {
  if (id && !isDestroyed) {
    sensorWS.connect(id)
    refreshAll()
  }
})

watch(timeRange, () => refreshHistory())

onMounted(async () => {
  await initGreenhouseSelect()
  initCharts()
  await refreshAll()

  sensorWS.onData(raw => {
    if (isDestroyed) return
    const payload = raw && raw.type === 'sensor_data' && raw.data ? raw.data : raw
    const normalized = normalizeData(payload)
    if (!normalized) return
    wsConnected.value = true
    lastWsUpdate.value = Date.now()
    rt.value = normalized
    updateTime.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
    renderActuatorChart()
  })
  if (currentGreenhouseId.value) {
    sensorWS.connect(currentGreenhouseId.value)
  }

  httpPollingTimer = setInterval(refreshRealtime, 5000)
  refreshTimer = setInterval(refreshHistory, 30000)
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  isDestroyed = true
  sensorWS.disconnect()
  if (refreshTimer) clearInterval(refreshTimer)
  if (httpPollingTimer) clearInterval(httpPollingTimer)
  window.removeEventListener('resize', handleResize)
  disposeCharts()
})
</script>

<style scoped>
.sync-indicator {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  color: var(--text-tertiary);
  padding: 0 8px;
}

.sensor-kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.sensor-card {
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.sc-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.sc-label {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-secondary);
}

.sc-icon {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  display: grid;
  place-items: center;
}

.sc-value {
  display: flex;
  align-items: baseline;
  gap: 4px;
}

.sc-value strong {
  font-size: 30px;
  font-weight: 750;
  letter-spacing: -0.03em;
  line-height: 1.05;
  color: var(--text-primary);
}

.sc-unit {
  font-size: 13px;
  font-weight: 500;
  color: var(--text-tertiary);
}

.sc-meter {
  height: 5px;
  border-radius: 999px;
  background: var(--bg-subtle);
  overflow: hidden;
}

.sc-meter-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.4s ease;
}

.sc-foot {
  display: flex;
  justify-content: space-between;
  font-size: 11.5px;
  color: var(--text-tertiary);
}

.sc-foot b {
  color: var(--text-secondary);
}

.compare-controls {
  display: flex;
  align-items: flex-end;
  flex-wrap: wrap;
  gap: 16px;
}

.cmp-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.cmp-inputs {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: var(--text-tertiary);
}

.diff-pos { color: var(--c-temp); font-weight: 650; }
.diff-neg { color: var(--c-success); font-weight: 650; }

.charts-bento {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.chart-canvas {
  width: 100%;
  height: 270px;
}

@media (max-width: 1120px) {
  .sensor-kpis {
    grid-template-columns: repeat(2, 1fr);
  }
  .charts-bento {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 600px) {
  .sensor-kpis {
    grid-template-columns: 1fr;
  }
  .cmp-inputs {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
