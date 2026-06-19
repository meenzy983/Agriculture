<template>
  <aside class="command-sidebar">
    <div class="command-brand">
      <div class="brand-mark">🌿</div>
      <div>
        <div class="brand-title">Oasis Command</div>
        <div class="brand-subtitle">智慧大棚指挥舱</div>
      </div>
    </div>

    <div class="command-section">核心导航</div>
    <nav class="command-nav">
      <router-link v-for="item in navItems" :key="item.path" :to="item.path" class="command-nav-item" v-slot="{ isActive }">
        <span class="nav-active-rail" :class="{ active: isActive }"></span>
        <span class="nav-icon">{{ item.icon }}</span>
        <span class="nav-text">
          <span class="nav-label">{{ item.label }}</span>
          <span class="nav-desc">{{ item.desc }}</span>
        </span>
      </router-link>
    </nav>

    <div class="command-footer">
      <div class="operator-card">
        <div class="operator-avatar">{{ username.charAt(0).toUpperCase() }}</div>
        <div class="operator-meta">
          <span class="operator-name">{{ username }}</span>
          <span class="operator-role">OPERATOR</span>
        </div>
      </div>
      <button class="command-logout" type="button" @click="logout">退出登录</button>
    </div>
  </aside>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRouter } from 'vue-router';

const router = useRouter();
const username = ref('用户');
const isAdmin = computed(() => localStorage.getItem('role') === 'admin');

const navItems = computed(() => {
  const items = [
    { path: '/home', icon: '🏠', label: '首页', desc: '系统入口' },
    { path: '/dashboard', icon: '📡', label: '数据看板', desc: '实时趋势' },
    { path: '/overview', icon: '🌐', label: '大棚概览', desc: '空间态势' },
    { path: '/device-control', icon: '⚡', label: '设备控制', desc: '远程执行' },
    { path: '/device-binding', icon: '🔗', label: '设备绑定', desc: '设备关系' },
    { path: '/strategy', icon: '🧬', label: '联动策略', desc: '自动控制' },
    { path: '/linkage-log', icon: '📜', label: '联动日志', desc: '执行记录' },
    { path: '/camera', icon: '📹', label: '摄像头', desc: '视频监控' },
    { path: '/audit-log', icon: '📋', label: '审计日志', desc: '操作追踪' },
    { path: '/report', icon: '📊', label: '数据报表', desc: '统计报表' },
  ];
  if (isAdmin.value) {
    items.push({ path: '/admin/users', icon: '👥', label: '用户管理', desc: '管理员' });
  }
  items.push({ path: '/profile', icon: '👤', label: '个人资料', desc: '账户设置' });
  return items;
});

function logout() {
  localStorage.clear();
  window.location.href = '/login';
}

onMounted(() => {
  username.value = localStorage.getItem('username') || '用户';
});
</script>
