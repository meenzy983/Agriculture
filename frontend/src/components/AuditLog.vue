<template>
  <div class="audit-page nx-enter">
    <h2 class="nx-title">📋 审计日志</h2>
    <div class="nx-panel filters">
      <div class="nx-scanline"></div>
      <div class="filter-row">
        <select v-model="filters.type" @change="load" class="nx-input sel">
          <option value="">全部类型</option>
          <option value="LOGIN">登录</option>
          <option value="DEVICE_CONTROL">设备控制</option>
          <option value="RULE_CHANGE">规则变更</option>
          <option value="FACE_AUTH">人脸认证</option>
        </select>
        <input v-if="isAdmin" v-model="filters.username" placeholder="用户名" class="nx-input" @keyup.enter="load" />
        <input v-model="filters.startTime" type="datetime-local" class="nx-input" />
        <input v-model="filters.endTime" type="datetime-local" class="nx-input" />
        <button class="nx-btn" @click="load">查询</button>
      </div>
    </div>
    <div class="nx-panel table-wrap">
      <div class="nx-scanline"></div>
      <table class="nx-table">
        <thead>
          <tr><th>时间</th><th>类型</th><th>用户</th><th>IP</th><th>详情</th><th>结果</th></tr>
        </thead>
        <tbody>
          <tr v-for="log in logs" :key="log.id">
            <td class="mono">{{ formatTime(log.createTime) }}</td>
            <td><span :class="['tag', tagClass(log.type)]">{{ log.type }}</span></td>
            <td>{{ log.username }}</td>
            <td class="mono">{{ log.ip }}</td>
            <td class="detail">{{ log.detail }}</td>
            <td :class="log.result === 'SUCCESS' ? 'ok' : 'err'">{{ log.result }}</td>
          </tr>
          <tr v-if="!logs.length"><td colspan="6" class="nx-empty">暂无审计日志</td></tr>
        </tbody>
      </table>
      <div class="pager" v-if="total > size">
        <button class="nx-btn sm" :disabled="page<=1" @click="page--;load()">上一页</button>
        <span class="mono">{{ page }} / {{ totalPages }}</span>
        <button class="nx-btn sm" :disabled="page>=totalPages" @click="page++;load()">下一页</button>
      </div>
    </div>
  </div>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue';
import { getAuditLogs } from '../api.js';

const isAdmin = computed(() => localStorage.getItem('role') === 'admin');
const filters = ref({ type: '', username: '', startTime: '', endTime: '' });
const logs = ref([]);
const page = ref(1);
const size = 20;
const total = ref(0);
const totalPages = computed(() => Math.ceil(total.value / size));

function formatTime(t) { if (!t) return '--'; return t.replace('T', ' ').substring(0, 19); }
function tagClass(type) {
  const m = { LOGIN: 'tag-blue', DEVICE_CONTROL: 'tag-green', RULE_CHANGE: 'tag-yellow', FACE_AUTH: 'tag-purple' };
  return m[type] || '';
}

async function load() {
  try {
    const params = { page: page.value, size };
    if (filters.value.type) params.type = filters.value.type;
    if (filters.value.username) params.username = filters.value.username;
    if (filters.value.startTime) params.startTime = filters.value.startTime + ':00';
    if (filters.value.endTime) params.endTime = filters.value.endTime + ':00';
    const res = await getAuditLogs(params);
    if (res?.data) {
      logs.value = res.data.records || [];
      total.value = res.data.total || 0;
    }
  } catch {}
}

onMounted(load);
</script>
<style scoped>
.audit-page { max-width: 1200px; }
.filters { padding: var(--space-lg); margin-bottom: var(--space-md); }
.filter-row { display: flex; gap: var(--space-sm); flex-wrap: wrap; align-items: center; }
.sel { width: auto; padding: 8px 14px; }
.table-wrap { padding: var(--space-lg); overflow-x: auto; }
.nx-table { width: 100%; border-collapse: collapse; font-size: .82rem; }
.nx-table th { text-align: left; padding: 10px 12px; color: var(--text-muted); font-family: var(--font-mono); font-size: .7rem; text-transform: uppercase; letter-spacing: 1px; border-bottom: 1px solid var(--border); }
.nx-table td { padding: 10px 12px; border-bottom: 1px solid rgba(255,255,255,.04); color: var(--text-dim); }
.nx-table tr:hover td { background: rgba(34,224,255,.03); }
.mono { font-family: var(--font-mono); font-size: .76rem; }
.detail { max-width: 260px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tag { display: inline-block; padding: 2px 10px; border-radius: 4px; font-size: .7rem; font-family: var(--font-mono); }
.tag-blue { background: rgba(34,224,255,.12); color: var(--cyan); }
.tag-green { background: rgba(43,255,170,.12); color: var(--green); }
.tag-yellow { background: rgba(255,216,77,.12); color: var(--yellow); }
.tag-purple { background: rgba(180,130,255,.12); color: #b482ff; }
.ok { color: var(--green); }
.err { color: var(--red); }
.pager { display: flex; align-items: center; gap: 12px; justify-content: center; margin-top: 16px; }
.sm { padding: 6px 14px; font-size: .76rem; }
</style>
