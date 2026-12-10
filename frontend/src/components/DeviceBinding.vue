<template>
  <div class="vd-page">
    <!-- New Device Binding Form Card -->
    <section class="vd-card vd-card-pad">
      <div class="vd-card-header">
        <div>
          <div class="vd-card-title">
            <UiIcon name="link" :size="17" />
            <span>绑定新采集节点或执行网关</span>
          </div>
          <div class="vd-card-sub">将 MQTT 物理设备标识映射至所属温室舱室，支持自动入库与联动控制</div>
        </div>
      </div>

      <form @submit.prevent="bind" class="bind-grid">
        <div class="vd-field">
          <label class="vd-label">物理设备 ID</label>
          <input
            v-model="form.deviceId"
            class="vd-input mono"
            placeholder="如 device 或 sensor_02"
            required
          />
        </div>

        <div class="vd-field">
          <label class="vd-label">所属温室舱室</label>
          <select v-model="form.greenhouseId" class="vd-select" required>
            <option value="" disabled>请选择目标温室</option>
            <option v-for="g in greenhouses" :key="g.greenhouseId" :value="g.greenhouseId">
              {{ g.name }} ({{ g.greenhouseId }})
            </option>
          </select>
        </div>

        <div class="vd-field">
          <label class="vd-label">节点类型</label>
          <select v-model="form.deviceType" class="vd-select">
            <option value="sensor">传感器网关 (sensor)</option>
            <option value="actuator">执行控制器 (actuator)</option>
          </select>
        </div>

        <div class="vd-field">
          <label class="vd-label">设备显示名称</label>
          <input
            v-model="form.name"
            class="vd-input"
            placeholder="如 1号棚综合微气候站"
            required
          />
        </div>

        <div class="bind-submit">
          <button type="submit" class="vd-btn vd-btn-primary">
            <UiIcon name="plus" :size="15" />
            <span>确认绑定</span>
          </button>
        </div>
      </form>
    </section>

    <!-- Bound Devices Table -->
    <section class="vd-card vd-card-pad">
      <div class="vd-card-header">
        <div class="vd-card-title">
          <span>已绑定拓扑清单</span>
          <span class="vd-badge vd-badge-neutral num">{{ devices.length }} 台设备</span>
        </div>
        <button class="vd-btn vd-btn-ghost vd-btn-sm" @click="refreshDevices">
          <UiIcon name="refresh" :size="14" />
          <span>刷新列表</span>
        </button>
      </div>

      <div class="vd-table-wrap">
        <table class="vd-table">
          <thead>
            <tr>
              <th>设备唯一标识</th>
              <th>归属温室</th>
              <th>节点类型</th>
              <th>显示名称</th>
              <th>绑定日期</th>
              <th style="text-align: right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="d in devices" :key="d.deviceId">
              <td><code class="id-chip mono">{{ d.deviceId }}</code></td>
              <td class="mono">{{ d.greenhouseId }}</td>
              <td>
                <span
                  class="vd-badge"
                  :class="d.deviceType === 'actuator' ? 'vd-badge-info' : 'vd-badge-success'"
                >
                  {{ d.deviceType === 'actuator' ? '执行节点' : '传感节点' }}
                </span>
              </td>
              <td style="font-weight: 600">{{ d.name }}</td>
              <td class="num" style="color: var(--text-tertiary)">{{ formatTime(d.createTime) }}</td>
              <td style="text-align: right">
                <button class="vd-btn vd-btn-danger vd-btn-sm" @click="confirmUnbind = d">
                  解绑
                </button>
              </td>
            </tr>
            <tr v-if="!devices.length">
              <td colspan="6" class="vd-empty">当前暂无已绑定的物理设备节点</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- Unbind Confirmation Modal -->
    <div v-if="confirmUnbind" class="vd-modal-backdrop" @click.self="confirmUnbind = null">
      <div class="vd-modal">
        <h3 class="vd-modal-title">确认解除设备绑定？</h3>
        <p class="vd-modal-desc">
          解绑设备 <code class="mono">{{ confirmUnbind.deviceId }}</code>（{{ confirmUnbind.name }}）后，该节点上报的报文将不再关联至温室 <code class="mono">{{ confirmUnbind.greenhouseId }}</code>。
        </p>
        <div style="display: flex; justify-content: flex-end; gap: 10px">
          <button class="vd-btn vd-btn-secondary" @click="confirmUnbind = null">取消</button>
          <button class="vd-btn vd-btn-danger" @click="executeUnbind">确认解绑</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getDeviceList, bindDevice, unbindDevice, fetchGreenhouses } from '../api.js'
import UiIcon from './UiIcon.vue'
import { useToast } from '../composables/useToast.js'

const toast = useToast()
const devices = ref([])
const greenhouses = ref([])
const confirmUnbind = ref(null)
const form = ref({ deviceId: '', greenhouseId: '', deviceType: 'sensor', name: '' })

function formatTime(timeStr) {
  if (!timeStr) return '--'
  return String(timeStr).replace('T', ' ').substring(0, 16)
}

async function refreshDevices() {
  try {
    const res = await getDeviceList()
    devices.value = res?.data || []
  } catch {
    devices.value = []
  }
}

async function refreshGreenhouses() {
  try {
    greenhouses.value = await fetchGreenhouses()
    if (greenhouses.value.length && !form.value.greenhouseId) {
      form.value.greenhouseId = greenhouses.value[0].greenhouseId
    }
  } catch {
    greenhouses.value = []
  }
}

async function bind() {
  if (!form.value.greenhouseId) {
    toast.info('请选择目标温室舱室')
    return
  }
  try {
    await bindDevice(
      form.value.deviceId.trim(),
      form.value.greenhouseId,
      form.value.deviceType,
      form.value.name.trim(),
      ''
    )
    toast.success(`设备「${form.value.name}」绑定成功`)
    form.value.deviceId = ''
    form.value.name = ''
    await refreshDevices()
  } catch (e) {
    toast.error('绑定失败：' + e.message)
  }
}

async function executeUnbind() {
  if (!confirmUnbind.value) return
  const target = confirmUnbind.value
  try {
    await unbindDevice(target.deviceId)
    toast.success(`已解除设备 ${target.deviceId} 绑定`)
    confirmUnbind.value = null
    await refreshDevices()
  } catch (e) {
    toast.error('解绑失败：' + e.message)
  }
}

onMounted(() => {
  Promise.all([refreshDevices(), refreshGreenhouses()])
})
</script>

<style scoped>
.bind-grid {
  display: grid;
  grid-template-columns: 1fr 1.1fr 1fr 1.3fr auto;
  gap: 12px;
  align-items: end;
}

.id-chip {
  padding: 3px 8px;
  border-radius: 6px;
  background: var(--bg-subtle);
  border: 1px solid var(--border-subtle);
  font-size: 12.5px;
  color: var(--accent);
}

@media (max-width: 1020px) {
  .bind-grid {
    grid-template-columns: 1fr 1fr;
  }
  .bind-submit {
    grid-column: 1 / -1;
  }
}

@media (max-width: 600px) {
  .bind-grid {
    grid-template-columns: 1fr;
  }
}
</style>
