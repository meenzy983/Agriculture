<template>
  <div v-if="isLoginRoute" class="app-shell no-sidebar">
    <main class="main-area">
      <router-view v-slot="{ Component }">
        <transition name="view" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>

  <div v-else-if="isCommandMode" class="app-shell command-shell">
    <Sidebar />
    <main class="main-area command-main">
      <div class="main-scrim"></div>
      <router-view v-slot="{ Component }">
        <transition name="view" mode="out-in">
          <component :is="Component" :key="currentRoute" />
        </transition>
      </router-view>
    </main>
    <MobileNav />
    <AiChatFloat />
  </div>

  <div v-else class="app-shell classic-shell">
    <Sidebar />
    <main class="main-area">
      <div class="classic-toolbar">
        <UiModeToggle />
      </div>
      <div class="main-scrim"></div>
      <router-view v-slot="{ Component }">
        <transition name="view" mode="out-in">
          <component :is="Component" :key="currentRoute" />
        </transition>
      </router-view>
    </main>
    <MobileNav />
    <AiChatFloat />
  </div>
</template>

<script setup>
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import AiChatFloat from './components/AiChatFloat.vue';
import Sidebar from './components/Sidebar.vue';
import UiModeToggle from './components/UiModeToggle.vue';
import MobileNav from './components/MobileNav.vue';
import { useUiMode } from './composables/useUiMode';

const route = useRoute();
const { isCommandMode } = useUiMode();

const isLoginRoute = computed(() => route.path === '/login');

// 添加路由 key 来强制重新渲染，但保持状态
const currentRoute = computed(() => route.fullPath);
</script>

<style scoped>
.app-shell { display: flex; min-height: 100vh; }
.app-shell.no-sidebar { display: block; }

/* 命令模式样式 */
.command-shell .main-area {
  flex: 1;
  margin-left: var(--sidebar-w);
  min-width: 0;
  padding: 28px;
  position: relative;
  background: var(--bg-void);
}

/* 经典模式样式 */
.classic-shell .main-area {
  flex: 1;
  margin-left: var(--sidebar-w);
  min-width: 0;
  padding: var(--space-lg) var(--space-xl);
  position: relative;
}

/* 经典模式工具栏 */
.classic-toolbar {
  position: sticky;
  top: 12px;
  z-index: 30;
  display: flex;
  justify-content: flex-end;
  margin-bottom: var(--space-md);
  pointer-events: none;
}
.classic-toolbar :deep(.ui-mode-toggle) { pointer-events: auto; }

/* 视图切换动画 */
.view-enter-active, .view-leave-active {
  transition: opacity .25s ease, transform .25s ease;
}
.view-enter-from {
  opacity: 0;
  transform: translateY(10px);
}
.view-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

.main-scrim {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: radial-gradient(ellipse 80% 50% at 50% 0%, rgba(34,224,255,.03), transparent 60%);
}

/* 移动端适配 */
@media (max-width: 768px) {
  .command-shell .main-area, .classic-shell .main-area {
    margin-left: 0;
    padding: var(--space-md);
    padding-bottom: 72px;
  }

  .classic-toolbar {
    top: 8px;
    margin-bottom: var(--space-sm);
  }
}
</style>