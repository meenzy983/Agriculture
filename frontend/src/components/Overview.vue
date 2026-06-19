<template>
  <div v-if="isCommandMode" class="command-overview nx-enter">
    <section class="overview-command-head">
      <div>
        <span class="eyebrow">GREENHOUSE BAY CONTROL</span>
        <h2>温室舱室总览</h2>
        <p>每座大棚都是一个独立舱室：在线、离线、告警、环境读数和设备状态集中呈现。</p>
      </div>
      <form @submit.prevent="addGh" class="command-add">
        <input v-model="ghForm.id" placeholder="大棚ID" class="nx-input" required />
        <input v-model="ghForm.name" placeholder="大棚名称" class="nx-input" required />
        <button class="nx-btn" :disabled="loading">添加舱室</button>
      </form>
    </section>

    <div class="bay-filter-bar">
      <button v-for="f in filters" :key="f.key" :class="{ active: activeFilter === f.key }" @click="activeFilter = f.key">{{ f.label }}</button>
    </div>

    <section class="bay-command-grid">
      <article v-for="gh in filteredList" :key="gh.greenhouseId" class="bay-command-card" :class="{ warn: gh.hasWarning, off: gh.deviceStatus === 'offline' }">
        <div class="bay-topline">
          <span :class="['nx-dot', gh.deviceStatus === 'online' ? 'on' : 'off']"></span>
          <small>{{ gh.deviceStatus === 'online' ? 'ONLINE' : 'OFFLINE' }}</small>
          <button @click="confirmDeleteGh(gh)" class="delete-btn" :disabled="loading">删除</button>
        </div>
        <h3>{{ gh.name }}</h3>
        <code>{{ gh.greenhouseId }}</code>
        <div class="bay-readout">
          <div><span>温度</span><strong>{{ fmt(gh.latestData?.temperature) }}°</strong></div>
          <div><span>湿度</span><strong>{{ fmt(gh.latestData?.humidity) }}%</strong></div>
          <div><span>光照</span><strong>{{ fmt(gh.latestData?.luminance) }}</strong></div>
        </div>
        <div class="device-strip">
          <span :class="{ on: gh.latestData?.lightStatus === 'ON' }">💡 补光</span>
          <span :class="{ on: gh.latestData?.motorStatus === 'ON' }">🌀 通风</span>
          <span :class="{ on: gh.latestData?.pumpStatus === 'ON' }">💧 灌溉</span>
        </div>
        <div class="bay-foot" :class="{ warn: gh.hasWarning }">{{ gh.hasWarning ? '需要巡检' : '运行稳定' }}</div>
      </article>
      <div v-if="!filteredList.length" class="nx-empty grid-empty">暂无数据</div>
    </section>
  </div>

  <div v-else class="overview-page nx-enter">
    <div class="head">
      <h2 class="nx-title">🌐 大棚概览</h2>
      <div class="filters">
        <button v-for="f in filters" :key="f.key" :class="{ active: activeFilter === f.key }" @click="activeFilter = f.key">{{ f.label }}</button>
      </div>
    </div>

    <div class="gh-mgmt nx-panel">
      <form @submit.prevent="addGh" class="mgmt-form">
        <span class="form-label">// 新增大棚</span>
        <input v-model="ghForm.id" placeholder="大棚ID (如 gh_02)" class="nx-input inp" required />
        <input v-model="ghForm.name" placeholder="大棚名称" class="nx-input inp flex-2" required />
        <button class="nx-btn" :disabled="loading">+ 添加大棚</button>
      </form>
    </div>

    <div class="gh-grid">
      <div v-for="gh in filteredList" :key="gh.greenhouseId" class="gh-card nx-panel" :class="{ warn: gh.hasWarning, off: gh.deviceStatus === 'offline' }">
        <div class="nx-scanline"></div>
        <div class="gh-top"><h3>{{ gh.name }}</h3><span :class="['st', gh.deviceStatus === 'online' ? 'on' : 'off']"><span :class="['nx-dot', gh.deviceStatus === 'online' ? 'on' : 'off']"></span>{{ gh.deviceStatus === 'online' ? '在线' : '离线' }}</span></div>
        <div class="gh-id">{{ gh.greenhouseId }}</div>
        <div class="gh-metrics"><div class="m"><span class="m-label">温度</span><span class="mv">{{ fmt(gh.latestData?.temperature) }}<i>°C</i></span></div><div class="m"><span class="m-label">湿度</span><span class="mv">{{ fmt(gh.latestData?.humidity) }}<i>%</i></span></div><div class="m"><span class="m-label">光照</span><span class="mv">{{ fmt(gh.latestData?.luminance) }}</span></div></div>
        <div class="gh-devs"><span :class="{ on: gh.latestData?.lightStatus === 'ON' }" title="补光灯">💡</span><span :class="{ on: gh.latestData?.motorStatus === 'ON' }" title="风扇">🌀</span><span :class="{ on: gh.latestData?.pumpStatus === 'ON' }" title="水泵">💧</span></div>
        <div class="gh-actions"><button class="nx-btn-danger" @click="confirmDeleteGh(gh)" :disabled="loading">删除大棚</button></div>
        <div class="gh-bar" :class="{ warn: gh.hasWarning, ok: !gh.hasWarning }"></div>
      </div>
      <div v-if="!filteredList.length" class="nx-empty grid-empty">暂无数据</div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue';
import { getOverview } from '../api.js';
import { useUiMode } from '../composables/useUiMode';
import http from '../utils/http.js';

const { isCommandMode } = useUiMode();
const overviewData = ref([]);
const activeFilter = ref('all');
const loading = ref(false);
const filters = [{ key: 'all', label: '全部' }, { key: 'online', label: '在线' }, { key: 'offline', label: '离线' }, { key: 'warning', label: '告警' }];
const ghForm = ref({ id: '', name: '' });
let t;

const filteredList = computed(() => {
  let l = overviewData.value;
  if (activeFilter.value === 'online') l = l.filter(g => g.deviceStatus === 'online');
  if (activeFilter.value === 'offline') l = l.filter(g => g.deviceStatus !== 'online');
  if (activeFilter.value === 'warning') l = l.filter(g => g.hasWarning);
  return l;
});

function fmt(v) { return v != null && !isNaN(v) ? Number(v).toFixed(1) : '--'; }

async function refresh() {
  try {
    const res = await getOverview();
    if (res?.data) overviewData.value = res.data;
  } catch {}
}

async function addGh() {
  if (loading.value) return;

  loading.value = true;
  try {
    await http.post('/greenhouse', {
      greenhouseId: ghForm.value.id,
      name: ghForm.value.name
    });
    ghForm.value = { id: '', name: '' };
    await refresh();
  } catch (e) {
    alert('添加失败: ' + e.message);
  } finally {
    loading.value = false;
  }
}

// 增强的删除确认，添加安全检查
async function confirmDeleteGh(gh) {
  if (loading.value) return;

  const confirmMessage = `确认删除大棚 "${gh.name}" (${gh.greenhouseId})？\n\n此操作不可撤销，将同时删除：\n• 该大棚的所有设备绑定\n• 该大棚的所有联动规则\n• 该大棚的所有定时规则\n• 该大棚的历史数据`;

  const confirmed = confirm(confirmMessage);
  if (!confirmed) return;

  loading.value = true;
  try {
    await http.delete('/greenhouse/' + gh.greenhouseId);
    await refresh();
  } catch (e) {
    alert('删除失败: ' + e.message);
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  refresh();
  t = setInterval(refresh, 30000);
});

onUnmounted(() => {
  if (t) clearInterval(t);
});
</script>

<style scoped>
.overview-page { max-width: 1440px; }
.head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: var(--space-md); }
.nx-title { margin-bottom: 0; }
.filters, .bay-filter-bar { display: flex; gap: 4px; background: var(--bg-input); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 4px; }
.filters button, .bay-filter-bar button { padding: 6px 16px; border: none; background: transparent; border-radius: 6px; font-size: .72rem; color: var(--text-dim); font-family: var(--font-mono); transition: all .15s; }
.filters button:hover, .bay-filter-bar button:hover { color: var(--text); }
.filters button.active, .bay-filter-bar button.active { background: var(--grad-primary); color: #04101e; font-weight: 700; }
.gh-mgmt { margin: var(--space-lg) 0; padding: var(--space-md) var(--space-lg); }
.mgmt-form { display: flex; gap: 10px; align-items: center; }
.form-label { font-family: var(--font-mono); font-size: .68rem; color: var(--cyan-dim); white-space: nowrap; }
.inp { flex: 1; } .flex-2 { flex: 2; }
.gh-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr)); gap: var(--space-md); }
.gh-card { padding: var(--space-lg); position: relative; overflow: hidden; transition: transform .2s, box-shadow .2s; }
.gh-card:hover { transform: translateY(-4px); box-shadow: var(--glow-cyan); }
.gh-card.warn { border-color: rgba(255,157,66,.35); } .gh-card.off { opacity: .5; }
.gh-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px; }
.gh-top h3 { font-size: 1rem; font-weight: 700; }
.st { display: flex; align-items: center; gap: 6px; font-size: .68rem; font-weight: 700; font-family: var(--font-mono); }
.st.on { color: var(--green); } .st.off { color: var(--text-muted); }
.gh-id { font-family: var(--font-mono); font-size: .62rem; color: var(--text-muted); margin-bottom: 16px; letter-spacing: 1px; }
.gh-metrics { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 16px; }
.m { text-align: center; padding: 10px 4px; background: var(--bg-input); border-radius: var(--radius-sm); border: 1px solid var(--border); }
.m-label { display: block; font-size: .6rem; color: var(--text-muted); font-family: var(--font-mono); margin-bottom: 4px; }
.mv { font-size: 1.3rem; font-weight: 700; font-family: var(--font-mono); color: var(--cyan); }
.mv i { font-size: .65rem; color: var(--text-muted); font-style: normal; margin-left: 1px; }
.gh-devs { display: flex; gap: 10px; margin-bottom: 14px; }
.gh-devs span { font-size: 1.15rem; opacity: .2; transition: .2s; filter: grayscale(1); }
.gh-devs span.on { opacity: 1; filter: grayscale(0) drop-shadow(0 0 5px rgba(43,255,170,.6)); }
.gh-actions { margin-bottom: 14px; }
.gh-actions button { width: 100%; }
.gh-bar { position: absolute; bottom: 0; left: 0; right: 0; height: 2px; } .gh-bar.ok { background: var(--grad-green); } .gh-bar.warn { background: linear-gradient(90deg, var(--orange), var(--red)); }
.grid-empty { grid-column: 1/-1; padding: 60px; }

.command-overview { max-width:1560px; }
.overview-command-head { display:grid; grid-template-columns:minmax(0,1fr) 520px; gap:20px; padding:28px; border-radius:30px; border:1px solid rgba(43,255,170,.16); background:rgba(3,18,18,.62); margin-bottom:14px; }
.eyebrow { font-family:var(--font-mono); letter-spacing:.16em; font-size:.68rem; color:rgba(43,255,170,.72); }
.overview-command-head h2 { margin:10px 0 8px; font-size:clamp(2rem,4vw,3.6rem); letter-spacing:-.06em; line-height:1; }
.overview-command-head p { max-width:600px; color:rgba(234,255,247,.6); }
.command-add { display:grid; grid-template-columns:1fr 1fr auto; gap:10px; align-self:end; }
.bay-filter-bar { width:max-content; margin:0 0 14px; }
.bay-command-grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(320px,1fr)); gap:14px; }
.bay-command-card { min-height:260px; padding:18px; border-radius:28px; border:1px solid rgba(255,255,255,.08); background:linear-gradient(180deg, rgba(255,255,255,.06), rgba(255,255,255,.025)); position:relative; overflow:hidden; }
.bay-command-card.warn { border-color:rgba(255,157,66,.4); box-shadow:inset 0 -4px 0 rgba(255,157,66,.7); }
.bay-command-card.off { opacity:.55; }
.bay-topline { display:flex; align-items:center; gap:8px; }
.bay-topline small { flex:1; color:rgba(234,255,247,.52); font-family:var(--font-mono); }
.bay-topline .delete-btn { border:1px solid rgba(255,71,107,.25); background:rgba(255,71,107,.06); color:#ff8da1; border-radius:999px; padding:5px 10px; font-size:.7rem; transition:all .15s; }
.bay-topline .delete-btn:hover:not(:disabled) { background:rgba(255,71,107,.15); }
.bay-topline .delete-btn:disabled { opacity:.4; cursor:not-allowed; }
.bay-command-card h3 { margin:28px 0 4px; font-size:1.35rem; }
.bay-command-card code { color:rgba(234,255,247,.42); }
.bay-readout { display:grid; grid-template-columns:repeat(3,1fr); gap:8px; margin:22px 0; }
.bay-readout div { padding:12px 8px; border-radius:16px; background:rgba(0,0,0,.18); }
.bay-readout span { display:block; color:rgba(234,255,247,.45); font-size:.68rem; }
.bay-readout strong { display:block; margin-top:6px; font-family:var(--font-mono); color:#2bffaa; font-size:1.25rem; }
.device-strip { display:flex; flex-wrap:wrap; gap:8px; }
.device-strip span { padding:7px 10px; border-radius:999px; background:rgba(255,255,255,.055); color:rgba(234,255,247,.42); font-size:.72rem; }
.device-strip span.on { color:#04110f; background:#2bffaa; }
.bay-foot { position:absolute; right:18px; bottom:16px; color:#2bffaa; font-size:.76rem; } .bay-foot.warn { color:#ffb060; }
@media (max-width:980px) { .overview-command-head, .command-add { grid-template-columns:1fr; } }
</style>