<template>
  <div v-if="isCommandMode" class="command-dashboard nx-enter">
    <section class="dash-hero">
      <div>
        <span class="eyebrow">SENSOR INTELLIGENCE</span>
        <h2>环境数据分析舱</h2>
        <p>把实时读数、时段均值和设备反馈放在一张操作图上，先判断环境是否稳定，再进入控制。</p>
      </div>
      <div class="dash-controls">
        <select v-model="currentGreenhouseId" @change="refreshAll" class="nx-input sel"><option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">{{ g.name }}</option></select>
        <select v-model="timeRange" @change="refreshAll" class="nx-input sel"><option v-for="r in timeRanges" :key="r.value" :value="r.value">{{ r.label }}</option></select>
      </div>
    </section>

    <section class="command-metrics">
      <article class="metric temp"><span>温度</span><strong>{{ fmt(rt.Temperature) }}<i>°C</i></strong><small>均值 {{ fmt(avg.temp) }}°C</small></article>
      <article class="metric hum"><span>湿度</span><strong>{{ fmt(rt.Humidity) }}<i>%</i></strong><small>均值 {{ fmt(avg.hum) }}%</small></article>
      <article class="metric light"><span>光照</span><strong>{{ fmt(rt.Luminance) }}</strong><small>均值 {{ fmt(avg.light) }}</small></article>
      <article class="metric soil"><span>土壤</span><strong>{{ fmt(rt.SoilMoisture) }}<i>%</i></strong><small>均值 {{ fmt(avg.soil) }}%</small></article>
    </section>

    <section class="analysis-layout">
      <div class="chart-command main-chart"><div class="panel-head"><span>温度趋势轨迹</span><small>{{ updateTime }}</small></div><div id="ch-temp" class="ch"></div></div>
      <div class="insight-stack">
        <div class="insight-card"><span>当前判断</span><strong>{{ insightText }}</strong><p>根据实时读数和告警策略，优先关注偏离均值的指标。</p></div>
        <div class="chart-command mini"><div class="panel-head"><span>设备状态</span><small>ACTUATORS</small></div><div id="ch-dev" class="ch mini-ch"></div></div>
      </div>
      <div class="chart-command"><div class="panel-head"><span>湿度趋势</span></div><div id="ch-hum" class="ch"></div></div>
      <div class="chart-command"><div class="panel-head"><span>光照趋势</span></div><div id="ch-light" class="ch"></div></div>
    </section>
  </div>

  <div v-else class="dash-page nx-enter">
    <div class="page-head">
      <div>
        <h2 class="nx-title">📡 数据看板</h2>
        <span class="ts"><span class="nx-dot on"></span>实时刷新 // {{ updateTime }}</span>
      </div>
      <div class="ctrls">
        <select v-model="currentGreenhouseId" @change="refreshAll" class="nx-input sel"><option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">{{ g.name }}</option></select>
        <select v-model="timeRange" @change="refreshAll" class="nx-input sel"><option v-for="r in timeRanges" :key="r.value" :value="r.value">{{ r.label }}</option></select>
      </div>
    </div>

    <div class="stat-row">
      <div class="stat nx-panel" data-accent="temp"><div class="nx-scanline"></div><div class="stat-label">🌡️ 温度</div><div class="stat-vals"><span class="rt">{{ fmt(rt.Temperature) }}<i>°</i></span><span class="avg">avg {{ fmt(avg.temp) }}°</span></div><div class="stat-sub">REALTIME / AVERAGE</div></div>
      <div class="stat nx-panel" data-accent="hum"><div class="nx-scanline"></div><div class="stat-label">💧 湿度</div><div class="stat-vals"><span class="rt">{{ fmt(rt.Humidity) }}<i>%</i></span><span class="avg">avg {{ fmt(avg.hum) }}%</span></div><div class="stat-sub">REALTIME / AVERAGE</div></div>
      <div class="stat nx-panel" data-accent="light"><div class="nx-scanline"></div><div class="stat-label">☀️ 光照</div><div class="stat-vals"><span class="rt">{{ fmt(rt.Luminance) }}</span><span class="avg">avg {{ fmt(avg.light) }}</span></div><div class="stat-sub">REALTIME / AVERAGE</div></div>
      <div class="stat nx-panel" data-accent="soil"><div class="nx-scanline"></div><div class="stat-label">🌱 土壤湿度</div><div class="stat-vals"><span class="rt">{{ fmt(rt.SoilMoisture) }}<i>%</i></span><span class="avg">avg {{ fmt(avg.soil) }}%</span></div><div class="stat-sub">REALTIME / AVERAGE</div></div>
    </div>

    <div class="chart-grid">
      <div class="chart-panel nx-panel"><div class="nx-hdr"><span>温度趋势</span></div><div id="ch-temp" class="ch"></div></div>
      <div class="chart-panel nx-panel"><div class="nx-hdr"><span>湿度趋势</span></div><div id="ch-hum" class="ch"></div></div>
      <div class="chart-panel nx-panel"><div class="nx-hdr"><span>光照趋势</span></div><div id="ch-light" class="ch"></div></div>
      <div class="chart-panel nx-panel"><div class="nx-hdr"><span>设备状态</span></div><div id="ch-dev" class="ch"></div></div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch, computed } from 'vue';
import * as echarts from 'echarts';
import { getSensorData, getHistoryData } from '../api.js';
import { useGreenhouse } from '../composables/useGreenhouse.js';
import { useUiMode } from '../composables/useUiMode';
import { sensorWS, normalizeData } from '../utils/websocket.js';

const { isCommandMode } = useUiMode();

const { greenhouses, currentGreenhouseId } = useGreenhouse();
const timeRanges = [{ value: '1h', label: '1小时' }, { value: '6h', label: '6小时' }, { value: '24h', label: '24小时' }, { value: '7d', label: '7天' }];
const timeRange = ref('6h');
const updateTime = ref('--');
const rt = ref({});
const avg = ref({ temp: null, hum: null, light: null, soil: null });
const insightText = computed(() => {
  const temp = Number(rt.value.Temperature);
  const hum = Number(rt.value.Humidity);
  if (!Number.isNaN(temp) && (temp > 32 || temp < 12)) return '温度偏离舒适区';
  if (!Number.isNaN(hum) && (hum > 88 || hum < 35)) return '湿度需要关注';
  return '环境处于可控区间';
});
let charts = {}, refreshTimer;

function fmt(v) { return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'; }
function avgOf(arr, k) { const vs = arr.map(d => d[k]).filter(v => v != null && !isNaN(v)); return vs.length ? vs.reduce((a, b) => a + b, 0) / vs.length : null; }

// 统一的图表网格背景/坐标轴样式（科技风）
const axisStyle = {
  axisLine: { lineStyle: { color: 'rgba(110,160,255,.25)' } },
  axisLabel: { color: '#5d6f96', fontFamily: 'monospace', fontSize: 10 },
  splitLine: { lineStyle: { color: 'rgba(80,140,230,.08)' } },
};

function initCharts() {
  ['ch-temp','ch-hum','ch-light','ch-dev'].forEach(id => {
    const el = document.getElementById(id); if (!el) return;
    const c = echarts.init(el, 'dark', { renderer: 'canvas' });
    if (id === 'ch-dev') {
      c.setOption({ backgroundColor: 'transparent', grid: { top: 10, right: 24, bottom: 28, left: 80 }, xAxis: { type: 'value', min: 0, max: 1, ...axisStyle }, yAxis: { type: 'category', data: [], ...axisStyle }, series: [{ type: 'bar', barWidth: 18, data: [] }] });
    } else {
      c.setOption({ backgroundColor: 'transparent', grid: { top: 10, right: 24, bottom: 28, left: 52 }, xAxis: { type: 'time', ...axisStyle }, yAxis: { type: 'value', ...axisStyle }, series: [{ type: 'line', smooth: true, symbol: 'none', data: [] }] });
    }
    charts[id] = c;
  });
}

async function refreshRealtime() {
  if (!currentGreenhouseId.value) return;
  try {
    const r = await getSensorData(currentGreenhouseId.value);
    if (r?.data) rt.value = r.data;
    updateTime.value = new Date().toLocaleTimeString();
  } catch {}
}

async function refreshHistory() {
  if (!currentGreenhouseId.value) return;
  try {
    const intervals = { '1h': '5m', '6h': '30m', '24h': 'hour', '7d': 'day' };
    const hours = { '1h': 1, '6h': 6, '24h': 24, '7d': 168 };
    const now = new Date();
    const start = new Date(now.getTime() - hours[timeRange.value] * 3600 * 1000);
    const res = await getHistoryData(currentGreenhouseId.value, start.toISOString(), now.toISOString(), intervals[timeRange.value] || 'hour');
    const data = res?.data;
    if (!data?.length) return;

    avg.value = { temp: avgOf(data, 'avg_temperature'), hum: avgOf(data, 'avg_humidity'), light: avgOf(data, 'avg_light') || avgOf(data, 'avg_luminance'), soil: avgOf(data, 'avg_soil_moisture') };

    const colors = { 'ch-temp': '#ff476b', 'ch-hum': '#22e0ff', 'ch-light': '#ffd84d' };
    ['ch-temp','ch-hum','ch-light'].forEach(id => {
      const c = charts[id]; if (!c) return;
      const k = id === 'ch-temp' ? 'avg_temperature' : id === 'ch-hum' ? 'avg_humidity' : 'avg_light';
      const sdata = data.map(d => [d.time?.replace(' ','T'), d[k] || d['avg_luminance']]).filter(d => d[1] != null);
      if (!sdata.length) return;
      const sparse = sdata.length <= 3;
      c.setOption({ xAxis:{type:'time'}, series:[{type:'line',smooth:true,symbol:sparse?'circle':'none',symbolSize:sparse?8:2,lineStyle:{color:colors[id],width:2.5,shadowColor:colors[id],shadowBlur:10},itemStyle:{color:colors[id]},areaStyle:{color:new echarts.graphic.LinearGradient(0,0,0,1,[{offset:0,color:colors[id]+'44'},{offset:1,color:'transparent'}])},data:sdata}] });
    });

    // 设备状态图
    if (charts['ch-dev'] && rt.value) {
      const devs = [
        { name: '补光灯', on: rt.value.LightStatus === 'ON' || rt.value.LightStatus === 1 },
        { name: '风扇', on: rt.value.MotorStatus === 'ON' || rt.value.MotorStatus === 1 },
        { name: '水泵', on: rt.value.PumpStatus === 'ON' || rt.value.PumpStatus === 1 },
        { name: '遮阳帘', on: rt.value.CurtainStatus === 'ON' || rt.value.CurtainStatus === 1 },
      ];
      charts['ch-dev'].setOption({ yAxis:{data:devs.map(x=>x.name)}, series:[{type:'bar',barWidth:18,data:devs.map(x=>({value:x.on?1:0,itemStyle:{color:x.on?'#2bffaa':'#ff476b',borderRadius:4,shadowColor:x.on?'#2bffaa':'#ff476b',shadowBlur:8}})),label:{show:true,position:'right',fontSize:11,fontFamily:'monospace',color:'#93a6cc',formatter:p=>p.value>=.5?'◉ 开':'○ 关'}}] });
    }
  } catch (e) { console.error(e); }
}

async function refreshAll() { await Promise.all([refreshRealtime(), refreshHistory()]); }

onMounted(async () => {
  await new Promise(r => setTimeout(r, 150));
  initCharts();
  await refreshAll();

  // WebSocket 实时推送
  sensorWS.onData(raw => {
    const data = normalizeData(raw);
    if (!data) return;
    rt.value = data;
    updateTime.value = new Date().toLocaleTimeString();
  });
  sensorWS.connect(currentGreenhouseId.value);

  refreshTimer = setInterval(refreshHistory, 30000);
  window.addEventListener('resize', () => Object.values(charts).forEach(c => c?.resize()));
});
onUnmounted(() => { sensorWS.disconnect(); clearInterval(refreshTimer); Object.values(charts).forEach(c => c?.dispose()); });
watch(currentGreenhouseId, (id) => { if (id) sensorWS.connect(id); refreshAll(); });
watch(timeRange, () => refreshHistory());
</script>

<style scoped>
.dash-page { max-width: 1480px; }
.command-dashboard { max-width: 1560px; }
.dash-hero { display:flex; align-items:flex-end; justify-content:space-between; gap:22px; padding:28px; border-radius:30px; border:1px solid rgba(43,255,170,.16); background:linear-gradient(135deg, rgba(43,255,170,.13), rgba(34,224,255,.05)), rgba(3,18,18,.62); margin-bottom:16px; }
.eyebrow, .panel-head small { font-family:var(--font-mono); letter-spacing:.16em; font-size:.68rem; color:rgba(43,255,170,.72); }
.dash-hero h2 { margin:10px 0 8px; font-size:clamp(2rem,4vw,3.7rem); letter-spacing:-.06em; line-height:1; }
.dash-hero p { max-width:620px; color:rgba(234,255,247,.62); }
.dash-controls { display:flex; gap:10px; flex-wrap:wrap; justify-content:flex-end; }
.command-metrics { display:grid; grid-template-columns:repeat(4,1fr); gap:12px; margin-bottom:16px; }
.metric { min-height:150px; padding:18px; border-radius:24px; border:1px solid rgba(255,255,255,.08); background:rgba(255,255,255,.045); position:relative; overflow:hidden; }
.metric::after { content:''; position:absolute; inset:auto 16px 12px 16px; height:3px; border-radius:999px; background:rgba(255,255,255,.12); }
.metric.temp::after { background:#ff7a93; } .metric.hum::after { background:#22e0ff; } .metric.light::after { background:#ffd84d; } .metric.soil::after { background:#2bffaa; }
.metric span { color:rgba(234,255,247,.55); font-size:.78rem; }
.metric strong { display:block; margin:16px 0 8px; font-size:2.55rem; line-height:1; font-family:var(--font-mono); color:#fff; }
.metric strong i { font-size:1rem; font-style:normal; color:rgba(234,255,247,.45); }
.metric small { color:rgba(234,255,247,.48); }
.analysis-layout { display:grid; grid-template-columns:1.35fr .75fr; gap:14px; }
.chart-command { padding:18px; border-radius:26px; border:1px solid rgba(43,255,170,.14); background:rgba(3,18,18,.58); backdrop-filter:blur(14px); min-width:0; }
.main-chart { min-height:390px; }
.panel-head { display:flex; justify-content:space-between; align-items:center; margin-bottom:12px; font-weight:800; }
.insight-stack { display:grid; gap:14px; }
.insight-card { padding:20px; border-radius:26px; border:1px solid rgba(255,157,66,.22); background:linear-gradient(135deg, rgba(255,157,66,.12), rgba(255,255,255,.04)); }
.insight-card span { color:rgba(234,255,247,.5); }
.insight-card strong { display:block; margin:12px 0; font-size:1.55rem; }
.insight-card p { color:rgba(234,255,247,.55); }
.mini-ch { height:220px; }
.page-head { display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:var(--space-lg); flex-wrap:wrap; gap:var(--space-md); }
.nx-title { margin-bottom: 0; }
.ts { display:flex; align-items:center; gap:6px; font-size:.72rem; color:var(--text-muted); font-family:var(--font-mono); margin-top:6px; }
.ctrls { display:flex; gap:var(--space-sm); }
.sel { width: auto; padding: 8px 14px; }

.stat-row { display:grid; grid-template-columns:repeat(4,1fr); gap:var(--space-md); margin-bottom:var(--space-lg); }
.stat { padding:var(--space-lg); position:relative; overflow:hidden; }
.stat-label { font-size:.74rem; color:var(--text-dim); font-family:var(--font-mono); margin-bottom:10px; }
.stat-vals { display:flex; gap:10px; align-items:baseline; }
.rt { font-size:2.2rem; font-weight:800; font-family:var(--font-mono); color:var(--text); line-height:1; }
.rt i { font-size:1rem; color:var(--text-muted); font-style:normal; }
.avg { font-size:.78rem; color:var(--cyan); font-family:var(--font-mono); }
.stat-sub { font-size:.58rem; color:var(--text-muted); font-family:var(--font-mono); margin-top:8px; letter-spacing:1px; }
.stat[data-accent="temp"] .rt { color:#ff7a93; text-shadow:0 0 16px rgba(255,71,107,.3); }
.stat[data-accent="hum"] .rt { color:var(--cyan); text-shadow:var(--glow-cyan); }
.stat[data-accent="light"] .rt { color:var(--yellow); text-shadow:0 0 16px rgba(255,216,77,.3); }
.stat[data-accent="soil"] .rt { color:var(--green); text-shadow:var(--glow-green); }

.chart-grid { display:grid; grid-template-columns:1fr 1fr; gap:var(--space-md); }
.chart-panel { padding:var(--space-md) var(--space-lg) var(--space-lg); }
.ch { width:100%; height:280px; }
@media (max-width:980px) { .command-metrics{grid-template-columns:1fr 1fr;} .analysis-layout{grid-template-columns:1fr;} .dash-hero{align-items:flex-start;flex-direction:column;} }
@media (max-width:768px) { .stat-row{grid-template-columns:1fr 1fr;} .chart-grid{grid-template-columns:1fr;} .command-metrics{grid-template-columns:1fr;} }
</style>
