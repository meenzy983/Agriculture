<template>
  <div class="vd-page">
    <!-- Filter & Period Selector -->
    <section class="vd-card vd-card-pad">
      <div class="vd-toolbar">
        <div class="vd-toolbar-group">
          <select v-model="greenhouseId" class="vd-select" @change="load">
            <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">
              {{ g.name }} ({{ g.greenhouseId }})
            </option>
          </select>

          <div class="vd-segmented">
            <button
              v-for="p in periods"
              :key="p.key"
              :class="{ active: period === p.key }"
              @click="period = p.key; load()"
            >
              {{ p.label }}
            </button>
          </div>
        </div>

        <button class="vd-btn vd-btn-primary" @click="load">
          <UiIcon name="refresh" :size="15" />
          <span>重新核算报表</span>
        </button>
      </div>
    </section>

    <template v-if="report">
      <!-- Report Metadata Banner -->
      <section class="vd-card report-summary-bar">
        <div>
          <span class="vd-badge vd-badge-success">{{ periodLabel }}度农艺环境统计报告</span>
          <h3 class="summary-heading">
            统计窗口：<span class="mono">{{ formatTime(report.startTime) }}</span> 至
            <span class="mono">{{ formatTime(report.endTime) }}</span>
          </h3>
        </div>
        <div class="sample-counter">
          <span class="vd-card-sub">有效遥测样本总量</span>
          <strong class="num">{{ report.totalRecords || 0 }}</strong>
        </div>
      </section>

      <!-- 4 Statistical Distribution Cards -->
      <section class="stats-grid">
        <article v-for="m in metricItems" :key="m.key" class="vd-card stat-sheet">
          <div class="sheet-head">
            <div class="sheet-title">
              <div class="sheet-icon" :style="{ background: m.soft, color: m.color }">
                <UiIcon :name="m.icon" :size="16" />
              </div>
              <strong>{{ m.label }}</strong>
            </div>
            <span class="mono sheet-unit">{{ m.unit }}</span>
          </div>

          <template v-if="report[m.key]?.count">
            <div class="primary-avg">
              <span class="avg-caption">周期算术均值</span>
              <strong class="num">{{ fmt(report[m.key].avg) }}<small>{{ m.unit }}</small></strong>
            </div>

            <div class="range-visual">
              <div class="range-track">
                <div class="range-bar" :style="{ background: m.color }"></div>
              </div>
              <div class="range-labels num">
                <span>最低 {{ fmt(report[m.key].min) }}</span>
                <span>中位 {{ fmt(report[m.key].median) }}</span>
                <span>最高 {{ fmt(report[m.key].max) }}</span>
              </div>
            </div>

            <div class="stat-rows">
              <div class="s-row"><span>极小值 (Min)</span><strong class="num">{{ fmt(report[m.key].min) }} {{ m.unit }}</strong></div>
              <div class="s-row"><span>中位数 (Median)</span><strong class="num">{{ fmt(report[m.key].median) }} {{ m.unit }}</strong></div>
              <div class="s-row"><span>极大值 (Max)</span><strong class="num">{{ fmt(report[m.key].max) }} {{ m.unit }}</strong></div>
              <div class="s-row"><span>有效采样点</span><strong class="num">{{ report[m.key].count }} 条</strong></div>
            </div>
          </template>
          <div v-else class="vd-empty" style="padding: 28px 0">该周期内无有效采样记录</div>
        </article>
      </section>
    </template>

    <section v-else class="vd-card vd-empty">
      <UiIcon name="report" :size="28" />
      <span>请选择温室舱室与统计周期生成环境分析报表</span>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getReportSummary } from '../api.js'
import { useGreenhouse } from '../composables/useGreenhouse.js'
import UiIcon from './UiIcon.vue'

const { greenhouses, currentGreenhouseId, initGreenhouseSelect } = useGreenhouse()
const greenhouseId = ref('')
const period = ref('daily')
const report = ref(null)

const periods = [
  { key: 'daily', label: '近 24 小时日报' },
  { key: 'weekly', label: '近 7 天周报' },
  { key: 'monthly', label: '近 30 天月报' }
]

const periodLabel = computed(() => ({ daily: '日', weekly: '周', monthly: '月' }[period.value] || '日'))

const metricItems = [
  { key: 'temperature', label: '空气温度', icon: 'thermometer', unit: '°C', color: 'var(--c-temp)', soft: 'var(--c-temp-soft)' },
  { key: 'humidity', label: '空气相对湿度', icon: 'droplet', unit: '%', color: 'var(--c-hum)', soft: 'var(--c-hum-soft)' },
  { key: 'light', label: '光照强度', icon: 'sun', unit: 'lx', color: 'var(--c-light)', soft: 'var(--c-light-soft)' },
  { key: 'soilMoisture', label: '土壤含水率', icon: 'sprout', unit: '%', color: 'var(--c-soil)', soft: 'var(--c-soil-soft)' }
]

function fmt(v) {
  return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'
}

function formatTime(t) {
  if (!t) return '--'
  return String(t).replace('T', ' ').substring(0, 19)
}

async function load() {
  if (!greenhouseId.value) return
  try {
    const res = await getReportSummary(greenhouseId.value, period.value)
    if (res?.data) report.value = res.data
  } catch {}
}

onMounted(async () => {
  await initGreenhouseSelect()
  if (currentGreenhouseId.value) {
    greenhouseId.value = currentGreenhouseId.value
    load()
  }
})
</script>

<style scoped>
.report-summary-bar {
  padding: 20px 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
}

.summary-heading {
  font-size: 15px;
  font-weight: 650;
  margin-top: 8px;
  color: var(--text-primary);
}

.sample-counter {
  text-align: right;
}

.sample-counter strong {
  display: block;
  font-size: 28px;
  font-weight: 750;
  color: var(--accent);
  line-height: 1.15;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.stat-sheet {
  padding: 22px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.sheet-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.sheet-title {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 15px;
}

.sheet-icon {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: grid;
  place-items: center;
}

.sheet-unit {
  font-size: 12px;
  color: var(--text-tertiary);
}

.primary-avg {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 12px 14px;
  border-radius: 11px;
  background: var(--bg-canvas);
  border: 1px solid var(--border-subtle);
}

.avg-caption {
  font-size: 12.5px;
  color: var(--text-secondary);
}

.primary-avg strong {
  font-size: 24px;
  font-weight: 750;
  color: var(--text-primary);
}

.primary-avg small {
  font-size: 12px;
  font-weight: 500;
  color: var(--text-tertiary);
  margin-left: 3px;
}

.range-visual {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.range-track {
  height: 6px;
  border-radius: 999px;
  background: var(--bg-subtle);
  padding: 0 12%;
}

.range-bar {
  height: 100%;
  border-radius: 999px;
  opacity: 0.75;
}

.range-labels {
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--text-tertiary);
}

.stat-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--border-subtle);
}

.s-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: var(--text-secondary);
}

.s-row strong {
  color: var(--text-primary);
}

@media (max-width: 860px) {
  .stats-grid {
    grid-template-columns: 1fr;
  }
}
</style>
