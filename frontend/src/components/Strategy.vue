<template>
  <div class="vd-page">
    <!-- Top Tab Switcher & Action Bar -->
    <section class="vd-card vd-card-pad">
      <div class="vd-toolbar">
        <div class="vd-segmented">
          <button :class="{ active: activeTab === 'linkage' }" @click="activeTab = 'linkage'">
            <span>环境联动规则</span>
            <span class="tab-cnt num">{{ linkageRules.length }}</span>
          </button>
          <button :class="{ active: activeTab === 'timer' }" @click="activeTab = 'timer'">
            <span>Cron 定时任务</span>
            <span class="tab-cnt num">{{ timerRules.length }}</span>
          </button>
          <button :class="{ active: activeTab === 'threshold' }" @click="activeTab = 'threshold'">
            <span>安全越界阈值</span>
            <span class="tab-cnt num">{{ thresholdRules.length }}</span>
          </button>
        </div>

        <button class="vd-btn vd-btn-primary" @click="toggleCurrentForm">
          <UiIcon :name="isCurrentFormOpen ? 'close' : 'plus'" :size="15" />
          <span>{{ isCurrentFormOpen ? '收起编辑器' : addButtonLabel }}</span>
        </button>
      </div>
    </section>

    <!-- ==================== TAB 1: 环境联动规则 ==================== -->
    <template v-if="activeTab === 'linkage'">
      <section v-if="showLinkForm" class="vd-card vd-card-pad editor-card">
        <div class="vd-card-header">
          <div class="vd-card-title">
            <UiIcon name="workflow" :size="17" />
            <span>{{ linkForm.linkageId ? '编辑环境联动策略' : '新建环境联动策略' }}</span>
          </div>
        </div>

        <form @submit.prevent="saveLinkage" class="editor-stack">
          <div class="form-grid-3">
            <div class="vd-field">
              <label class="vd-label">作用温室舱室</label>
              <select v-model="linkForm.greenhouseId" class="vd-select" required>
                <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">
                  {{ g.name }} ({{ g.greenhouseId }})
                </option>
              </select>
            </div>
            <div class="vd-field">
              <label class="vd-label">策略名称 / 备注</label>
              <input v-model="linkForm.description" class="vd-input" placeholder="如 高温低湿自动开启风机排热" />
            </div>
            <div class="vd-field">
              <label class="vd-label">多条件逻辑与连续防抖次数</label>
              <div class="inline-pair">
                <select v-model="linkForm.logic" class="vd-select">
                  <option value="AND">全部满足 (AND)</option>
                  <option value="OR">任一满足 (OR)</option>
                </select>
                <input
                  v-model.number="linkForm.duration"
                  type="number"
                  min="0"
                  class="vd-input num"
                  placeholder="防抖次数(0=即时)"
                  title="连续满足采样次数才触发"
                />
              </div>
            </div>
          </div>

          <div class="sub-block">
            <div class="sub-head">
              <span class="vd-label">触发条件组</span>
              <button type="button" class="vd-btn vd-btn-ghost vd-btn-sm" @click="addCondition">
                <UiIcon name="plus" :size="13" /><span>增加条件</span>
              </button>
            </div>
            <div v-for="(c, i) in linkForm.conditions" :key="i" class="clause-row">
              <select v-model="c.indicator" class="vd-select">
                <option v-for="ind in indicatorOptions" :key="ind.value" :value="ind.value">{{ ind.label }}</option>
              </select>
              <select v-model="c.operator" class="vd-select op-sel mono">
                <option value=">">&gt; 大于</option>
                <option value="<">&lt; 小于</option>
                <option value=">=">&gt;= 不低于</option>
                <option value="<=">&lt;= 不高于</option>
                <option value="==">= 等于</option>
              </select>
              <input v-model.number="c.value" type="number" step="0.1" class="vd-input num" placeholder="阈值" required />
              <button
                v-if="linkForm.conditions.length > 1"
                type="button"
                class="vd-btn vd-btn-ghost vd-btn-sm"
                @click="linkForm.conditions.splice(i, 1)"
              >
                <UiIcon name="trash" :size="14" />
              </button>
            </div>
          </div>

          <div class="sub-block">
            <span class="vd-label">滞回防振荡恢复阈值（可选，低于/高于该值时自动反向恢复）</span>
            <div class="clause-row">
              <select v-model="linkForm.hysteresis.indicator" class="vd-select">
                <option value="">不启用滞回控制</option>
                <option v-for="ind in indicatorOptions" :key="ind.value" :value="ind.value">{{ ind.label }}</option>
              </select>
              <input
                v-if="linkForm.hysteresis.indicator"
                v-model.number="linkForm.hysteresis.offValue"
                type="number"
                step="0.1"
                class="vd-input num"
                placeholder="恢复阈值"
              />
            </div>
          </div>

          <div class="sub-block">
            <div class="sub-head">
              <span class="vd-label">联动执行动作</span>
              <button type="button" class="vd-btn vd-btn-ghost vd-btn-sm" @click="addAction">
                <UiIcon name="plus" :size="13" /><span>增加动作</span>
              </button>
            </div>
            <div v-for="(a, i) in linkForm.actions" :key="i" class="clause-row">
              <select v-model="a.device" class="vd-select">
                <option v-for="dev in deviceOptions" :key="dev.value" :value="dev.value">{{ dev.label }}</option>
              </select>
              <select v-model="a.action" class="vd-select">
                <option :value="true">开启回路 (ON)</option>
                <option :value="false">关闭回路 (OFF)</option>
              </select>
              <button
                v-if="linkForm.actions.length > 1"
                type="button"
                class="vd-btn vd-btn-ghost vd-btn-sm"
                @click="linkForm.actions.splice(i, 1)"
              >
                <UiIcon name="trash" :size="14" />
              </button>
            </div>
          </div>

          <div class="editor-actions">
            <label class="chk-inline">
              <input type="checkbox" v-model="linkForm.enable" />
              <span>保存后立即启用该策略</span>
            </label>
            <div style="display: flex; gap: 10px">
              <button type="button" class="vd-btn vd-btn-secondary" @click="resetLinkForm(); showLinkForm = false">
                取消
              </button>
              <button type="submit" class="vd-btn vd-btn-primary">
                {{ linkForm.linkageId ? '保存修改' : '创建联动规则' }}
              </button>
            </div>
          </div>
        </form>
      </section>

      <section class="rule-cards">
        <article
          v-for="r in linkageRules"
          :key="r.linkageId"
          class="vd-card rule-card"
          :class="{ disabled: !r.enable }"
        >
          <div class="rc-top">
            <div class="rc-title-group">
              <span class="mono gh-tag">{{ r.greenhouseId }}</span>
              <h3>{{ r.description || '未命名联动策略' }}</h3>
            </div>
            <div class="rc-btns">
              <button
                class="vd-btn vd-btn-sm"
                :class="r.enable ? 'vd-btn-soft' : 'vd-btn-secondary'"
                @click="toggleLinkEnable(r)"
              >
                {{ r.enable ? '已启用' : '已停用' }}
              </button>
              <button class="vd-btn vd-btn-secondary vd-btn-sm" @click="editLinkage(r)">编辑</button>
              <button class="vd-btn vd-btn-danger vd-btn-sm" @click="deleteLinkage(r.linkageId)">删除</button>
            </div>
          </div>
          <div class="rc-flow">
            <span class="flow-pill cond">{{ formatCondCn(r.condition) }}</span>
            <UiIcon name="arrow-right" :size="15" />
            <span class="flow-pill act">{{ formatActCn(r.actions) }}</span>
          </div>
        </article>
        <div v-if="!linkageRules.length" class="vd-card vd-empty">暂无环境联动策略，点击右上角新建</div>
      </section>
    </template>

    <!-- ==================== TAB 2: Cron 定时任务 ==================== -->
    <template v-if="activeTab === 'timer'">
      <section v-if="showTimerForm" class="vd-card vd-card-pad editor-card">
        <div class="vd-card-header">
          <div class="vd-card-title">
            <UiIcon name="history" :size="17" />
            <span>{{ timerForm.timerId ? '编辑定时控制任务' : '新建定时控制任务' }}</span>
          </div>
        </div>
        <form @submit.prevent="saveTimer" class="editor-stack">
          <div class="form-grid-3">
            <div class="vd-field">
              <label class="vd-label">作用温室舱室</label>
              <select v-model="timerForm.greenhouseId" class="vd-select" required>
                <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">
                  {{ g.name }} ({{ g.greenhouseId }})
                </option>
              </select>
            </div>
            <div class="vd-field">
              <label class="vd-label">受控执行设备</label>
              <select v-model="timerForm.device" class="vd-select">
                <option v-for="dev in deviceOptions" :key="dev.value" :value="dev.value">{{ dev.label }}</option>
              </select>
            </div>
            <div class="vd-field">
              <label class="vd-label">执行动作</label>
              <select v-model="timerForm.action" class="vd-select">
                <option :value="true">定时开启 (ON)</option>
                <option :value="false">定时关闭 (OFF)</option>
              </select>
            </div>
          </div>

          <div class="form-grid-2">
            <div class="vd-field">
              <label class="vd-label">Cron 调度表达式（如每天早 8 点：0 0 8 * * ?）</label>
              <input v-model="timerForm.executeTime" class="vd-input mono" placeholder="0 0 8 * * ?" required />
            </div>
            <div class="vd-field">
              <label class="vd-label">任务描述</label>
              <input v-model="timerForm.description" class="vd-input" placeholder="如 每日晨间定时开启植物补光灯" />
            </div>
          </div>

          <div class="editor-actions">
            <label class="chk-inline">
              <input type="checkbox" v-model="timerForm.enable" />
              <span>立即启用该定时计划</span>
            </label>
            <div style="display: flex; gap: 10px">
              <button type="button" class="vd-btn vd-btn-secondary" @click="resetTimerForm(); showTimerForm = false">
                取消
              </button>
              <button type="submit" class="vd-btn vd-btn-primary">
                {{ timerForm.timerId ? '更新定时任务' : '创建定时任务' }}
              </button>
            </div>
          </div>
        </form>
      </section>

      <section class="rule-cards">
        <article
          v-for="r in timerRules"
          :key="r.timerId"
          class="vd-card rule-card"
          :class="{ disabled: !r.enable }"
        >
          <div class="rc-top">
            <div class="rc-title-group">
              <span class="mono gh-tag">{{ r.greenhouseId }}</span>
              <h3>{{ r.description || '定时调度任务' }}</h3>
            </div>
            <div class="rc-btns">
              <button
                class="vd-btn vd-btn-sm"
                :class="r.enable ? 'vd-btn-soft' : 'vd-btn-secondary'"
                @click="toggleTimerEnable(r)"
              >
                {{ r.enable ? '已启用' : '已停用' }}
              </button>
              <button class="vd-btn vd-btn-secondary vd-btn-sm" @click="editTimer(r)">编辑</button>
              <button class="vd-btn vd-btn-danger vd-btn-sm" @click="deleteTimer(r.timerId)">删除</button>
            </div>
          </div>
          <div class="rc-flow">
            <span class="flow-pill cond mono">CRON: {{ r.executeTime }}</span>
            <UiIcon name="arrow-right" :size="15" />
            <span class="flow-pill act">{{ deviceCn(r.device) }} · {{ r.action ? '开启' : '关闭' }}</span>
          </div>
        </article>
        <div v-if="!timerRules.length" class="vd-card vd-empty">暂无 Cron 定时控制任务</div>
      </section>
    </template>

    <!-- ==================== TAB 3: 安全越界阈值 ==================== -->
    <template v-if="activeTab === 'threshold'">
      <section v-if="showThresholdForm" class="vd-card vd-card-pad editor-card">
        <div class="vd-card-header">
          <div class="vd-card-title">
            <UiIcon name="bell" :size="17" />
            <span>{{ thresholdForm.ruleId ? '编辑越界告警阈值' : '新建越界告警阈值' }}</span>
          </div>
        </div>
        <form @submit.prevent="saveThreshold" class="editor-stack">
          <div class="form-grid-4">
            <div class="vd-field">
              <label class="vd-label">监控温室舱室</label>
              <select v-model="thresholdForm.greenhouseId" class="vd-select" required>
                <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">
                  {{ g.name }} ({{ g.greenhouseId }})
                </option>
              </select>
            </div>
            <div class="vd-field">
              <label class="vd-label">监控指标</label>
              <select v-model="thresholdForm.indicator" class="vd-select">
                <option v-for="ind in indicatorOptions" :key="ind.value" :value="ind.value">{{ ind.label }}</option>
              </select>
            </div>
            <div class="vd-field">
              <label class="vd-label">下限阈值 (Min)</label>
              <input v-model.number="thresholdForm.minValue" type="number" step="0.1" class="vd-input num" placeholder="低于此值告警" />
            </div>
            <div class="vd-field">
              <label class="vd-label">上限阈值 (Max)</label>
              <input v-model.number="thresholdForm.maxValue" type="number" step="0.1" class="vd-input num" placeholder="高于此值告警" />
            </div>
          </div>

          <div class="editor-actions">
            <label class="chk-inline">
              <input type="checkbox" v-model="thresholdForm.enable" />
              <span>启用该指标越界告警监测</span>
            </label>
            <div style="display: flex; gap: 10px">
              <button type="button" class="vd-btn vd-btn-secondary" @click="resetThresholdForm(); showThresholdForm = false">
                取消
              </button>
              <button type="submit" class="vd-btn vd-btn-primary">
                {{ thresholdForm.ruleId ? '更新阈值规则' : '保存阈值规则' }}
              </button>
            </div>
          </div>
        </form>
      </section>

      <section class="rule-cards">
        <article
          v-for="r in thresholdRules"
          :key="r.ruleId"
          class="vd-card rule-card"
          :class="{ disabled: !r.enable }"
        >
          <div class="rc-top">
            <div class="rc-title-group">
              <span class="mono gh-tag">{{ r.greenhouseId }}</span>
              <h3>{{ indicatorCn(r.indicator) }}安全阈值防护</h3>
            </div>
            <div class="rc-btns">
              <button
                class="vd-btn vd-btn-sm"
                :class="r.enable ? 'vd-btn-soft' : 'vd-btn-secondary'"
                @click="toggleThresholdEnable(r)"
              >
                {{ r.enable ? '监测中' : '已停用' }}
              </button>
              <button class="vd-btn vd-btn-secondary vd-btn-sm" @click="editThreshold(r)">编辑</button>
              <button class="vd-btn vd-btn-danger vd-btn-sm" @click="deleteThreshold(r.ruleId)">删除</button>
            </div>
          </div>
          <div class="rc-flow">
            <span class="flow-pill cond num">
              允许安全区间：{{ r.minValue ?? '-∞' }} ~ {{ r.maxValue ?? '+∞' }} {{ indicatorUnit(r.indicator) }}
            </span>
          </div>
        </article>
        <div v-if="!thresholdRules.length" class="vd-card vd-empty">暂无传感器阈值告警规则</div>
      </section>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  getLinkageList, saveLinkageRule, deleteLinkageRule,
  getTimerList, saveTimerRule, deleteTimerRule,
  getThresholdList, saveThresholdRule, deleteThresholdRule
} from '../api.js'
import { useGreenhouse } from '../composables/useGreenhouse.js'
import { useToast } from '../composables/useToast.js'
import UiIcon from './UiIcon.vue'

const { greenhouses, currentGreenhouseId, initGreenhouseSelect } = useGreenhouse()
const toast = useToast()

const activeTab = ref('linkage')
const linkageRules = ref([])
const timerRules = ref([])
const thresholdRules = ref([])

const showLinkForm = ref(false)
const showTimerForm = ref(false)
const showThresholdForm = ref(false)

const indicatorOptions = [
  { value: 'Temperature', label: '空气温度 (°C)', unit: '°C' },
  { value: 'Humidity', label: '空气湿度 (%)', unit: '%' },
  { value: 'Luminance', label: '光照强度 (lx)', unit: 'lx' },
  { value: 'SoilMoisture', label: '土壤含水率 (%)', unit: '%' }
]

const deviceOptions = [
  { value: 'Light', label: '植物补光灯 (Light)' },
  { value: 'Motor', label: '环流风机 (Motor)' },
  { value: 'Pump', label: '滴灌水泵 (Pump)' },
  { value: 'Curtain', label: '电动遮阳帘 (Curtain)' }
]

const isCurrentFormOpen = computed(() => {
  if (activeTab.value === 'linkage') return showLinkForm.value
  if (activeTab.value === 'timer') return showTimerForm.value
  return showThresholdForm.value
})

const addButtonLabel = computed(() => ({
  linkage: '新建联动规则',
  timer: '新建定时任务',
  threshold: '新建告警阈值'
}[activeTab.value]))

function toggleCurrentForm() {
  if (activeTab.value === 'linkage') {
    showLinkForm.value = !showLinkForm.value
    if (!showLinkForm.value) resetLinkForm()
  } else if (activeTab.value === 'timer') {
    showTimerForm.value = !showTimerForm.value
    if (!showTimerForm.value) resetTimerForm()
  } else {
    showThresholdForm.value = !showThresholdForm.value
    if (!showThresholdForm.value) resetThresholdForm()
  }
}

const defaultGh = () => currentGreenhouseId.value || 'gh_01'

const defaultLinkForm = () => ({
  linkageId: '',
  greenhouseId: defaultGh(),
  description: '',
  logic: 'AND',
  duration: 0,
  enable: true,
  conditions: [{ indicator: 'Temperature', operator: '>', value: 30 }],
  hysteresis: { indicator: '', offValue: 26 },
  actions: [{ device: 'Motor', action: true }]
})

const defaultTimerForm = () => ({
  timerId: '',
  greenhouseId: defaultGh(),
  device: 'Light',
  action: true,
  executeTime: '0 0 8 * * ?',
  enable: true,
  description: ''
})

const defaultThresholdForm = () => ({
  ruleId: '',
  greenhouseId: defaultGh(),
  indicator: 'Temperature',
  minValue: 12,
  maxValue: 34,
  enable: true
})

const linkForm = ref(defaultLinkForm())
const timerForm = ref(defaultTimerForm())
const thresholdForm = ref(defaultThresholdForm())

function resetLinkForm() { linkForm.value = defaultLinkForm() }
function resetTimerForm() { timerForm.value = defaultTimerForm() }
function resetThresholdForm() { thresholdForm.value = defaultThresholdForm() }

function addCondition() {
  linkForm.value.conditions.push({ indicator: 'Humidity', operator: '<', value: 40 })
}
function addAction() {
  linkForm.value.actions.push({ device: 'Light', action: true })
}

function indicatorCn(key) {
  return ({ Temperature: '空气温度', Humidity: '空气湿度', Luminance: '光照强度', SoilMoisture: '土壤含水率' }[key] || key)
}
function indicatorUnit(key) {
  return ({ Temperature: '°C', Humidity: '%', Luminance: 'lx', SoilMoisture: '%' }[key] || '')
}
function deviceCn(key) {
  return ({ Light: '补光灯', Motor: '环流风机', Pump: '滴灌水泵', Curtain: '电动遮阳帘' }[key] || key)
}

function formatCondCn(c) {
  try {
    const j = typeof c === 'string' ? JSON.parse(c) : c
    const joiner = j.logic === 'OR' ? ' 或 ' : ' 且 '
    const expr = (j.items || [])
      .map(i => `${indicatorCn(i.indicator)} ${i.operator} ${i.value}${indicatorUnit(i.indicator)}`)
      .join(joiner)
    const extra = j.duration ? ` (连续 ${j.duration} 次)` : ''
    return (expr || '无条件') + extra
  } catch {
    return String(c || '-')
  }
}

function formatActCn(a) {
  try {
    const j = typeof a === 'string' ? JSON.parse(a) : a
    return (j || []).map(x => `${x.action ? '开启' : '关闭'} ${deviceCn(x.device)}`).join('，') || '-'
  } catch {
    return String(a || '-')
  }
}

async function refreshAll() {
  const [lr, tr, thr] = await Promise.allSettled([
    getLinkageList(),
    getTimerList(),
    getThresholdList()
  ])
  if (lr.status === 'fulfilled') linkageRules.value = (lr.value?.data || []).filter(r => r.linkageId)
  if (tr.status === 'fulfilled') timerRules.value = (tr.value?.data || []).filter(r => r.timerId)
  if (thr.status === 'fulfilled') thresholdRules.value = thr.value?.data || []
}

// ---- Linkage CRUD ----
async function saveLinkage() {
  const f = linkForm.value
  const condition = { logic: f.logic, items: f.conditions }
  if (f.duration > 0) condition.duration = f.duration
  if (f.hysteresis?.indicator) condition.hysteresis = f.hysteresis
  const body = {
    greenhouseId: f.greenhouseId,
    condition,
    actions: f.actions,
    enable: f.enable,
    description: f.description
  }
  if (f.linkageId) body.linkageId = f.linkageId
  try {
    await saveLinkageRule(body)
    toast.success('联动规则已保存')
    resetLinkForm()
    showLinkForm.value = false
    await refreshAll()
  } catch (e) {
    toast.error('保存失败：' + e.message)
  }
}

function editLinkage(r) {
  try {
    const c = typeof r.condition === 'string' ? JSON.parse(r.condition) : r.condition
    const a = typeof r.actions === 'string' ? JSON.parse(r.actions) : r.actions
    linkForm.value = {
      linkageId: r.linkageId,
      greenhouseId: r.greenhouseId,
      description: r.description || '',
      logic: c.logic || 'AND',
      duration: c.duration || 0,
      enable: !!r.enable,
      conditions: c.items || [{ indicator: 'Temperature', operator: '>', value: 30 }],
      hysteresis: c.hysteresis || { indicator: '', offValue: 26 },
      actions: a || [{ device: 'Motor', action: true }]
    }
    showLinkForm.value = true
  } catch (e) {
    toast.error('解析规则失败：' + e.message)
  }
}

async function toggleLinkEnable(r) {
  try {
    const c = typeof r.condition === 'string' ? JSON.parse(r.condition) : r.condition
    const a = typeof r.actions === 'string' ? JSON.parse(r.actions) : r.actions
    await saveLinkageRule({
      linkageId: r.linkageId,
      greenhouseId: r.greenhouseId,
      condition: c,
      actions: a,
      enable: !r.enable,
      description: r.description || ''
    })
    toast.success(!r.enable ? '联动规则已启用' : '联动规则已停用')
    await refreshAll()
  } catch (e) {
    toast.error(e.message)
  }
}

async function deleteLinkage(id) {
  try {
    await deleteLinkageRule(id)
    toast.info('已删除联动规则')
    await refreshAll()
  } catch (e) {
    toast.error(e.message)
  }
}

// ---- Timer CRUD ----
async function saveTimer() {
  const f = timerForm.value
  const body = {
    greenhouseId: f.greenhouseId,
    device: f.device,
    action: f.action,
    executeTime: f.executeTime,
    enable: f.enable,
    description: f.description
  }
  if (f.timerId) body.timerId = f.timerId
  try {
    await saveTimerRule(body)
    toast.success('定时任务已保存')
    resetTimerForm()
    showTimerForm.value = false
    await refreshAll()
  } catch (e) {
    toast.error('保存失败：' + e.message)
  }
}

function editTimer(r) {
  timerForm.value = {
    timerId: r.timerId,
    greenhouseId: r.greenhouseId,
    device: r.device,
    action: !!r.action,
    executeTime: r.executeTime,
    enable: !!r.enable,
    description: r.description || ''
  }
  showTimerForm.value = true
}

async function toggleTimerEnable(r) {
  try {
    await saveTimerRule({
      timerId: r.timerId,
      greenhouseId: r.greenhouseId,
      device: r.device,
      action: !!r.action,
      executeTime: r.executeTime,
      enable: !r.enable,
      description: r.description || ''
    })
    toast.success(!r.enable ? '定时任务已启用' : '定时任务已停用')
    await refreshAll()
  } catch (e) {
    toast.error(e.message)
  }
}

async function deleteTimer(id) {
  try {
    await deleteTimerRule(id)
    toast.info('已删除定时任务')
    await refreshAll()
  } catch (e) {
    toast.error(e.message)
  }
}

// ---- Threshold CRUD ----
async function saveThreshold() {
  const f = thresholdForm.value
  const body = {
    greenhouseId: f.greenhouseId,
    indicator: f.indicator,
    minValue: f.minValue !== '' && f.minValue != null ? Number(f.minValue) : null,
    maxValue: f.maxValue !== '' && f.maxValue != null ? Number(f.maxValue) : null,
    enable: f.enable
  }
  if (f.ruleId) body.ruleId = f.ruleId
  try {
    await saveThresholdRule(body)
    toast.success('安全阈值规则已保存')
    resetThresholdForm()
    showThresholdForm.value = false
    await refreshAll()
  } catch (e) {
    toast.error('保存失败：' + e.message)
  }
}

function editThreshold(r) {
  thresholdForm.value = {
    ruleId: r.ruleId,
    greenhouseId: r.greenhouseId,
    indicator: r.indicator,
    minValue: r.minValue,
    maxValue: r.maxValue,
    enable: !!r.enable
  }
  showThresholdForm.value = true
}

async function toggleThresholdEnable(r) {
  try {
    await saveThresholdRule({
      ruleId: r.ruleId,
      greenhouseId: r.greenhouseId,
      indicator: r.indicator,
      minValue: r.minValue,
      maxValue: r.maxValue,
      enable: !r.enable
    })
    toast.success(!r.enable ? '阈值监测已启用' : '阈值监测已停用')
    await refreshAll()
  } catch (e) {
    toast.error(e.message)
  }
}

async function deleteThreshold(ruleId) {
  try {
    await deleteThresholdRule(ruleId)
    toast.info('已删除安全阈值规则')
    await refreshAll()
  } catch (e) {
    toast.error(e.message)
  }
}

onMounted(async () => {
  await initGreenhouseSelect()
  resetLinkForm()
  resetTimerForm()
  resetThresholdForm()
  await refreshAll()
})
</script>

<style scoped>
.tab-cnt {
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 11px;
  background: var(--bg-muted);
}

.vd-segmented button.active .tab-cnt {
  background: var(--accent-soft);
  color: var(--accent);
}

.editor-card {
  border-color: var(--accent-border);
}

.editor-stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.form-grid-3 {
  display: grid;
  grid-template-columns: 1fr 1.4fr 1.3fr;
  gap: 12px;
}

.form-grid-2 {
  display: grid;
  grid-template-columns: 1fr 1.3fr;
  gap: 12px;
}

.inline-pair {
  display: grid;
  grid-template-columns: 1.1fr 1fr;
  gap: 8px;
}

.sub-block {
  padding: 14px 16px;
  border-radius: 11px;
  background: var(--bg-canvas);
  border: 1px solid var(--border-subtle);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.sub-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.clause-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.op-sel {
  width: 128px;
}

.editor-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  padding-top: 8px;
  border-top: 1px solid var(--border-subtle);
}

.chk-inline {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;
}

.chk-inline input {
  accent-color: var(--accent);
}

.rule-cards {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.rule-card {
  padding: 18px 22px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.rule-card.disabled {
  opacity: 0.58;
}

.rc-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.rc-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

.rc-title-group h3 {
  font-size: 15px;
  font-weight: 650;
}

.gh-tag {
  padding: 2px 9px;
  border-radius: 6px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 12px;
  font-weight: 700;
}

.rc-btns {
  display: flex;
  gap: 8px;
}

.rc-flow {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  color: var(--text-tertiary);
}

.flow-pill {
  padding: 6px 12px;
  border-radius: 8px;
  font-size: 13px;
}

.flow-pill.cond {
  background: var(--bg-subtle);
  color: var(--text-secondary);
}

.flow-pill.act {
  background: var(--c-success-soft);
  color: var(--c-success);
  font-weight: 600;
}

@media (max-width: 960px) {
  .form-grid-4,
  .form-grid-3,
  .form-grid-2 {
    grid-template-columns: 1fr;
  }
}
</style>
