<template>
  <nav class="mobile-dock">
    <router-link v-for="item in items" :key="item.path" :to="item.path" class="dock-link">
      <UiIcon :name="item.icon" :size="19" />
      <span>{{ item.label }}</span>
    </router-link>
  </nav>
</template>

<script setup>
import UiIcon from './UiIcon.vue'

const items = [
  { path: '/home', icon: 'home', label: '总览' },
  { path: '/dashboard', icon: 'activity', label: '看板' },
  { path: '/device-control', icon: 'sliders', label: '控制' },
  { path: '/strategy', icon: 'workflow', label: '策略' },
  { path: '/profile', icon: 'user', label: '账户' }
]
</script>

<style scoped>
.mobile-dock {
  display: none;
}

@media (max-width: 860px) {
  .mobile-dock {
    position: fixed;
    inset: auto 0 0 0;
    z-index: 80;
    height: 62px;
    background: var(--bg-glass);
    backdrop-filter: blur(16px);
    -webkit-backdrop-filter: blur(16px);
    border-top: 1px solid var(--border-subtle);
    display: grid;
    grid-template-columns: repeat(5, 1fr);
    padding: 0 6px;
  }

  .dock-link {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 3px;
    font-size: 11px;
    font-weight: 500;
    color: var(--text-tertiary);
  }

  .dock-link.router-link-active {
    color: var(--accent);
    font-weight: 650;
  }
}
</style>
