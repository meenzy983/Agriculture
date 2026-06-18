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

  <CommandShell v-else-if="isCommandMode" />

  <div v-else class="app-shell" :class="{ 'no-sidebar': !showSidebar }">
    <Sidebar v-if="showSidebar" />
    <main class="main-area">
      <div class="classic-toolbar" v-if="showSidebar">
        <UiModeToggle />
      </div>
      <div class="main-scrim"></div>
      <router-view v-slot="{ Component }">
        <transition name="view" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
    <AiChatFloat v-if="showSidebar" />
  </div>
</template>

<script setup>
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import AiChatFloat from './components/AiChatFloat.vue';
import CommandShell from './components/CommandShell.vue';
import Sidebar from './components/Sidebar.vue';
import UiModeToggle from './components/UiModeToggle.vue';
import { useUiMode } from './composables/useUiMode';

const route = useRoute();
const { isCommandMode } = useUiMode();
const isLoginRoute = computed(() => route.path === '/login');
const showSidebar = computed(() => !isLoginRoute.value);
</script>

<style scoped>
.app-shell { display: flex; min-height: 100vh; }
.app-shell.no-sidebar { display: block; }
.main-area {
  flex: 1;
  margin-left: var(--sidebar-w);
  min-width: 0;
  padding: var(--space-lg) var(--space-xl);
  position: relative;
}
.no-sidebar .main-area { margin-left: 0; padding: 0; }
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
.view-enter-active, .view-leave-active { transition: opacity .25s ease, transform .25s ease; }
.view-enter-from { opacity: 0; transform: translateY(10px); }
.view-leave-to { opacity: 0; transform: translateY(-6px); }

@media (max-width: 768px) {
  .main-area { margin-left: var(--sidebar-collapsed-w); padding: var(--space-md); }
  .no-sidebar .main-area { margin-left: 0; padding: 0; }
}
</style>
