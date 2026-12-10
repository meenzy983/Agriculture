<template>
  <aside class="sidebar-rail">
    <div class="brand-header">
      <div class="brand-emblem">
        <UiIcon name="leaf" :size="19" :strokeWidth="2.1" />
      </div>
      <div class="brand-meta">
        <span class="brand-title">VERDANT</span>
        <span class="brand-caption">智慧温室精密环控</span>
      </div>
    </div>

    <nav class="nav-scroll">
      <div v-for="group in navGroups" :key="group.title" class="nav-group">
        <div class="group-title">{{ group.title }}</div>
        <router-link
          v-for="item in group.items"
          :key="item.path"
          :to="item.path"
          class="nav-link"
        >
          <UiIcon :name="item.icon" :size="17" />
          <span class="nav-label">{{ item.label }}</span>
        </router-link>
      </div>
    </nav>

    <div class="sidebar-footer">
      <div class="clock-bar">
        <span class="clock-label">LOCAL TIME</span>
        <span class="clock-time num">{{ clock }}</span>
      </div>

      <div class="account-card">
        <router-link to="/profile" class="account-main" title="前往账户与安防设置">
          <div class="account-avatar">{{ avatarInitial }}</div>
          <div class="account-text">
            <span class="account-name">{{ username }}</span>
            <span class="account-role">{{ role === 'admin' ? '系统管理员' : '温室环控员' }}</span>
          </div>
        </router-link>
        <button class="logout-btn" @click="logout" title="退出登录">
          <UiIcon name="logout" :size="16" />
        </button>
      </div>
    </div>
  </aside>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import UiIcon from './UiIcon.vue'

const router = useRouter()
const username = ref('用户')
const role = ref('user')
const clock = ref('')
let clockTimer = null
let removeAfterEach = null

function syncUser() {
  username.value = localStorage.getItem('username') || '用户'
  role.value = localStorage.getItem('role') || 'user'
}

const avatarInitial = computed(() => (username.value.charAt(0) || 'U').toUpperCase())

const navGroups = computed(() => {
  const sysItems = [
    { path: '/profile', icon: 'user', label: '账户与安防' }
  ]
  if (role.value === 'admin') {
    sysItems.unshift({ path: '/admin/users', icon: 'users', label: '成员与权限' })
  }

  return [
    {
      title: '态势与感知',
      items: [
        { path: '/home', icon: 'home', label: '态势总览' },
        { path: '/dashboard', icon: 'activity', label: '环境看板' },
        { path: '/overview', icon: 'greenhouse', label: '温室矩阵' },
        { path: '/camera', icon: 'camera', label: '视频巡检' }
      ]
    },
    {
      title: '控制与自动化',
      items: [
        { path: '/device-control', icon: 'sliders', label: '现场控制' },
        { path: '/strategy', icon: 'workflow', label: '策略与阈值' },
        { path: '/linkage-log', icon: 'history', label: '运行与告警' },
        { path: '/device-binding', icon: 'link', label: '设备拓扑' }
      ]
    },
    {
      title: '报表与治理',
      items: [
        { path: '/report', icon: 'report', label: '统计报表' },
        { path: '/audit-log', icon: 'shield', label: '安全审计' }
      ]
    },
    {
      title: '系统管理',
      items: sysItems
    }
  ]
})

function tick() {
  clock.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
}

function logout() {
  const savedTheme = localStorage.getItem('verdant-theme')
  const savedCams = localStorage.getItem('cameras')
  localStorage.clear()
  if (savedTheme) localStorage.setItem('verdant-theme', savedTheme)
  if (savedCams) localStorage.setItem('cameras', savedCams)
  router.push('/login')
}

onMounted(() => {
  syncUser()
  tick()
  clockTimer = setInterval(tick, 1000)
  removeAfterEach = router.afterEach(syncUser)
})

onUnmounted(() => {
  if (clockTimer) clearInterval(clockTimer)
  if (removeAfterEach) removeAfterEach()
})
</script>

<style scoped>
.sidebar-rail {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 60;
  width: var(--sidebar-w);
  background: var(--bg-sidebar);
  border-right: 1px solid var(--border-subtle);
  display: flex;
  flex-direction: column;
  padding: 18px 14px 16px;
}

.brand-header {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 4px 8px 18px;
  border-bottom: 1px solid var(--border-subtle);
}

.brand-emblem {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: var(--accent);
  color: var(--text-inverse);
  display: grid;
  place-items: center;
  box-shadow: 0 4px 12px var(--accent-soft);
}

.brand-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.brand-title {
  font-size: 14.5px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--text-primary);
}

.brand-caption {
  font-size: 11.5px;
  color: var(--text-tertiary);
}

.nav-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 10px 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.nav-group {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.group-title {
  padding: 4px 10px 5px;
  font-size: 11px;
  font-weight: 650;
  color: var(--text-tertiary);
  letter-spacing: 0.04em;
}

.nav-link {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 36px;
  padding: 0 11px;
  border-radius: 9px;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--text-secondary);
  transition: all 0.15s ease;
}

.nav-link:hover {
  background: var(--bg-subtle);
  color: var(--text-primary);
}

.nav-link.router-link-active {
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 650;
}

.sidebar-footer {
  padding-top: 12px;
  border-top: 1px solid var(--border-subtle);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.clock-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 11px;
  border-radius: 8px;
  background: var(--bg-subtle);
}

.clock-label {
  font-size: 10.5px;
  font-weight: 650;
  letter-spacing: 0.06em;
  color: var(--text-tertiary);
}

.clock-time {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--text-secondary);
}

.account-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px;
  border-radius: 11px;
  background: var(--bg-surface);
  border: 1px solid var(--border-subtle);
}

.account-main {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  flex: 1;
}

.account-avatar {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 700;
  font-size: 13px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.account-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.25;
}

.account-name {
  font-size: 13px;
  font-weight: 650;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.account-role {
  font-size: 11px;
  color: var(--text-tertiary);
}

.logout-btn {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  color: var(--text-tertiary);
  transition: all 0.15s ease;
  flex-shrink: 0;
}

.logout-btn:hover {
  background: var(--c-danger-soft);
  color: var(--c-danger);
}

@media (max-width: 860px) {
  .sidebar-rail {
    display: none;
  }
}
</style>
