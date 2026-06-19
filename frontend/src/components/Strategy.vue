<template>
  <div class="strategy-page nx-enter">
    <h2 class="nx-title">🧬 联动策略</h2>

    <!-- ====== 联动规则 ====== -->
    <div class="nx-panel panel">
      <div class="nx-hdr"><span>联动规则</span><button class="nx-btn-ghost" @click="showLinkForm = !showLinkForm; if(!showLinkForm) resetLinkForm()">{{ showLinkForm ? '收起' : '+ 添加' }}</button></div>
      <transition name="form-slide">
        <form v-if="showLinkForm" @submit.prevent="saveLinkage" class="rule-form">
          <div class="form-row">
            <input v-model="linkForm.greenhouseId" placeholder="大棚ID" class="nx-input" />
            <input v-model="linkForm.description" placeholder="描述" class="nx-input flex-2" />
          </div>
          <div class="form-row">
            <select v-model="linkForm.logic" class="nx-input inp-sm"><option value="AND">AND</option><option value="OR">OR</option></select>
            <input v-model.number="linkForm.duration" type="number" placeholder="持续(次)" class="nx-input inp-sm" />
            <label class="chk"><input type="checkbox" v-model="linkForm.enable" /> 启用</label>
          </div>
          <div class="sub-hdr">// 条件</div>
          <div v-for="(c,i) in linkForm.conditions" :key="i" class="cond-row">
            <select v-model="c.indicator" class="nx-input inp-sm"><option>Temperature</option><option>Humidity</option><option>Luminance</option><option>SoilMoisture</option></select>
            <select v-model="c.operator" class="nx-input inp-xs"><option value=">">&gt;</option><option value="<">&lt;</option><option value=">=">&gt;=</option><option value="<=">&lt;=</option><option value="==">=</option></select>
            <input v-model.number="c.value" type="number" placeholder="值" class="nx-input inp-sm" />
            <button type="button" class="btn-xs" @click="removeCondition(i)">✕</button>
          </div>
          <button type="button" class="btn-dash" @click="addCondition">+ 条件</button>

          <div class="sub-hdr">// 滞回（可选）</div>
          <div class="form-row">
            <select v-model="linkForm.hysteresis.indicator" class="nx-input inp-sm"><option value="">无</option><option>Temperature</option><option>Humidity</option><option>Luminance</option></select>
            <input v-model.number="linkForm.hysteresis.offValue" type="number" placeholder="关闭阈值" class="nx-input inp-sm" />
          </div>

          <div class="sub-hdr">// 动作</div>
          <div v-for="(a,i) in linkForm.actions" :key="i" class="cond-row">
            <select v-model="a.device" class="nx-input inp-sm"><option>Light</option><option>Motor</option><option>Pump</option><option>Curtain</option></select>
            <select v-model="a.action" class="nx-input inp-xs"><option :value="true">开</option><option :value="false">关</option></select>
            <button type="button" class="btn-xs" @click="removeAction(i)">✕</button>
          </div>
          <button type="button" class="btn-dash" @click="addAction">+ 动作</button>
          <div class="form-row btn-row">
            <button class="nx-btn">{{ linkForm.linkageId ? '更新联动规则' : '创建联动规则' }}</button>
            <button v-if="linkForm.linkageId" type="button" class="nx-btn-ghost" @click="resetLinkForm(); showLinkForm = false">取消编辑</button>
          </div>
        </form>
      </transition>

      <div class="rule-list">
        <div v-for="r in linkageRules" :key="r.linkageId" class="rule-item" :class="{ off: !r.enable }">
          <div class="rule-head">
            <span class="rule-title">{{ r.description || r.linkageId }}</span>
            <div class="rule-head-r">
              <button class="btn-toggle" :class="{ on: r.enable }" @click="toggleLinkEnable(r)">{{ r.enable ? '启用' : '禁用' }}</button>
              <button class="btn-edit" @click="editLinkage(r)">编辑</button>
              <button class="nx-btn-danger" @click="deleteLinkage(r.linkageId)">删除</button>
            </div>
          </div>
          <div class="rule-detail">{{ formatCond(r.condition) }} <span class="r-arr">→</span> {{ formatAct(r.actions) }}</div>
        </div>
        <div v-if="!linkageRules.length" class="nx-empty">暂无联动规则</div>
      </div>
    </div>

    <!-- ====== 定时规则 ====== -->
    <div class="nx-panel panel">
      <div class="nx-hdr"><span>定时规则</span><button class="nx-btn-ghost" @click="showTimerForm = !showTimerForm; if(!showTimerForm) resetTimerForm()">{{ showTimerForm ? '收起' : '+ 添加' }}</button></div>
      <transition name="form-slide">
        <form v-if="showTimerForm" @submit.prevent="saveTimer" class="rule-form">
          <div class="form-row">
            <input v-model="timerForm.greenhouseId" placeholder="大棚ID" class="nx-input" />
            <select v-model="timerForm.device" class="nx-input"><option>Light</option><option>Motor</option><option>Pump</option><option>Curtain</option></select>
            <select v-model="timerForm.action" class="nx-input inp-sm"><option :value="true">开</option><option :value="false">关</option></select>
            <label class="chk"><input type="checkbox" v-model="timerForm.enable" /> 启用</label>
          </div>
          <div class="form-row">
            <input v-model="timerForm.executeTime" placeholder="Cron 表达式" class="nx-input flex-2" />
            <input v-model="timerForm.description" placeholder="描述" class="nx-input flex-2" />
          </div>
          <div class="form-row btn-row">
            <button class="nx-btn">{{ timerForm.timerId ? '更新定时规则' : '创建定时规则' }}</button>
            <button v-if="timerForm.timerId" type="button" class="nx-btn-ghost" @click="resetTimerForm(); showTimerForm = false">取消编辑</button>
          </div>
        </form>
      </transition>

      <div class="rule-list">
        <div v-for="r in timerRules" :key="r.timerId" class="rule-item" :class="{ off: !r.enable }">
          <div class="rule-head">
            <span class="rule-title">{{ r.description || r.timerId }}</span>
            <div class="rule-head-r">
              <button class="btn-toggle" :class="{ on: r.enable }" @click="toggleTimerEnable(r)">{{ r.enable ? '启用' : '禁用' }}</button>
              <button class="btn-edit" @click="editTimer(r)">编辑</button>
              <button class="nx-btn-danger" @click="deleteTimer(r.timerId)">删除</button>
            </div>
          </div>
          <div class="rule-detail">{{ r.device }} {{ r.action ? '开' : '关' }} <span class="r-arr">@</span> {{ r.executeTime }}</div>
        </div>
        <div v-if="!timerRules.length" class="nx-empty">暂无定时规则</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { getLinkageList, saveLinkageRule, deleteLinkageRule, getTimerList, saveTimerRule, deleteTimerRule } from '../api.js';

const linkageRules = ref([]);
const timerRules = ref([]);
const showLinkForm = ref(false);
const showTimerForm = ref(false);

const defaultLinkForm = () => ({ linkageId: '', greenhouseId: 'gh_01', description: '', logic: 'AND', duration: 0, enable: true, conditions: [{ indicator: 'Temperature', operator: '>', value: 30 }], hysteresis: { indicator: '', offValue: 0 }, actions: [{ device: 'Motor', action: true }] });
const defaultTimerForm = () => ({ timerId: '', greenhouseId: 'gh_01', device: 'Light', action: true, executeTime: '0 0 8 * * ?', enable: true, description: '' });
const linkForm = ref(defaultLinkForm());
const timerForm = ref(defaultTimerForm());

// 重置联动表单
function resetLinkForm() {
  linkForm.value = defaultLinkForm();
}

// 重置定时表单
function resetTimerForm() {
  timerForm.value = defaultTimerForm();
}

// 添加条件
function addCondition() {
  linkForm.value.conditions.push({ indicator: 'Temperature', operator: '>', value: 30 });
}

// 移除条件
function removeCondition(index) {
  linkForm.value.conditions.splice(index, 1);
}

// 添加动作
function addAction() {
  linkForm.value.actions.push({ device: 'Light', action: true });
}

// 移除动作
function removeAction(index) {
  linkForm.value.actions.splice(index, 1);
}

function formatCond(c) { try { const j = typeof c === 'string' ? JSON.parse(c) : c; return j.items?.map(i => `${i.indicator}${i.operator}${i.value}`).join(` ${j.logic} `) || '-'; } catch { return c || '-'; } }
function formatAct(a) { try { const j = typeof a === 'string' ? JSON.parse(a) : a; return j?.map(x => `${x.device}:${x.action?'开':'关'}`).join(', ') || '-'; } catch { return a || '-'; } }

async function refreshAll() {
  try { const lr = await getLinkageList(); linkageRules.value = (lr?.data || []).filter(r => r.greenhouseId && r.linkageId); } catch {}
  try { const tr = await getTimerList(); timerRules.value = (tr?.data || []).filter(r => r.greenhouseId && r.timerId); } catch {}
}

async function saveLinkage() {
  const f = linkForm.value;
  const condition = { logic: f.logic, items: f.conditions };
  if (f.duration > 0) condition.duration = f.duration;
  if (f.hysteresis?.indicator) condition.hysteresis = f.hysteresis;
  const body = { greenhouseId: f.greenhouseId, condition, actions: f.actions, enable: f.enable, description: f.description };
  if (f.linkageId) body.linkageId = f.linkageId;
  try {
    await saveLinkageRule(body);
    resetLinkForm();
    showLinkForm.value = false;
    await refreshAll();
  } catch (e) { alert('保存失败: ' + e.message); }
}

function editLinkage(r) {
  try {
    const c = typeof r.condition === 'string' ? JSON.parse(r.condition) : r.condition;
    const a = typeof r.actions === 'string' ? JSON.parse(r.actions) : r.actions;
    linkForm.value = { linkageId: r.linkageId, greenhouseId: r.greenhouseId, description: r.description || '', logic: c.logic || 'AND', duration: c.duration || 0, enable: r.enable, conditions: c.items || [{ indicator: 'Temperature', operator: '>', value: 30 }], hysteresis: c.hysteresis || { indicator: '', offValue: 0 }, actions: a || [{ device: 'Motor', action: true }] };
    showLinkForm.value = true;
  } catch (e) { alert('解析规则失败: ' + e.message); }
}

async function toggleLinkEnable(r) {
  try {
    const c = typeof r.condition === 'string' ? JSON.parse(r.condition) : r.condition;
    const a = typeof r.actions === 'string' ? JSON.parse(r.actions) : r.actions;
    await saveLinkageRule({ linkageId: r.linkageId, greenhouseId: r.greenhouseId, condition: c, actions: a, enable: !r.enable, description: r.description || '' });
    await refreshAll();
  } catch (e) { alert('切换失败: ' + e.message); }
}

async function deleteLinkage(id) { if (!confirm('确认删除?')) return; try { await deleteLinkageRule(id); await refreshAll(); } catch {} }

async function saveTimer() {
  const f = timerForm.value;
  const body = { greenhouseId: f.greenhouseId, device: f.device, action: f.action, executeTime: f.executeTime, enable: f.enable, description: f.description };
  if (f.timerId) body.timerId = f.timerId;
  try {
    await saveTimerRule(body);
    resetTimerForm();
    showTimerForm.value = false;
    await refreshAll();
  } catch (e) { alert('保存失败: ' + e.message); }
}

function editTimer(r) {
  timerForm.value = { timerId: r.timerId, greenhouseId: r.greenhouseId, device: r.device, action: r.action, executeTime: r.executeTime, enable: r.enable, description: r.description || '' };
  showTimerForm.value = true;
}

async function toggleTimerEnable(r) {
  try {
    await saveTimerRule({ timerId: r.timerId, greenhouseId: r.greenhouseId, device: r.device, action: r.action, executeTime: r.executeTime, enable: !r.enable, description: r.description || '' });
    await refreshAll();
  } catch (e) { alert('切换失败: ' + e.message); }
}

async function deleteTimer(id) { if (!confirm('确认删除?')) return; try { await deleteTimerRule(id); await refreshAll(); } catch {} }

onMounted(refreshAll);
</script>

<style scoped>
.strategy-page { max-width: 1200px; }
.panel { padding: var(--space-md) var(--space-lg) var(--space-lg); margin-bottom: var(--space-lg); }

/* 表单过渡动画 */
.form-slide-enter-active, .form-slide-leave-active { transition: all .3s ease; max-height: 1000px; overflow: hidden; }
.form-slide-enter-from, .form-slide-leave-to { max-height: 0; opacity: 0; margin-top: 0; }

.rule-form { display: flex; flex-direction: column; gap: 10px; padding: var(--space-lg); background: var(--bg-input); border: 1px solid var(--border); border-radius: var(--radius-sm); margin-bottom: var(--space-md); }
.form-row { display: flex; gap: 10px; align-items: center; flex-wrap: wrap; }
.btn-row { margin-top: 6px; }
.form-row .nx-input { flex: 1; }
.sub-hdr { font-size: .68rem; color: var(--cyan-dim); font-family: var(--font-mono); margin-top: 10px; letter-spacing: 1px; }
.cond-row { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.inp-sm { width: 110px; flex: none !important; }
.inp-xs { width: 72px; flex: none !important; }
.flex-2 { flex: 2 !important; min-width: 150px; }
.chk { font-size: .78rem; color: var(--text-dim); font-family: var(--font-mono); display: flex; align-items: center; gap: 6px; cursor: pointer; }
.chk input { accent-color: var(--cyan); }
.btn-xs { padding: 5px 9px; border: 1px solid var(--border); background: transparent; color: var(--red); border-radius: 5px; font-size: .7rem; transition: all .15s; }
.btn-xs:hover { background: rgba(255,71,107,.1); }
.btn-dash { padding: 7px 16px; border: 1px dashed var(--border-strong); background: transparent; color: var(--text-dim); border-radius: var(--radius-sm); font-size: .75rem; font-family: var(--font-mono); align-self: flex-start; transition: all .15s; }
.btn-dash:hover { border-color: var(--cyan); color: var(--cyan); }

.rule-list { display: flex; flex-direction: column; gap: 8px; }
.rule-item { background: var(--bg-input); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: var(--space-md); transition: border-color .15s; }
.rule-item:hover { border-color: var(--border-strong); }
.rule-item.off { opacity: .45; }
.rule-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; flex-wrap: wrap; gap: 8px; }
.rule-title { font-weight: 600; font-size: .9rem; }
.rule-head-r { display: flex; gap: 6px; }
.btn-toggle { padding: 4px 12px; border: 1px solid var(--border); background: transparent; border-radius: var(--radius-sm); font-size: .7rem; font-family: var(--font-mono); color: var(--text-dim); transition: all .15s; }
.btn-toggle.on { border-color: var(--green); color: var(--green); background: rgba(43,255,170,.06); }
.btn-edit { padding: 4px 12px; border: 1px solid rgba(34,224,255,.25); background: transparent; color: var(--cyan); border-radius: var(--radius-sm); font-size: .7rem; font-family: var(--font-mono); transition: all .15s; }
.btn-edit:hover { background: rgba(34,224,255,.08); }
.rule-detail { font-size: .8rem; color: var(--text-dim); font-family: var(--font-mono); }
.r-arr { color: var(--violet); font-weight: 700; }
</style>