<template>
  <nav class="sidebar">
    <div class="grid-overlay"></div>
    <div class="brand">
      <div class="logo">
        <span class="logo-glyph">⬡</span>
        <span class="logo-core">🌿</span>
      </div>
      <div class="brand-text">
        <div class="brand-name">智慧大棚</div>
        <div class="brand-sub">NEXUS · SMART FARM</div>
      </div>
    </div>

    <div class="nav-section-label">// 控制中枢</div>
    <div class="nav-links">
      <router-link v-for="item in navItems" :key="item.path" :to="item.path" class="nav-item" v-slot="{ isActive }">
        <span class="nav-bar" :class="{ active: isActive }"></span>
        <span class="nav-icon">{{ item.icon }}</span>
        <span class="nav-label">{{ item.label }}</span>
        <span class="nav-arrow" v-if="isActive">›</span>
      </router-link>
    </div>

    <div class="sys-status">
      <div class="sys-row"><span class="nx-dot on"></span><span>SYSTEM ONLINE</span></div>
      <div class="sys-clock">{{ clock }}</div>
    </div>

    <div class="user-bar">
      <div class="avatar">{{ username.charAt(0).toUpperCase() }}</div>
      <div class="user-info">
        <span class="user-name">{{ username }}</span>
        <span class="user-role">OPERATOR</span>
      </div>
      <button class="logout" @click="logout" title="退出登录">⏻</button>
    </div>
  </nav>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue';
import { useRouter } from 'vue-router';
const router = useRouter();
const username = ref('');
const clock = ref('');
let clockTimer;
const isAdmin = computed(() => localStorage.getItem('role') === 'admin');
const navItems = computed(() => {
  const items = [
    { path: '/home', icon: '🏠', label: '首页' },
    { path: '/dashboard', icon: '📡', label: '数据看板' },
    { path: '/overview', icon: '🌐', label: '大棚概览' },
    { path: '/device-control', icon: '⚡', label: '设备控制' },
    { path: '/device-binding', icon: '🔗', label: '设备绑定' },
    { path: '/strategy', icon: '🧬', label: '联动策略' },
    { path: '/linkage-log', icon: '📜', label: '联动日志' },
    { path: '/camera', icon: '📹', label: '摄像头监控' },
    { path: '/audit-log', icon: '📋', label: '审计日志' },
    { path: '/report', icon: '📊', label: '数据报表' },
  ];
  if (isAdmin.value) {
    items.push({ path: '/admin/users', icon: '👥', label: '用户管理' });
  }
  items.push({ path: '/profile', icon: '👤', label: '个人资料' });
  return items;
});
function logout() { localStorage.clear(); window.location.href = '/login'; }
function tick() { clock.value = new Date().toLocaleTimeString('zh-CN', { hour12: false }); }
onMounted(() => {
  username.value = localStorage.getItem('username') || '用户';
  tick(); clockTimer = setInterval(tick, 1000);
});
onUnmounted(() => clearInterval(clockTimer));
</script>

<style scoped>
.sidebar {
  position: fixed; top: 0; left: 0; bottom: 0; z-index: 100;
  width: var(--sidebar-w);
  background: linear-gradient(185deg, #070d1d 0%, #0a1428 60%, #060a16 100%);
  border-right: 1px solid var(--border-strong);
  display: flex; flex-direction: column;
  padding: var(--space-lg) 0 var(--space-md);
  overflow: hidden;
}
.sidebar::after {
  content: ''; position: absolute; top: 0; right: 0; width: 1px; height: 100%;
  background: linear-gradient(180deg, transparent, var(--cyan), var(--violet), transparent);
  opacity: .5;
}
.grid-overlay {
  position: absolute; inset: 0; pointer-events: none; opacity: .4;
  background-image: linear-gradient(rgba(80,140,230,.04) 1px, transparent 1px);
  background-size: 100% 28px;
}

.brand { display: flex; align-items: center; gap: 11px; padding: 0 var(--space-lg) var(--space-md); margin-bottom: var(--space-sm); border-bottom: 1px solid var(--border); position: relative; z-index: 1; }
.logo { position: relative; width: 40px; height: 40px; display: flex; align-items: center; justify-content: center; }
.logo-glyph { position: absolute; font-size: 2.5rem; color: var(--cyan); opacity: .25; }
.logo-core { font-size: 1.15rem; filter: drop-shadow(0 0 6px rgba(43,255,170,.6)); }
.brand-name { font-size: 1rem; font-weight: 700; letter-spacing: 1px; }
.brand-sub { font-size: .58rem; color: var(--cyan-dim); font-family: var(--font-mono); letter-spacing: 1.5px; }

.nav-section-label { font-family: var(--font-mono); font-size: .6rem; color: var(--text-muted); letter-spacing: 2px; padding: var(--space-sm) var(--space-lg) 4px; position: relative; z-index: 1; }
.nav-links { flex: 1; display: flex; flex-direction: column; gap: 3px; padding: 0 var(--space-sm); position: relative; z-index: 1; }
.nav-item {
  position: relative; display: flex; align-items: center; gap: 12px;
  padding: 11px 14px; border-radius: var(--radius-sm);
  color: var(--text-dim); font-size: .86rem; transition: all .18s;
  overflow: hidden;
}
.nav-item:hover { color: var(--text); background: rgba(34,224,255,.05); transform: translateX(2px); }
.nav-item.router-link-active { color: var(--cyan); background: var(--grad-primary-soft); }
.nav-bar { position: absolute; left: 0; top: 50%; transform: translateY(-50%); width: 0; height: 60%; background: var(--grad-primary); border-radius: 2px; transition: width .2s; }
.nav-bar.active { width: 3px; box-shadow: var(--glow-cyan-sm); }
.nav-icon { font-size: 1.05rem; width: 22px; text-align: center; }
.nav-label { flex: 1; }
.nav-arrow { color: var(--cyan); font-weight: 700; }

.sys-status { margin: var(--space-sm) var(--space-md); padding: 10px 12px; border: 1px solid var(--border); border-radius: var(--radius-sm); background: var(--bg-input); position: relative; z-index: 1; }
.sys-row { display: flex; align-items: center; gap: 8px; font-family: var(--font-mono); font-size: .62rem; color: var(--green); letter-spacing: 1px; }
.sys-clock { font-family: var(--font-mono); font-size: 1.1rem; color: var(--text); margin-top: 4px; letter-spacing: 2px; }

.user-bar { display: flex; align-items: center; gap: 10px; padding: var(--space-md) var(--space-md) 0; border-top: 1px solid var(--border); margin: 0 var(--space-sm); position: relative; z-index: 1; padding-top: var(--space-md); }
.avatar { width: 34px; height: 34px; border-radius: 10px; background: var(--grad-primary); display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: .9rem; color: #04101e; box-shadow: var(--glow-cyan-sm); }
.user-info { flex: 1; display: flex; flex-direction: column; }
.user-name { font-size: .82rem; color: var(--text); font-weight: 600; }
.user-role { font-size: .58rem; color: var(--text-muted); font-family: var(--font-mono); letter-spacing: 1px; }
.logout { background: none; border: 1px solid var(--border); color: var(--text-dim); padding: 6px 10px; border-radius: var(--radius-sm); font-size: .85rem; transition: all .15s; }
.logout:hover { border-color: var(--red); color: var(--red); box-shadow: var(--glow-red); }

@media (max-width: 768px) {
  .sidebar { display: none; }
}
</style>
