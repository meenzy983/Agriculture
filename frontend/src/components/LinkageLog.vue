<template>
  <div class="vd-page">
    <!-- Mode & Filter Toolbar -->
    <section class="vd-card vd-card-pad">
      <div class="vd-toolbar">
        <div class="vd-segmented">
          <button :class="{ active: tab === 'linkage' }" @click="tab = 'linkage'">
            <span>自动化联动轨迹</span>
          </button>
          <button :class="{ active: tab === 'warning' }" @click="tab = 'warning'">
            <span>阈值告警处置库</span>
          </button>
        </div>

        <div v-if="tab === 'warning'" class="vd-toolbar-group">
          <select v-model="warningFilter" class="vd-select" @change="warningPage = 1; loadWarnings()">
            <option value="">全部告警状态</option>
            <option value="active">未处置 (active)</option>
            <option value="acknowledged">已确认 (acknowledged)</option>
            <option value="resolved">已消警 (resolved)</option>
          </select>
          <button class="vd-btn vd-btn-secondary" @click="loadWarnings">
            <UiIcon name="refresh" :size="14" /><span>刷新</span>
          </button>
        </div>
        <button v-else class="vd-btn vd-btn-secondary" @click="loadLinkageLogs">
          <UiIcon name="refresh" :size="14" /><span>刷新近 7 天记录</span>
        </button>
      </div>
    </section>

    <!-- Tab 1: Linkage Execution Timeline Table -->
    <section v-if="tab === 'linkage'" class="vd-card vd-card-pad">
      <div class="vd-table-wrap">
        <table class="vd-table">
          <thead>
            <tr>
              <th>触发时间</th>
              <th>温室舱室</th>
              <th>触发环境条件快照</th>
              <th>执行控制动作</th>
              <th>状态</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="l in logs" :key="l.logId">
              <td class="num" style="color: var(--text-secondary)">{{ formatTime(l.triggerTime) }}</td>
              <td><code class="gh-code mono">{{ l.greenhouseId }}</code></td>
              <td>{{ humanizeCondition(l.triggerConditions) }}</td>
              <td style="font-weight: 600">{{ humanizeAction(l.execAction) }}</td>
              <td>
                <span
                  class="vd-badge"
                  :class="l.status === 'success' ? 'vd-badge-success' : 'vd-badge-danger'"
                >
                  {{ l.status === 'success' ? '执行成功' : '执行失败' }}
                </span>
                <div v-if="l.errorMsg" class="err-note">{{ l.errorMsg }}</div>
              </td>
            </tr>
            <tr v-if="!logs.length">
              <td colspan="5" class="vd-empty">近 7 天内暂无自动化联动触发记录</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- Tab 2: Threshold Warnings Management -->
    <section v-else class="vd-card vd-card-pad">
      <div class="vd-table-wrap">
        <table class="vd-table">
          <thead>
            <tr>
              <th>告警时间</th>
              <th>所属温室</th>
              <th>越界详情</th>
              <th>处置状态</th>
              <th style="text-align: right">闭环操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="w in warnings" :key="w.id">
              <td class="num" style="color: var(--text-secondary)">{{ formatTime(w.time) }}</td>
              <td><code class="gh-code mono">{{ w.deviceName }}</code></td>
              <td>{{ formatWarnDetail(w.content) }}</td>
              <td>
                <span class="vd-badge" :class="warnBadgeClass(w.status)">
                  {{ warnStatusCn(w.status) }}
                </span>
              </td>
              <td style="text-align: right">
                <div class="row-btns">
                  <button
                    v-if="!w.status || w.status === 'active'"
                    class="vd-btn vd-btn-secondary vd-btn-sm"
                    @click="ack(w.id)"
                  >
                    确认知悉
                  </button>
                  <button
                    v-if="w.status !== 'resolved'"
                    class="vd-btn vd-btn-soft vd-btn-sm"
                    @click="resolve(w.id)"
                  >
                    标记消警
                  </button>
                  <span v-else class="num" style="font-size: 12px; color: var(--text-tertiary)">已闭环</span>
                </div>
              </td>
            </tr>
            <tr v-if="!warnings.length">
              <td colspan="5" class="vd-empty">当前筛选条件下暂无告警记录</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="warningTotal > warningSize" class="pager-bar">
        <button class="vd-btn vd-btn-secondary vd-btn-sm" :disabled="warningPage <= 1" @click="warningPage--; loadWarnings()">
          上一页
        </button>
        <span class="num">{{ warningPage }} / {{ Math.ceil(warningTotal / warningSize) }}</span>
        <button
          class="vd-btn vd-btn-secondary vd-btn-sm"
          :disabled="warningPage >= Math.ceil(warningTotal / warningSize)"
          @click="warningPage++; loadWarnings()"
        >
          下一页
        </button>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getLinkageLogs, getWarningList, acknowledgeWarning, resolveWarning } from '../api.js'
import UiIcon from './UiIcon.vue'
import { useToast } from '../composables/useToast.js'

const toast = useToast()
const tab = ref('linkage')
const logs = ref([])

const warnings = ref([])
const warningFilter = ref('')
const warningPage = ref(1)
const warningSize = 20
const warningTotal = ref(0)

const indMap = { Temperature: '温度', Humidity: '湿度', Luminance: '光照', SoilMoisture: '土壤湿度' }
const devMap = { Light: '补光灯', Motor: '环流风机', Pump: '滴灌水泵', Curtain: '电动遮阳帘' }

function formatTime(timeStr) {
  if (!timeStr) return '--'
  return String(timeStr).replace('T', ' ').substring(0, 19)
}

function humanizeCondition(raw) {
  if (!raw) return '--'
  try {
    const obj = typeof raw === 'string' ? JSON.parse(raw) : raw
    if (Array.isArray(obj.items)) {
      const joiner = obj.logic === 'OR' ? ' 或 ' : ' 且 '
      return obj.items.map(i => `${indMap[i.indicator] || i.indicator} ${i.operator} ${i.value}`).join(joiner)
    }
    return String(raw)
  } catch {
    return String(raw)
  }
}

function humanizeAction(raw) {
  if (!raw) return '--'
  try {
    const arr = typeof raw === 'string' ? JSON.parse(raw) : raw
    if (Array.isArray(arr)) {
      return arr.map(a => `${a.action ? '开启' : '关闭'}${devMap[a.device] || a.device}`).join('，')
    }
    return String(raw)
  } catch {
    return String(raw)
  }
}

function formatWarnDetail(raw) {
  if (!raw) return '指标超出阈值范围'
  try {
    const obj = typeof raw === 'string' ? JSON.parse(raw) : raw
    if (obj.message) return obj.message
    if (obj.indicator) {
      return `${indMap[obj.indicator] || obj.indicator} 实测值 ${obj.value ?? ''} 越界`
    }
    return typeof raw === 'string' ? raw : JSON.stringify(raw)
  } catch {
    return String(raw)
  }
}

function warnStatusCn(st) {
  if (st === 'resolved') return '已消警'
  if (st === 'acknowledged') return '已确认'
  return '待处置'
}

function warnBadgeClass(st) {
  if (st === 'resolved') return 'vd-badge-success'
  if (st === 'acknowledged') return 'vd-badge-info'
  return 'vd-badge-warn'
}

async function loadLinkageLogs() {
  try {
    const now = new Date()
    const start = new Date(now.getTime() - 7 * 24 * 3600 * 1000)
    const r = await getLinkageLogs({ startTime: start.toISOString(), endTime: now.toISOString() })
    logs.value = r?.data || []
  } catch {
    logs.value = []
  }
}

async function loadWarnings() {
  try {
    const res = await getWarningList({
      status: warningFilter.value || undefined,
      page: warningPage.value,
      size: warningSize
    })
    warnings.value = res?.data?.records || []
    warningTotal.value = res?.data?.total || 0
  } catch {
    warnings.value = []
  }
}

async function ack(id) {
  try {
    await acknowledgeWarning(id)
    toast.success('已确认告警')
    await loadWarnings()
  } catch (e) {
    toast.error(e.message)
  }
}

async function resolve(id) {
  try {
    await resolveWarning(id)
    toast.success('已完成消警闭环')
    await loadWarnings()
  } catch (e) {
    toast.error(e.message)
  }
}

onMounted(() => {
  loadLinkageLogs()
  loadWarnings()
})
</script>

<style scoped>
.gh-code {
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 12px;
  font-weight: 650;
}

.err-note {
  margin-top: 4px;
  font-size: 11.5px;
  color: var(--c-danger);
}

.row-btns {
  display: inline-flex;
  gap: 6px;
}

.pager-bar {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  font-size: 13px;
  color: var(--text-secondary);
}
</style>
