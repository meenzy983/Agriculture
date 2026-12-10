<template>
  <div class="vd-page">
    <section v-if="!isAdmin" class="vd-card vd-empty">
      <UiIcon name="shield" :size="30" />
      <span>当前账户无系统管理员权限，无法访问成员管控台</span>
    </section>

    <template v-else>
      <section class="vd-card vd-card-pad">
        <div class="vd-toolbar">
          <div class="vd-toolbar-group">
            <input
              v-model="searchUser"
              class="vd-input"
              placeholder="搜索用户名关键词"
              @keyup.enter="page = 1; load()"
            />
            <select v-model="filterRole" class="vd-select" @change="page = 1; load()">
              <option value="">全部权限角色</option>
              <option value="admin">系统管理员 (admin)</option>
              <option value="user">温室环控员 (user)</option>
            </select>
          </div>
          <button class="vd-btn vd-btn-primary" @click="page = 1; load()">检索成员</button>
        </div>
      </section>

      <section class="vd-card vd-card-pad">
        <div class="vd-table-wrap">
          <table class="vd-table">
            <thead>
              <tr>
                <th>UID</th>
                <th>用户名</th>
                <th>昵称</th>
                <th>电子邮箱</th>
                <th>权限角色</th>
                <th>账号状态</th>
                <th>注册时间</th>
                <th style="text-align: right">管控操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="u in users" :key="u.id">
                <td class="mono" style="color: var(--text-tertiary)">#{{ u.id }}</td>
                <td style="font-weight: 650">{{ u.username }}</td>
                <td>{{ u.nickname || '--' }}</td>
                <td class="mono" style="font-size: 12.5px">{{ u.email }}</td>
                <td>
                  <select
                    :value="u.role"
                    class="vd-select role-sel"
                    :disabled="String(u.id) === String(currentUserId)"
                    @change="changeRole(u.id, $event)"
                  >
                    <option value="admin">系统管理员</option>
                    <option value="user">温室环控员</option>
                  </select>
                </td>
                <td>
                  <span class="vd-badge" :class="u.isActive ? 'vd-badge-success' : 'vd-badge-danger'">
                    <span class="vd-dot" :class="u.isActive ? 'vd-dot-online' : 'vd-dot-danger'"></span>
                    {{ u.isActive ? '正常启用' : '已停用' }}
                  </span>
                  <div v-if="u.scheduledTime" class="sched-note mono">
                    计划于 {{ formatTime(u.scheduledTime) }} 变更
                  </div>
                </td>
                <td class="num" style="color: var(--text-tertiary)">{{ formatTime(u.createTime) }}</td>
                <td style="text-align: right">
                  <template v-if="String(u.id) !== String(currentUserId)">
                    <div class="row-actions">
                      <button class="vd-btn vd-btn-secondary vd-btn-sm" @click="showSchedule(u)">
                        {{ u.isActive ? '停用账号' : '恢复启用' }}
                      </button>
                      <button class="vd-btn vd-btn-danger vd-btn-sm" @click="confirmDelete = u">
                        移除
                      </button>
                    </div>
                  </template>
                  <span v-else class="vd-badge vd-badge-neutral">当前登录账号</span>
                </td>
              </tr>
              <tr v-if="!users.length">
                <td colspan="8" class="vd-empty">暂无符合条件的用户记录</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div v-if="total > size" class="pager-bar">
          <button class="vd-btn vd-btn-secondary vd-btn-sm" :disabled="page <= 1" @click="page--; load()">
            上一页
          </button>
          <span class="num">{{ page }} / {{ totalPages }}</span>
          <button class="vd-btn vd-btn-secondary vd-btn-sm" :disabled="page >= totalPages" @click="page++; load()">
            下一页
          </button>
        </div>
      </section>
    </template>

    <!-- Enable / Disable Schedule Modal -->
    <div v-if="scheduleModal.show" class="vd-modal-backdrop" @click.self="scheduleModal.show = false">
      <div class="vd-modal">
        <h3 class="vd-modal-title">
          {{ scheduleModal.user.isActive ? '停用' : '启用' }}成员「{{ scheduleModal.user.username }}」
        </h3>
        <p class="vd-modal-desc">支持即时生效或在指定日期时间由后台定时任务自动执行</p>

        <div class="vd-segmented" style="width: 100%; display: grid; grid-template-columns: 1fr 1fr; margin-bottom: 14px">
          <button type="button" :class="{ active: scheduleMode === 'now' }" @click="scheduleMode = 'now'">
            立即生效
          </button>
          <button type="button" :class="{ active: scheduleMode === 'schedule' }" @click="scheduleMode = 'schedule'">
            计划时间生效
          </button>
        </div>

        <div v-if="scheduleMode === 'schedule'" class="vd-field" style="margin-bottom: 18px">
          <label class="vd-label">计划执行时间</label>
          <input v-model="scheduleTime" type="datetime-local" class="vd-input mono" />
        </div>

        <div style="display: flex; justify-content: flex-end; gap: 10px">
          <button class="vd-btn vd-btn-secondary" @click="scheduleModal.show = false">取消</button>
          <button class="vd-btn vd-btn-primary" @click="confirmSchedule">确认执行</button>
        </div>
      </div>
    </div>

    <!-- Delete User Modal -->
    <div v-if="confirmDelete" class="vd-modal-backdrop" @click.self="confirmDelete = null">
      <div class="vd-modal">
        <h3 class="vd-modal-title">确认移除用户？</h3>
        <p class="vd-modal-desc">即将永久删除账号 <b>{{ confirmDelete.username }}</b>，该操作不可恢复。</p>
        <div style="display: flex; justify-content: flex-end; gap: 10px">
          <button class="vd-btn vd-btn-secondary" @click="confirmDelete = null">取消</button>
          <button class="vd-btn vd-btn-danger" @click="executeDeleteUser">确认删除</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getAdminUsers, updateAdminRole, updateAdminStatus, deleteAdminUser } from '../api.js'
import UiIcon from './UiIcon.vue'
import { useToast } from '../composables/useToast.js'

const toast = useToast()
const currentUserId = computed(() => localStorage.getItem('userId'))
const isAdmin = computed(() => localStorage.getItem('role') === 'admin')

const searchUser = ref('')
const filterRole = ref('')
const users = ref([])
const page = ref(1)
const size = 20
const total = ref(0)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

const scheduleModal = ref({ show: false, user: {} })
const scheduleMode = ref('now')
const scheduleTime = ref('')
const confirmDelete = ref(null)

function formatTime(t) {
  if (!t) return '--'
  return String(t).replace('T', ' ').substring(0, 19)
}

async function load() {
  if (!isAdmin.value) return
  try {
    const params = { page: page.value, size }
    if (searchUser.value.trim()) params.username = searchUser.value.trim()
    if (filterRole.value) params.role = filterRole.value
    const res = await getAdminUsers(params)
    if (res?.data) {
      users.value = res.data.records || []
      total.value = res.data.total || 0
    }
  } catch {}
}

async function changeRole(id, e) {
  try {
    await updateAdminRole(id, e.target.value)
    toast.success('成员角色已更新')
    await load()
  } catch (err) {
    toast.error(err.message)
    await load()
  }
}

function showSchedule(u) {
  scheduleModal.value = { show: true, user: u }
  scheduleMode.value = 'now'
  scheduleTime.value = ''
}

async function confirmSchedule() {
  const u = scheduleModal.value.user
  const body = { isActive: u.isActive ? 0 : 1 }
  if (scheduleMode.value === 'schedule' && scheduleTime.value) {
    body.scheduledTime = scheduleTime.value
  }
  try {
    await updateAdminStatus(u.id, body)
    toast.success('账号状态策略已更新')
    scheduleModal.value.show = false
    await load()
  } catch (err) {
    toast.error(err.message)
  }
}

async function executeDeleteUser() {
  if (!confirmDelete.value) return
  try {
    await deleteAdminUser(confirmDelete.value.id)
    toast.info(`已删除用户 ${confirmDelete.value.username}`)
    confirmDelete.value = null
    await load()
  } catch (err) {
    toast.error(err.message)
  }
}

onMounted(load)
</script>

<style scoped>
.role-sel {
  height: 30px;
  font-size: 12.5px;
  padding: 0 24px 0 9px;
}

.sched-note {
  font-size: 11px;
  color: var(--c-warn);
  margin-top: 3px;
}

.row-actions {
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
}
</style>
