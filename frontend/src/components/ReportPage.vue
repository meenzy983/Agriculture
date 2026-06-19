<template>
  <div class="report-page nx-enter">
    <h2 class="nx-title">📊 数据报表</h2>
    <div class="nx-panel filters">
      <div class="nx-scanline"></div>
      <div class="filter-row">
        <select v-model="greenhouseId" class="nx-input sel">
          <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">{{ g.name }}</option>
        </select>
        <select v-model="period" @change="load" class="nx-input sel">
          <option value="daily">日报</option>
          <option value="weekly">周报</option>
          <option value="monthly">月报</option>
        </select>
        <button class="nx-btn" @click="load">生成报表</button>
      </div>
    </div>

    <div v-if="report" class="report-content">
      <div class="report-header nx-panel">
        <div class="nx-scanline"></div>
        <div class="rh-info">
          <h3>{{ periodLabel }}报表</h3>
          <p class="mono">{{ report.startTime?.replace('T',' ').substring(0,19) }} → {{ report.endTime?.replace('T',' ').substring(0,19) }}</p>
          <p class="mono">共 {{ report.totalRecords }} 条记录</p>
        </div>
      </div>

      <div class="metric-cards">
        <div v-for="m in metricItems" :key="m.key" class="metric-card nx-panel">
          <div class="nx-scanline"></div>
          <div class="mc-head"><span>{{ m.icon }} {{ m.label }}</span><small>{{ m.unit }}</small></div>
          <div v-if="report[m.key]?.count" class="mc-stats">
            <div class="mc-row"><span>均值</span><strong>{{ fmt(report[m.key].avg) }}</strong></div>
            <div class="mc-row"><span>最小</span><strong>{{ fmt(report[m.key].min) }}</strong></div>
            <div class="mc-row"><span>最大</span><strong>{{ fmt(report[m.key].max) }}</strong></div>
            <div class="mc-row"><span>中位数</span><strong>{{ fmt(report[m.key].median) }}</strong></div>
            <div class="mc-row"><span>采样数</span><strong>{{ report[m.key].count }}</strong></div>
          </div>
          <div v-else class="mc-empty">暂无数据</div>
        </div>
      </div>
    </div>
    <div v-else class="nx-panel nx-empty" style="padding:60px;text-align:center">
      <div class="nx-scanline"></div>
      选择大棚和时间范围，点击生成报表
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue';
import { getReportSummary } from '../api.js';
import { useGreenhouse } from '../composables/useGreenhouse.js';

const { greenhouses, currentGreenhouseId, initGreenhouseSelect } = useGreenhouse();
const greenhouseId = ref('');
const period = ref('daily');
const report = ref(null);

const periodLabel = computed(() => ({ daily: '日', weekly: '周', monthly: '月' }[period.value] || ''));

const metricItems = [
  { key: 'temperature', label: '温度', icon: '🌡', unit: '°C' },
  { key: 'humidity', label: '湿度', icon: '💧', unit: '%' },
  { key: 'light', label: '光照', icon: '☀', unit: 'lux' },
  { key: 'soilMoisture', label: '土壤湿度', icon: '🌱', unit: '%' },
];

function fmt(v) { return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'; }

async function load() {
  if (!greenhouseId.value) return;
  try {
    const res = await getReportSummary(greenhouseId.value, period.value);
    if (res?.data) report.value = res.data;
  } catch {}
}

onMounted(async () => {
  await initGreenhouseSelect();
  if (currentGreenhouseId.value) { greenhouseId.value = currentGreenhouseId.value; load(); }
});
</script>

<style scoped>
.report-page { max-width: 1100px; }
.filters { padding: var(--space-lg); margin-bottom: var(--space-md); }
.filter-row { display: flex; gap: var(--space-sm); flex-wrap: wrap; align-items: center; }
.sel { width: auto; padding: 8px 14px; }

.report-header { padding: var(--space-lg); margin-bottom: var(--space-md); }
.rh-info h3 { font-size: 1.1rem; margin-bottom: 8px; }
.rh-info p { font-size: .76rem; color: var(--text-dim); margin-top: 4px; }

.metric-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: var(--space-md); }
.metric-card { padding: var(--space-lg); }
.mc-head { display: flex; justify-content: space-between; margin-bottom: 14px; font-weight: 700; }
.mc-head small { font-size: .64rem; color: var(--text-muted); font-family: var(--font-mono); }
.mc-stats { display: flex; flex-direction: column; gap: 6px; }
.mc-row { display: flex; justify-content: space-between; font-size: .82rem; }
.mc-row span { color: var(--text-muted); font-family: var(--font-mono); font-size: .72rem; }
.mc-row strong { font-family: var(--font-mono); color: var(--cyan); }
.mc-empty { text-align: center; padding: 20px; color: var(--text-muted); font-family: var(--font-mono); font-size: .8rem; }
.mono { font-family: var(--font-mono); }
</style>
