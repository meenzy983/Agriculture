<template>
  <div class="binding-page nx-enter">
    <h2 class="nx-title">🔗 设备绑定</h2>

    <div class="nx-panel panel">
      <div class="nx-hdr"><span>绑定新设备</span></div>
      <form @submit.prevent="bind" class="bind-form">
        <div class="form-row">
          <input v-model="form.deviceId" placeholder="设备ID" class="nx-input" required />
          <div class="gh-select">
            <span class="sel-label">大棚</span>
            <select v-model="form.greenhouseId" class="nx-input" required>
              <option value="">选择大棚</option>
              <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">{{ g.name }} ({{ g.greenhouseId }})</option>
            </select>
          </div>
          <select v-model="form.deviceType" class="nx-input"><option value="sensor">sensor</option><option value="actuator">actuator</option></select>
          <input v-model="form.name" placeholder="名称" class="nx-input flex-2" required />
        </div>
        <button class="nx-btn bind-btn">▶ 绑 定</button>
      </form>
    </div>

    <div class="nx-panel panel">
      <div class="nx-hdr"><span>已绑定设备</span><span class="count">{{ devices.length }} BOUND</span></div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>设备ID</th><th>大棚</th><th>类型</th><th>名称</th><th>绑定时间</th><th></th></tr></thead>
          <tbody>
            <tr v-for="d in devices" :key="d.deviceId">
              <td><code>{{ d.deviceId }}</code></td>
              <td>{{ d.greenhouseId }}</td>
              <td><span class="nx-tag">{{ d.deviceType }}</span></td>
              <td>{{ d.name }}</td>
              <td class="dim">{{ formatTime(d.createTime) }}</td>
              <td><button class="nx-btn-danger" @click="unbind(d.deviceId)">解绑</button></td>
            </tr>
            <tr v-if="!devices.length"><td colspan="6" class="nx-empty">暂无绑定设备</td></tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue';
import { getDeviceList, bindDevice, unbindDevice, fetchGreenhouses } from '../api.js';

const devices = ref([]);
const greenhouses = ref([]);
const form = ref({ deviceId: '', greenhouseId: '', deviceType: 'sensor', name: '' });

// 格式化时间
function formatTime(timeStr) {
  if (!timeStr) return '--';
  try {
    const date = new Date(timeStr);
    if (isNaN(date.getTime())) return timeStr;
    return date.toLocaleDateString('zh-CN', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit'
    });
  } catch {
    return timeStr;
  }
}

async function refreshDevices() {
  try {
    const res = await getDeviceList();
    devices.value = res?.data || [];
  } catch (e) {
    console.error('获取设备列表失败:', e);
    devices.value = [];
  }
}

async function refreshGreenhouses() {
  try {
    greenhouses.value = await fetchGreenhouses();
  } catch (e) {
    console.error('获取大棚列表失败:', e);
    greenhouses.value = [];
  }
}

async function bind() {
  if (!form.value.greenhouseId) {
    alert('请选择大棚');
    return;
  }

  try {
    await bindDevice(form.value.deviceId, form.value.greenhouseId, form.value.deviceType, form.value.name, '');
    form.value = { deviceId: '', greenhouseId: '', deviceType: 'sensor', name: '' };
    await refreshDevices();
  } catch (e) {
    alert('绑定失败: ' + e.message);
  }
}

async function unbind(id) {
  if (!confirm('确认解绑设备 ' + id + ' ?')) return;
  try {
    await unbindDevice(id);
    await refreshDevices();
  } catch (e) {
    alert('解绑失败: ' + e.message);
  }
}

onMounted(async () => {
  await Promise.all([refreshDevices(), refreshGreenhouses()]);
});
</script>

<style scoped>
.binding-page { max-width: 1200px; }
.panel { padding: var(--space-md) var(--space-lg) var(--space-lg); margin-bottom: var(--space-lg); }
.count { font-size: .6rem; color: var(--text-muted); }
.bind-form { display: flex; flex-direction: column; gap: 12px; }
.form-row { display: flex; gap: 10px; flex-wrap: wrap; }
.form-row .nx-input { flex: 1; min-width: 130px; }
.flex-2 { flex: 2 !important; }
.gh-select { display: flex; align-items: center; gap: 10px; flex: 1; min-width: 200px; }
.sel-label { font-family: var(--font-mono); font-size: .74rem; color: var(--text-dim); }
.gh-select select { width: 100%; }
.bind-btn { align-self: flex-start; }

.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; }
th { text-align: left; padding: 11px 14px; font-size: .66rem; color: var(--text-muted); font-family: var(--font-mono); letter-spacing: 1.5px; text-transform: uppercase; border-bottom: 1px solid var(--border-strong); }
td { padding: 12px 14px; font-size: .85rem; border-bottom: 1px solid var(--border); }
tbody tr { transition: background .15s; }
tbody tr:hover { background: rgba(34,224,255,.03); }
td.dim { color: var(--text-muted); font-family: var(--font-mono); font-size: .78rem; }
code { background: var(--bg-input); padding: 3px 9px; border-radius: 5px; font-size: .78rem; font-family: var(--font-mono); color: var(--cyan); border: 1px solid var(--border); }
</style>