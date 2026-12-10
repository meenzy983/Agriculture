<template>
  <div class="vd-page">
    <section class="vd-card vd-card-pad">
      <div class="vd-toolbar">
        <div class="vd-toolbar-group">
          <select v-model="filters.type" class="vd-select" @change="page = 1; load()">
            <option value="">全部审计事件类型</option>
            <option value="LOGIN">账号登录鉴权</option>
            <option value="DEVICE_CONTROL">现场设备控制</option>
            <option value="RULE_CHANGE">策略与阈值变更</option>
            <option value="FACE_AUTH">人脸生物认证</option>
          </select>

          <input
            v-if="isAdmin"
            v-model="filters.username"
            class="vd-input"
            placeholder="按操作员用户名筛选"
            @keyup.enter="page = 1; load()"
          />

          <input v-model="filters.startTime" type="datetime-local" class="vd-input mono" />
          <input v-model="filters.endTime" type="datetime-local" class="vd-input mono" />
        </div>

        <div class="vd-toolbar-group">
          <button class="vd-btn vd-btn-secondary" @click="resetFilters">重置</button>
          <button class="vd-btn vd-btn-primary" @click="page = 1; load()">查询审计记录</button>
        </div>
      </div>
    </section>

    <section class="vd-card vd-card-pad">
      <div class="vd-table-wrap">
        <table class="vd-table">
          <thead>
            <tr>
              <th>发生时间</th>
              <th>事件分类</th>
              <th>操作账户</th>
              <th>来源 IP</th>
              <th>操作明细</th>
              <th>执行结果</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="log in logs" :key="log.id">
              <td class="num" style="color: var(--text-secondary)">{{ formatTime(log.createTime) }}</td>
              <td>
                <span class="vd-badge" :class="badgeClass(log.type)">
                  {{ typeLabel(log.type) }}
                </span>
              </td>
              <td style="font-weight: 600">{{ log.username || '--' }}</td>
              <td class="mono" style="color: var(--text-tertiary)">{{ log.ip || '--' }}</td>
              <td class="detail-cell" :title="log.detail">{{ log.detail || '--' }}</td>
              <td>
                <span
                  class="vd-badge"
                  :class="log.result === 'SUCCESS' ? 'vd-badge-success' : 'vd-badge-danger'"
                >
                  {{ log.result === 'SUCCESS' ? '成功' : log.result }}
                </span>
              </td>
            </tr>
            <tr v-if="!logs.length">
              <td colspan="6" class="vd-empty">未检索到符合条件的安全审计留痕</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="total > size" class="pager-bar">
        <button class="vd-btn vd-btn-secondary vd-btn-sm" :disabled="page <= 1" @click="page--; load()">
          上一页
        </button>
        <span class="num">{{ page }} / {{ totalPages }}（共 {{ total }} 条）</span>
        <button class="vd-btn vd-btn-secondary vd-btn-sm" :disabled="page >= totalPages" @click="page++; load()">
          下一页
        </button>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getAuditLogs } from '../api.js'

const isAdmin = computed(() => localStorage.getItem('role') === 'admin')
const filters = ref({ type: '', username: '', startTime: '', endTime: '' })
const logs = ref([])
const page = ref(1)
const size = 20
const total = ref(0)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

function formatTime(t) {
  if (!t) return '--'
  return String(t).replace('T', ' ').substring(0, 19)
}

function typeLabel(t) {
  return ({
    LOGIN: '账号鉴权',
    DEVICE_CONTROL: '设备控制',
    RULE_CHANGE: '策略变更',
    FACE_AUTH: '人脸识别'
  }[t] || t)
}

function badgeClass(t) {
  return ({
    LOGIN: 'vd-badge-info',
    DEVICE_CONTROL: 'vd-badge-success',
    RULE_CHANGE: 'vd-badge-warn',
    FACE_AUTH: 'vd-badge-neutral'
  }[t] || 'vd-badge-neutral')
}

function resetFilters() {
  filters.value = { type: '', username: '', startTime: '', endTime: '' }
  page.value = 1
  load()
}

async function load() {
  try {
    const params = { page: page.value, size }
    if (filters.value.type) params.type = filters.value.type
    if (filters.value.username) params.username = filters.value.username.trim()
    if (filters.value.startTime) params.startTime = filters.value.startTime + ':00'
    if (filters.value.endTime) params.endTime = filters.value.endTime + ':00'
    const res = await getAuditLogs(params)
    if (res?.data) {
      logs.value = res.data.records || []
      total.value = res.data.total || 0
    }
  } catch {}
}

onMounted(load)
</script>

<style scoped>
.detail-cell {
  max-width: 340px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--text-secondary);
}

.pager-bar {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  font-size: 12.5px;
  color: var(--text-secondary);
}
</style>
