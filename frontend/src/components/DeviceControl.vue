<template>
  <div v-if="isCommandMode" class="command-control nx-enter">
    <section class="control-hero">
      <div>
        <span class="eyebrow">FIELD CONTROL CONSOLE</span>
        <h2>现场设备控制台</h2>
        <p>把设备当作可操作的现场回路：先确认大棚，再看状态灯，最后执行开关动作。</p>
      </div>
      <div class="control-target">
        <span>当前大棚</span>
        <select v-model="currentGreenhouseId" @change="refresh" class="nx-input sel"><option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">{{ g.name }}</option></select>
      </div>
    </section>

    <section class="control-board">
      <article v-for="d in devices" :key="d.key" class="control-tile" :class="{ active: d.on, busy: loading === d.key }">
        <div class="tile-top">
          <span class="device-code">{{ d.key.toUpperCase() }}</span>
          <span class="state-light" :class="{ on: d.on }"></span>
        </div>
        <div class="tile-body">
          <div class="tile-icon">{{ d.icon }}</div>
          <div>
            <h3>{{ d.name }}</h3>
            <p>{{ d.on ? '设备正在执行现场任务' : '设备当前处于待命状态' }}</p>
          </div>
        </div>
        <button class="throw-switch" :class="{ on: d.on }" @click="toggle(d)" :disabled="loading === d.key">
          <span>{{ loading === d.key ? '执行中' : (d.on ? '关闭回路' : '启动回路') }}</span>
          <b>{{ d.on ? 'ON' : 'OFF' }}</b>
        </button>
      </article>
    </section>

    <aside class="safety-strip">
      <div><strong>操作提示</strong><span>远程控制会直接影响现场设备，请先确认当前大棚。</span></div>
      <router-link to="/strategy">查看自动化策略 →</router-link>
    </aside>

    <div v-if="msg" :class="['nx-msg', msgT === 'ok' ? 'ok' : 'err', 'msg-float']">{{ msg }}</div>
  </div>

  <div v-else class="ctrl-page nx-enter">
    <div class="head">
      <h2 class="nx-title">⚡ 设备控制</h2>
      <div class="gh-select">
        <span class="sel-label">大棚</span>
        <select v-model="currentGreenhouseId" @change="refresh" class="nx-input sel"><option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">{{ g.name }}</option></select>
      </div>
    </div>

    <div class="ctrl-grid">
      <div v-for="d in devices" :key="d.key" class="dev-card nx-panel" :class="{ active: d.on }">
        <div class="nx-scanline" v-if="d.on"></div>
        <div class="dev-status-ring" :class="{ on: d.on }"><div class="dev-icon">{{ d.icon }}</div></div>
        <div class="dev-name">{{ d.name }}</div>
        <div class="dev-st" :class="{ on: d.on }">{{ d.on ? '◉ 运行中' : '○ 已停止' }}</div>
        <button class="dev-btn" :class="d.on ? 'btn-stop' : 'btn-start'" @click="toggle(d)" :disabled="loading === d.key">{{ loading === d.key ? '···' : (d.on ? '◼ 关闭' : '▶ 开启') }}</button>
      </div>
    </div>
    <div v-if="msg" :class="['nx-msg', msgT === 'ok' ? 'ok' : 'err', 'msg-float']">{{ msg }}</div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted, watch } from 'vue';
import { controlDevice, getSensorData } from '../api.js';
import { useGreenhouse } from '../composables/useGreenhouse.js';
import { useUiMode } from '../composables/useUiMode';
import { sensorWS, normalizeData } from '../utils/websocket.js';

const { greenhouses, currentGreenhouseId } = useGreenhouse();
const { isCommandMode } = useUiMode();
const loading = ref(null);
const msg = ref('');
const msgT = ref('');

const devices = reactive([
  { key: 'Light', name: '补光灯', icon: '💡', on: false },
  { key: 'Motor', name: '风扇', icon: '🌀', on: false },
  { key: 'Pump', name: '水泵', icon: '💧', on: false },
  { key: 'Curtain', name: '遮阳帘', icon: '🪟', on: false },
]);

function updateFromData(d) {
  if (!d) return;
  devices[0].on = d.LightStatus === 'ON' || d.LightStatus === 1;
  devices[1].on = d.MotorStatus === 'ON' || d.MotorStatus === 1;
  devices[2].on = d.PumpStatus === 'ON' || d.PumpStatus === 1;
  devices[3].on = d.CurtainStatus === 'ON' || d.CurtainStatus === 1;
}

async function refresh() {
  if (!currentGreenhouseId.value) return;
  const r = await getSensorData(currentGreenhouseId.value);
  if (r?.data) updateFromData(r.data);
}

async function toggle(d) {
  loading.value = d.key;
  const targetState = !d.on;
  try {
    const res = await controlDevice(currentGreenhouseId.value, d.key, targetState);
    if (res.code === 200) {
      d.on = targetState;
      msg.value = `${d.name} 已${targetState ? '开启' : '关闭'}`;
      msgT.value = 'ok';
    } else {
      msg.value = res.message || '操作失败';
      msgT.value = 'err';
    }
  } catch (e) { msg.value = e.message || '操作失败'; msgT.value = 'err'; }
  setTimeout(() => { msg.value = ''; }, 2500);
  loading.value = null;
}

onMounted(() => {
  refresh();
  sensorWS.onData(raw => { const data = normalizeData(raw); if (data) updateFromData(data); });
  sensorWS.connect(currentGreenhouseId.value);
});

watch(currentGreenhouseId, (id) => {
  if (id) {
    sensorWS.connect(id);
    refresh();
  }
});

onUnmounted(() => { /* WSocket 在 Dashboard 也连着，不在此断开 */ });
</script>

<style scoped>
.ctrl-page { max-width: 1100px; }
.head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: var(--space-md); margin-bottom: var(--space-lg); }
.nx-title { margin-bottom: 0; }
.gh-select { display: flex; align-items: center; gap: 10px; }
.sel-label { font-family: var(--font-mono); font-size: .74rem; color: var(--text-dim); }
.sel { width: auto; padding: 8px 14px; color: var(--cyan); }
.ctrl-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: var(--space-lg); }
.dev-card { padding: var(--space-xl) var(--space-lg); text-align: center; position: relative; overflow: hidden; transition: transform .2s, box-shadow .2s; }
.dev-card:hover { transform: translateY(-4px); }
.dev-card.active { border-color: rgba(43,255,170,.4); box-shadow: 0 0 24px rgba(43,255,170,.12); }
.dev-status-ring { width: 88px; height: 88px; margin: 0 auto 16px; border-radius: 50%; display: flex; align-items: center; justify-content: center; border: 2px solid var(--border-strong); position: relative; transition: all .3s; }
.dev-status-ring.on { border-color: var(--green); box-shadow: var(--glow-green), inset 0 0 20px rgba(43,255,170,.15); animation: nx-pulse-glow 2.5s ease-in-out infinite; }
.dev-status-ring.on::before { content: ''; position: absolute; inset: -6px; border-radius: 50%; border: 1px solid rgba(43,255,170,.25); }
.dev-icon { font-size: 2.6rem; transition: filter .3s; filter: grayscale(.6); }
.dev-status-ring.on .dev-icon { filter: grayscale(0) drop-shadow(0 0 8px rgba(43,255,170,.7)); }
.dev-name { font-weight: 700; font-family: var(--font-mono); margin-bottom: 6px; font-size: .95rem; }
.dev-st { font-size: .7rem; font-family: var(--font-mono); color: var(--text-muted); margin-bottom: 20px; letter-spacing: 1px; }
.dev-st.on { color: var(--green); }
.dev-btn { padding: 10px 28px; border: none; border-radius: var(--radius-sm); font-weight: 700; font-family: var(--font-mono); font-size: .82rem; transition: all .2s; }
.btn-start { background: var(--grad-green); color: #04101e; }
.btn-start:hover:not(:disabled) { box-shadow: var(--glow-green); }
.btn-stop { background: var(--grad-danger); color: #fff; }
.btn-stop:hover:not(:disabled) { box-shadow: var(--glow-red); }
.dev-btn:disabled { opacity: .4; cursor: not-allowed; }
.msg-float { position: fixed; bottom: 30px; left: 50%; transform: translateX(-50%); z-index: 500; box-shadow: var(--shadow-panel); animation: nx-fade-up .3s ease; }
.command-control { max-width:1560px; }
.control-hero { display:grid; grid-template-columns:minmax(0,1fr) 360px; gap:22px; padding:30px; border-radius:32px; border:1px solid rgba(43,255,170,.16); background:linear-gradient(135deg, rgba(43,255,170,.12), rgba(255,255,255,.035)); margin-bottom:16px; }
.eyebrow { font-family:var(--font-mono); letter-spacing:.16em; font-size:.68rem; color:rgba(43,255,170,.72); }
.control-hero h2 { margin:10px 0 8px; font-size:clamp(2rem,4vw,3.8rem); line-height:1; letter-spacing:-.06em; }
.control-hero p { color:rgba(234,255,247,.6); max-width:620px; }
.control-target { align-self:end; padding:16px; border-radius:22px; background:rgba(0,0,0,.18); border:1px solid rgba(255,255,255,.08); }
.control-target span { display:block; margin-bottom:8px; color:rgba(234,255,247,.48); }
.control-target .sel { width:100%; }
.control-board { display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); gap:14px; }
.control-tile { min-height:330px; padding:18px; border-radius:30px; border:1px solid rgba(255,255,255,.08); background:linear-gradient(180deg, rgba(255,255,255,.06), rgba(255,255,255,.025)); display:flex; flex-direction:column; justify-content:space-between; transition:.18s ease; }
.control-tile.active { border-color:rgba(43,255,170,.42); box-shadow:inset 0 -5px 0 rgba(43,255,170,.75), 0 18px 50px rgba(43,255,170,.08); }
.control-tile.busy { opacity:.65; }
.tile-top { display:flex; justify-content:space-between; align-items:center; }
.device-code { font-family:var(--font-mono); font-size:.68rem; color:rgba(234,255,247,.44); letter-spacing:.14em; }
.state-light { width:13px; height:13px; border-radius:50%; background:#4e5d68; box-shadow:0 0 0 5px rgba(255,255,255,.04); }
.state-light.on { background:#2bffaa; box-shadow:0 0 18px rgba(43,255,170,.72), 0 0 0 5px rgba(43,255,170,.1); }
.tile-body { display:grid; gap:18px; }
.tile-icon { font-size:4rem; filter:drop-shadow(0 0 18px rgba(43,255,170,.18)); }
.tile-body h3 { font-size:1.35rem; margin-bottom:6px; }
.tile-body p { color:rgba(234,255,247,.52); }
.throw-switch { display:flex; align-items:center; justify-content:space-between; gap:12px; width:100%; padding:14px 16px; border:0; border-radius:18px; color:#04110f; background:linear-gradient(135deg,#94a3ad,#c4d0d5); font-weight:900; }
.throw-switch.on { background:linear-gradient(135deg,#ff8da1,#ff476b); color:#fff; }
.throw-switch b { font-family:var(--font-mono); }
.safety-strip { margin-top:16px; display:flex; justify-content:space-between; gap:14px; align-items:center; padding:16px 18px; border-radius:22px; border:1px solid rgba(255,157,66,.24); background:rgba(255,157,66,.07); }
.safety-strip div { display:grid; gap:4px; } .safety-strip span { color:rgba(234,255,247,.55); }
@media (max-width:1180px) { .control-board{grid-template-columns:1fr 1fr;} }
@media (max-width:820px) { .control-hero{grid-template-columns:1fr;} .control-board{grid-template-columns:1fr;} .safety-strip{align-items:flex-start;flex-direction:column;} }
</style>
