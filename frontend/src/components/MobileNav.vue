<template>
  <nav class="mobile-nav">
    <router-link v-for="item in items" :key="item.path" :to="item.path" class="mn-item" v-slot="{ isActive }">
      <span class="mn-icon">{{ item.icon }}</span>
      <span class="mn-label">{{ item.label }}</span>
      <span v-if="isActive" class="mn-dot"></span>
    </router-link>
  </nav>
</template>

<script setup>
const items = [
  { path: '/home', icon: '🏠', label: '首页' },
  { path: '/dashboard', icon: '📡', label: '看板' },
  { path: '/device-control', icon: '⚡', label: '控制' },
  { path: '/camera', icon: '📹', label: '监控' },
  { path: '/profile', icon: '👤', label: '我的' },
];
</script>

<style scoped>
.mobile-nav {
  display: none;
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  z-index: 200;
  background: linear-gradient(185deg, rgba(10,18,38,.97), rgba(6,11,24,.98));
  border-top: 1px solid var(--border-strong);
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  padding: 6px 0;
  padding-bottom: max(6px, env(safe-area-inset-bottom));
}

.mn-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  flex: 1;
  padding: 4px 0;
  color: var(--text-muted);
  font-size: .62rem;
  text-decoration: none;
  position: relative;
  transition: color .15s;
}

.mn-item.router-link-active { color: var(--cyan); }

.mn-icon { font-size: 1.25rem; line-height: 1; }

.mn-label { font-family: var(--font-mono); letter-spacing: .5px; }

.mn-dot {
  position: absolute;
  top: 0;
  width: 16px;
  height: 2px;
  border-radius: 2px;
  background: var(--cyan);
  box-shadow: 0 0 8px var(--cyan);
}

@media (max-width: 768px) {
  .mobile-nav {
    display: flex;
  }
}
</style>
