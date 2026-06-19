<template>
  <div class="admin-page nx-enter">
    <h2 class="nx-title">👥 用户管理</h2>
    <div v-if="!isAdmin" class="nx-panel" style="padding:40px;text-align:center">
      <div class="nx-scanline"></div>
      <p style="color:var(--red);font-family:var(--font-mono)">⛔ 需要管理员权限</p>
    </div>
    <template v-else>
      <div class="nx-panel filters">
        <div class="nx-scanline"></div>
        <div class="filter-row">
          <input v-model="searchUser" placeholder="搜索用户名" class="nx-input" @keyup.enter="load" />
          <select v-model="filterRole" class="nx-input sel" @change="load">
            <option value="">全部角色</option>
            <option value="admin">管理员</option>
            <option value="user">普通用户</option>
          </select>
          <button class="nx-btn" @click="load">查询</button>
        </div>
      </div>
      <div class="nx-panel table-wrap">
        <div class="nx-scanline"></div>
        <table class="nx-table">
          <thead><tr><th>ID</th><th>用户名</th><th>邮箱</th><th>昵称</th><th>角色</th><th>状态</th><th>注册时间</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="u in users" :key="u.id">
              <td class="mono">{{ u.id }}</td>
              <td>{{ u.username }}</td>
              <td class="mono">{{ u.email }}</td>
              <td>{{ u.nickname || '--' }}</td>
              <td>
                <select :value="u.role" @change="changeRole(u.id, $event)" class="nx-input sel sm-sel" :disabled="u.id === currentUserId">
                  <option value="admin">管理员</option>
                  <option value="user">普通用户</option>
                </select>
              </td>
              <td>
                <span :class="['status-dot', u.isActive ? 'on' : 'off']"></span>
                {{ u.isActive ? '启用' : '禁用' }}
                <span v-if="u.scheduledTime" class="schedule-hint mono">→ {{ formatTime(u.scheduledTime) }}</span>
              </td>
              <td class="mono">{{ formatTime(u.createTime) }}</td>
              <td class="action-cell">
                <button
                  v-if="u.id !== currentUserId"
                  class="nx-btn sm"
                  :class="u.isActive ? 'warn' : 'ok'"
                  @click="showSchedule(u)"
                >{{ u.isActive ? '禁用' : '启用' }}</button>
                <span v-else class="self-tag mono">自己</span>
                <button v-if="u.id !== currentUserId" class="nx-btn sm danger" @click="deleteUser(u)">删除</button>
              </td>
            </tr>
            <tr v-if="!users.length"><td colspan="8" class="nx-empty">暂无用户数据</td></tr>
          </tbody>
        </table>
        <div class="pager" v-if="total > size">
          <button class="nx-btn sm" :disabled="page<=1" @click="page--;load()">上一页</button>
          <span class="mono">{{ page }} / {{ totalPages }}</span>
          <button class="nx-btn sm" :disabled="page>=totalPages" @click="page++;load()">下一页</button>
        </div>
      </div>
    </template>

    <!-- 定时操作弹窗 -->
    <div v-if="scheduleModal.show" class="modal-overlay" @click.self="scheduleModal.show = false">
      <div class="modal nx-panel">
        <div class="nx-scanline"></div>
        <h3>定时{{ scheduleModal.user.isActive ? '禁用' : '启用' }}用户</h3>
        <p class="modal-desc">用户 <b>{{ scheduleModal.user.username }}</b> 当前<b>{{ scheduleModal.user.isActive ? '启用' : '禁用' }}</b></p>
        <div class="field">
          <label>操作方式</label>
          <div class="radio-row">
            <label><input type="radio" v-model="scheduleMode" value="now" /> 立即{{ scheduleModal.user.isActive ? '禁用' : '启用' }}</label>
            <label><input type="radio" v-model="scheduleMode" value="schedule" /> 定时执行</label>
          </div>
        </div>
        <div v-if="scheduleMode === 'schedule'" class="field">
          <label>执行时间</label>
          <input v-model="scheduleTime" type="datetime-local" class="nx-input" />
        </div>
        <div class="modal-btns">
          <button class="nx-btn" @click="confirmSchedule">确认</button>
          <button class="nx-btn" style="border-color:var(--border-strong);color:var(--text-dim)" @click="scheduleModal.show = false">取消</button>
        </div>
      </div>
    </div>
  </div>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue';
import { getAdminUsers, updateAdminRole, updateAdminStatus, deleteAdminUser } from '../api.js';

const currentUserId = computed(() => localStorage.getItem('userId'));
const isAdmin = computed(() => localStorage.getItem('role') === 'admin');
const searchUser = ref('');
const filterRole = ref('');
const users = ref([]);
const page = ref(1);
const size = 20;
const total = ref(0);
const totalPages = computed(() => Math.ceil(total.value / size));

// 定时弹窗
const scheduleModal = ref({ show: false, user: {} });
const scheduleMode = ref('now');
const scheduleTime = ref('');

function formatTime(t) { if (!t) return '--'; return t.replace('T', ' ').substring(0, 19); }

async function load() {
  if (!isAdmin.value) return;
  try {
    const params = { page: page.value, size };
    if (searchUser.value) params.username = searchUser.value;
    if (filterRole.value) params.role = filterRole.value;
    const res = await getAdminUsers(params);
    if (res?.data) { users.value = res.data.records || []; total.value = res.data.total || 0; }
  } catch {}
}

async function changeRole(id, e) {
  try { await updateAdminRole(id, e.target.value); load(); } catch {}
}

function showSchedule(u) {
  scheduleModal.value = { show: true, user: u };
  scheduleMode.value = 'now';
  scheduleTime.value = '';
}

async function confirmSchedule() {
  const u = scheduleModal.value.user;
  const newStatus = u.isActive ? 0 : 1;
  const body = { isActive: newStatus };
  if (scheduleMode.value === 'schedule' && scheduleTime.value) {
    body.scheduledTime = scheduleTime.value;
  }
  try { await updateAdminStatus(u.id, body); scheduleModal.value.show = false; load(); } catch {}
}

async function toggleStatus(u) { showSchedule(u); }

async function deleteUser(u) {
  if (!confirm(`确定删除用户 ${u.username}？`)) return;
  try { await deleteAdminUser(u.id); load(); } catch {}
}

onMounted(load);
</script>
<style scoped>
.admin-page { max-width: 1200px; }
.filters { padding: var(--space-lg); margin-bottom: var(--space-md); }
.filter-row { display: flex; gap: var(--space-sm); flex-wrap: wrap; align-items: center; }
.sel { width: auto; padding: 8px 14px; }
.sm-sel { padding: 4px 8px; font-size: .76rem; }
.sm-sel:disabled { opacity: .5; cursor: not-allowed; }
.table-wrap { padding: var(--space-lg); overflow-x: auto; }
.nx-table { width: 100%; border-collapse: collapse; font-size: .82rem; }
.nx-table th { text-align: left; padding: 10px 12px; color: var(--text-muted); font-family: var(--font-mono); font-size: .7rem; text-transform: uppercase; letter-spacing: 1px; border-bottom: 1px solid var(--border); }
.nx-table td { padding: 10px 12px; border-bottom: 1px solid rgba(255,255,255,.04); color: var(--text-dim); }
.nx-table tr:hover td { background: rgba(34,224,255,.03); }
.mono { font-family: var(--font-mono); font-size: .76rem; }
.action-cell { display: flex; gap: 6px; align-items: center; flex-wrap: wrap; }
.self-tag { color: var(--text-muted); font-size: .72rem; padding: 4px 8px; border: 1px solid var(--border); border-radius: 4px; }
.schedule-hint { color: var(--orange); font-size: .68rem; }
.status-dot { display: inline-block; width: 8px; height: 8px; border-radius: 50%; margin-right: 6px; }
.status-dot.on { background: var(--green); box-shadow: 0 0 6px var(--green); }
.status-dot.off { background: var(--red); box-shadow: 0 0 6px var(--red); }
.sm { padding: 4px 12px; font-size: .72rem; margin-right: 4px; }
.warn { border-color: var(--orange); color: var(--orange); }
.ok { border-color: var(--green); color: var(--green); }
.danger { border-color: var(--red); color: var(--red); }
.pager { display: flex; align-items: center; gap: 12px; justify-content: center; margin-top: 16px; }
/* 弹窗 */
.modal-overlay { position: fixed; inset: 0; background: rgba(2,5,14,.8); backdrop-filter: blur(4px); display: flex; align-items: center; justify-content: center; z-index: 1000; }
.modal { padding: 30px; min-width: 380px; max-width: 440px; }
.modal h3 { font-family: var(--font-mono); color: var(--cyan); margin-bottom: 8px; font-size: 1rem; }
.modal-desc { color: var(--text-dim); font-size: .82rem; margin-bottom: 18px; }
.modal-desc b { color: var(--text); }
.field { margin-bottom: 14px; }
.field label { display: block; font-size: .7rem; color: var(--text-muted); font-family: var(--font-mono); margin-bottom: 8px; }
.radio-row { display: flex; gap: 18px; flex-wrap: wrap; }
.radio-row label { font-size: .85rem; color: var(--text-dim); cursor: pointer; display: flex; align-items: center; gap: 6px; }
.radio-row input[type="radio"] { accent-color: var(--cyan); }
.modal-btns { display: flex; gap: 10px; margin-top: 20px; }
</style>
