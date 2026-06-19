<template>
  <div v-if="isCommandMode" class="command-home nx-enter">
    <section class="oasis-hero">
      <div class="hero-copy">
        <span class="eyebrow">OASIS COMMAND // LIVE FARM OPS</span>
        <h2>{{ timeGreeting }}，{{ username }}</h2>
        <p>这里不是普通首页，而是大棚运行态势入口：先看异常，再看环境，最后进入控制。</p>
      </div>
      <div class="hero-orbit" aria-hidden="true">
        <div class="orbit-core">{{ healthScore }}</div>
        <span>健康指数</span>
      </div>
    </section>

    <section class="mission-grid">
      <article class="mission-card primary">
        <span class="card-kicker">温室集群</span>
        <strong>{{ overview.length }}</strong>
        <p>{{ onlineCount }} 座在线，{{ warningCount }} 条告警</p>
      </article>
      <article class="mission-card">
        <span class="card-kicker">运行建议</span>
        <strong>{{ operationAdvice.title }}</strong>
        <p>{{ operationAdvice.detail }}</p>
      </article>
      <article class="mission-card warning">
        <span class="card-kicker">优先处理</span>
        <strong>{{ warningCount ? '检查异常舱室' : '暂无告警' }}</strong>
        <p>{{ warningCount ? '先进入大棚概览定位告警来源。' : '保持巡检节奏，关注趋势变化。' }}</p>
      </article>
    </section>

    <section class="ops-layout">
      <div class="greenhouse-map panel-frame">
        <div class="panel-head">
          <span>温室舱室矩阵</span>
          <small>{{ overview.length }} UNITS</small>
        </div>
        <div class="bay-grid">
          <router-link v-for="gh in overview" :key="gh.greenhouseId" to="/overview" class="bay" :class="bayClass(gh)">
            <div class="bay-status"><span :class="['nx-dot', gh.deviceStatus === 'online' ? 'on' : 'off']"></span>{{ gh.deviceStatus === 'online' ? '在线' : '离线' }}</div>
            <strong>{{ gh.name }}</strong>
            <small>{{ gh.greenhouseId }}</small>
            <div class="bay-metrics">
              <span>🌡 {{ fmt(gh.latestData?.temperature) }}°</span>
              <span>💧 {{ fmt(gh.latestData?.humidity) }}%</span>
            </div>
          </router-link>
          <div v-if="!overview.length" class="nx-empty">暂无大棚数据</div>
        </div>
      </div>

      <aside class="ops-side">
        <div class="panel-frame alert-queue">
          <div class="panel-head"><span>告警队列</span><small>PRIORITY</small></div>
          <div v-if="warningItems.length" class="alert-list">
            <router-link v-for="gh in warningItems" :key="gh.greenhouseId" to="/overview" class="alert-item">
              <span>⚠</span>
              <div><strong>{{ gh.name }}</strong><small>环境或设备状态异常</small></div>
            </router-link>
          </div>
          <div v-else class="clear-state">所有舱室运行稳定</div>
        </div>

        <div class="panel-frame action-dock">
          <div class="panel-head"><span>快速进入</span><small>DOCK</small></div>
          <div class="dock-grid">
            <router-link to="/dashboard">📡<span>看趋势</span></router-link>
            <router-link to="/device-control">⚡<span>控设备</span></router-link>
            <router-link to="/strategy">🧬<span>调策略</span></router-link>
            <router-link to="/linkage-log">📜<span>查日志</span></router-link>
          </div>
        </div>
      </aside>
    </section>
  </div>

  <div v-else class="home-page nx-enter">
    <div class="hero nx-panel">
      <div class="nx-scanline"></div>
      <div class="hero-text">
        <div class="hero-tag">// AGRICULTURAL IOT CONTROL PLATFORM</div>
        <h1>智慧大棚<span class="blink">_</span></h1>
        <p>欢迎回来，<b>{{ username }}</b> · {{ timeGreeting }}</p>
      </div>
      <div class="hero-stats">
        <div class="hs"><span class="hs-val">{{ overview.length }}</span><span class="hs-label">大棚总数</span></div>
        <div class="hs-div"></div>
        <div class="hs"><span class="hs-val green">{{ onlineCount }}</span><span class="hs-label">在线</span></div>
        <div class="hs-div"></div>
        <div class="hs"><span class="hs-val" :class="warningCount ? 'orange' : ''">{{ warningCount }}</span><span class="hs-label">告警</span></div>
      </div>
    </div>

    <div class="panels">
      <div class="nx-panel panel">
        <div class="nx-hdr"><span>大棚状态</span><span class="hdr-count">{{ overview.length }} UNITS</span></div>
        <div class="gh-list">
          <div v-for="gh in overview" :key="gh.greenhouseId" class="gh-row" :class="gh.deviceStatus">
            <span :class="['nx-dot', gh.deviceStatus === 'online' ? 'on' : 'off']"></span>
            <span class="gh-name">{{ gh.name }}</span>
            <span class="gh-metric">🌡 {{ fmt(gh.latestData?.temperature) }}°</span>
            <span class="gh-metric">💧 {{ fmt(gh.latestData?.humidity) }}%</span>
            <span v-if="gh.hasWarning" class="gh-warn">⚠</span>
          </div>
          <div v-if="!overview.length" class="nx-empty">暂无大棚数据</div>
        </div>
      </div>

      <div class="nx-panel panel">
        <div class="nx-hdr"><span>快捷操作</span><span class="hdr-count">QUICK ACCESS</span></div>
        <div class="quick-actions">
          <router-link to="/dashboard" class="qa"><span class="qa-ico">📡</span><span>数据看板</span></router-link>
          <router-link to="/device-control" class="qa"><span class="qa-ico">⚡</span><span>设备控制</span></router-link>
          <router-link to="/strategy" class="qa"><span class="qa-ico">🧬</span><span>联动策略</span></router-link>
          <router-link to="/device-binding" class="qa"><span class="qa-ico">🔗</span><span>设备绑定</span></router-link>
          <router-link to="/linkage-log" class="qa"><span class="qa-ico">📜</span><span>联动日志</span></router-link>
          <router-link to="/camera" class="qa"><span class="qa-ico">📹</span><span>摄像头</span></router-link>
          <router-link to="/audit-log" class="qa"><span class="qa-ico">📋</span><span>审计日志</span></router-link>
          <router-link to="/profile" class="qa"><span class="qa-ico">👤</span><span>个人资料</span></router-link>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue';
import { getOverview } from '../api.js';
import { useUiMode } from '../composables/useUiMode';

const { isCommandMode } = useUiMode();
const username = ref('');
const overview = ref([]);
let timer;

const onlineCount = computed(() => overview.value.filter(g => g.deviceStatus === 'online').length);
const warningCount = computed(() => overview.value.filter(g => g.hasWarning).length);
const warningItems = computed(() => overview.value.filter(g => g.hasWarning).slice(0, 4));
const healthScore = computed(() => {
  if (!overview.value.length) return '--';
  const onlineScore = onlineCount.value / overview.value.length;
  const warningPenalty = Math.min(warningCount.value * 12, 48);
  return Math.max(52, Math.round(onlineScore * 100 - warningPenalty));
});
const operationAdvice = computed(() => {
  if (warningCount.value) return { title: '先处理告警', detail: '建议先检查异常舱室，再执行远程控制。' };
  if (onlineCount.value < overview.value.length) return { title: '检查离线设备', detail: '有舱室离线，建议确认网关和 MQTT 状态。' };
  return { title: '进入稳态巡航', detail: '当前适合查看趋势或调整自动化策略。' };
});
const timeGreeting = computed(() => {
  const h = new Date().getHours();
  return h < 6 ? '夜深了' : h < 9 ? '早上好' : h < 12 ? '上午好' : h < 14 ? '中午好' : h < 18 ? '下午好' : '晚上好';
});

function fmt(v) { return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'; }
function bayClass(gh) { return { offline: gh.deviceStatus !== 'online', warning: gh.hasWarning }; }
async function refresh() {
  try { const res = await getOverview(); if (res?.data) overview.value = res.data; } catch {}
}

onMounted(() => {
  username.value = localStorage.getItem('username') || '用户';
  refresh();
  timer = setInterval(refresh, 30000);
});
onUnmounted(() => clearInterval(timer));
</script>

<style scoped>
.home-page { max-width: 1280px; }
.hero { display: flex; justify-content: space-between; align-items: center; padding: var(--space-xl) var(--space-lg); margin-bottom: var(--space-lg); flex-wrap: wrap; gap: var(--space-lg); }
.hero-tag { font-family: var(--font-mono); font-size: .62rem; color: var(--cyan-dim); letter-spacing: 2px; margin-bottom: 8px; }
.hero-text h1 { font-size: 1.9rem; font-weight: 800; letter-spacing: 1px; background: var(--grad-primary); -webkit-background-clip: text; background-clip: text; color: transparent; }
.blink { color: var(--cyan); -webkit-text-fill-color: var(--cyan); animation: nx-blink 1s step-end infinite; }
.hero-text p { font-size: .85rem; color: var(--text-dim); margin-top: 6px; }
.hero-text b { color: var(--cyan); }
.hero-stats { display: flex; gap: var(--space-lg); align-items: center; }
.hs { text-align: center; }
.hs-val { display: block; font-size: 2.4rem; font-weight: 800; color: var(--text); font-family: var(--font-mono); line-height: 1; text-shadow: 0 0 18px rgba(34,224,255,.3); }
.hs-val.green { color: var(--green); text-shadow: var(--glow-green); }
.hs-val.orange { color: var(--orange); text-shadow: 0 0 18px rgba(255,157,66,.4); }
.hs-label { font-size: .65rem; color: var(--text-muted); font-family: var(--font-mono); letter-spacing: 1px; margin-top: 6px; display: block; }
.hs-div { width: 1px; height: 36px; background: var(--border-strong); }
.panels { display: grid; grid-template-columns: 1fr 1fr; gap: var(--space-lg); }
.panel { padding: var(--space-md) var(--space-lg) var(--space-lg); }
.hdr-count { font-size: .6rem; color: var(--text-muted); }
.gh-list { display: flex; flex-direction: column; gap: 6px; }
.gh-row { display: flex; align-items: center; gap: 12px; padding: 11px 14px; border-radius: var(--radius-sm); background: var(--bg-input); border: 1px solid transparent; transition: all .15s; }
.gh-row:hover { border-color: var(--border-strong); }
.gh-row.offline { opacity: .45; }
.gh-name { flex: 1; font-size: .88rem; font-weight: 600; }
.gh-metric { font-size: .76rem; color: var(--text-dim); font-family: var(--font-mono); }
.gh-warn { color: var(--orange); }
.quick-actions { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
.qa { display: flex; flex-direction: column; align-items: center; gap: 8px; padding: 18px 8px; border-radius: var(--radius-sm); background: var(--bg-input); border: 1px solid var(--border); color: var(--text-dim); font-size: .76rem; transition: all .18s; }
.qa:hover { border-color: var(--cyan); color: var(--cyan); transform: translateY(-3px); box-shadow: var(--glow-cyan-sm); }
.qa-ico { font-size: 1.5rem; }

.command-home { max-width: 1560px; }
.oasis-hero { position: relative; display: grid; grid-template-columns: minmax(0, 1fr) 210px; gap: 24px; min-height: 240px; padding: 34px; border: 1px solid rgba(43,255,170,.18); border-radius: 32px; background: linear-gradient(135deg, rgba(8,42,35,.92), rgba(4,12,20,.72)), radial-gradient(circle at 24% 12%, rgba(43,255,170,.24), transparent 38%); overflow: hidden; }
.oasis-hero::after { content: ''; position: absolute; inset: 20px; border: 1px solid rgba(255,255,255,.06); border-radius: 24px; pointer-events: none; }
.eyebrow, .card-kicker, .panel-head small { font-family: var(--font-mono); letter-spacing: .16em; color: rgba(43,255,170,.72); font-size: .68rem; }
.hero-copy h2 { margin: 18px 0 10px; font-size: clamp(2rem, 4vw, 4.2rem); line-height: .96; letter-spacing: -.06em; max-width: 760px; }
.hero-copy p { max-width: 520px; color: rgba(234,255,247,.66); }
.hero-orbit { align-self: center; justify-self: center; width: 170px; height: 170px; display: grid; place-items: center; border-radius: 50%; border: 1px solid rgba(43,255,170,.35); background: radial-gradient(circle, rgba(43,255,170,.18), rgba(43,255,170,.03) 62%, transparent 63%); box-shadow: inset 0 0 40px rgba(43,255,170,.12), 0 0 50px rgba(43,255,170,.12); }
.orbit-core { font-size: 3.1rem; font-family: var(--font-mono); font-weight: 900; color: #fff; }
.hero-orbit span { position: absolute; margin-top: 96px; color: rgba(234,255,247,.54); font-size: .72rem; }
.mission-grid { display: grid; grid-template-columns: 1.15fr 1fr 1fr; gap: 14px; margin: 16px 0; }
.mission-card { padding: 18px; min-height: 132px; border: 1px solid rgba(43,255,170,.13); border-radius: 22px; background: rgba(255,255,255,.045); }
.mission-card.primary { background: linear-gradient(135deg, rgba(43,255,170,.16), rgba(34,224,255,.07)); }
.mission-card.warning { border-color: rgba(255,157,66,.25); }
.mission-card strong { display: block; margin: 12px 0 8px; font-size: 2rem; line-height: 1; }
.mission-card p { color: rgba(234,255,247,.56); }
.ops-layout { display: grid; grid-template-columns: minmax(0, 1fr) 360px; gap: 16px; }
.panel-frame { border: 1px solid rgba(43,255,170,.14); border-radius: 26px; background: rgba(3,18,18,.58); backdrop-filter: blur(14px); padding: 18px; }
.panel-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; color: #fff; font-weight: 800; }
.bay-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(210px, 1fr)); gap: 12px; }
.bay { min-height: 150px; padding: 16px; border: 1px solid rgba(255,255,255,.08); border-radius: 20px; background: linear-gradient(180deg, rgba(255,255,255,.06), rgba(255,255,255,.025)); color: #fff; transition: .18s ease; }
.bay:hover { transform: translateY(-3px); border-color: rgba(43,255,170,.36); }
.bay.warning { border-color: rgba(255,157,66,.42); box-shadow: inset 0 -3px 0 rgba(255,157,66,.65); }
.bay.offline { opacity: .55; }
.bay-status { display: flex; gap: 7px; align-items: center; font-size: .72rem; color: rgba(234,255,247,.55); }
.bay strong { display: block; margin-top: 20px; font-size: 1.1rem; }
.bay small { color: rgba(234,255,247,.42); font-family: var(--font-mono); }
.bay-metrics { display: flex; gap: 12px; margin-top: 18px; font-family: var(--font-mono); color: #2bffaa; font-size: .8rem; }
.ops-side { display: grid; gap: 16px; align-content: start; }
.alert-list { display: grid; gap: 10px; }
.alert-item { display: flex; gap: 10px; padding: 12px; border-radius: 16px; background: rgba(255,157,66,.08); color: #fff; }
.alert-item small { display: block; margin-top: 2px; color: rgba(234,255,247,.48); }
.clear-state { padding: 26px; text-align: center; border-radius: 18px; background: rgba(43,255,170,.06); color: #2bffaa; }
.dock-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.dock-grid a { display: grid; place-items: center; gap: 6px; min-height: 86px; border-radius: 18px; background: rgba(255,255,255,.05); color: #fff; }
.dock-grid a span { font-size: .76rem; }
@media (max-width: 980px) { .oasis-hero, .ops-layout, .mission-grid { grid-template-columns: 1fr; } .hero-orbit { justify-self: start; } }
@media (max-width: 768px) { .panels { grid-template-columns: 1fr; } .hero-stats { gap: var(--space-md); } .oasis-hero { padding: 22px; } }
</style>
