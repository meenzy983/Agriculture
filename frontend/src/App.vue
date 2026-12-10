<template>
  <div v-if="isLoginRoute" class="auth-viewport">
    <router-view />
  </div>

  <div v-else class="workspace-shell">
    <Sidebar />

    <div class="workspace-body">
      <header class="workspace-topbar">
        <div class="topbar-heading">
          <h1 class="topbar-title">{{ pageTitle }}</h1>
          <p v-if="pageSubtitle" class="topbar-sub">{{ pageSubtitle }}</p>
        </div>

        <div class="topbar-actions">
          <router-link to="/linkage-log" class="telemetry-pill">
            <span class="vd-dot vd-dot-online"></span>
            <span>实时链路在线</span>
          </router-link>

          <button
            class="theme-toggle-btn"
            @click="toggleTheme"
            :title="theme === 'light' ? '切换至夜巡深色模式' : '切换至晨曦浅色模式'"
          >
            <UiIcon :name="theme === 'light' ? 'moon' : 'sun'" :size="16" />
            <span>{{ theme === 'light' ? '夜巡' : '晨曦' }}</span>
          </button>
        </div>
      </header>

      <main class="workspace-main">
        <router-view v-slot="{ Component }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" :key="route.path" />
          </transition>
        </router-view>
      </main>
    </div>

    <MobileNav />
    <AiChatFloat />
  </div>

  <!-- Global Non-Blocking Toast Stack -->
  <div class="toast-stack" aria-live="polite">
    <transition-group name="toast-pop">
      <div
        v-for="t in toasts"
        :key="t.id"
        class="toast-item"
        :class="`toast-${t.type}`"
        @click="remove(t.id)"
      >
        <UiIcon
          :name="t.type === 'success' ? 'check' : t.type === 'error' ? 'alert' : 'bell'"
          :size="16"
        />
        <span>{{ t.message }}</span>
      </div>
    </transition-group>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import Sidebar from './components/Sidebar.vue'
import MobileNav from './components/MobileNav.vue'
import AiChatFloat from './components/AiChatFloat.vue'
import UiIcon from './components/UiIcon.vue'
import { useTheme } from './composables/useTheme'
import { useToast } from './composables/useToast'

const route = useRoute()
const { theme, toggleTheme } = useTheme()
const { toasts, remove } = useToast()

const isLoginRoute = computed(() => route.path === '/login')
const pageTitle = computed(() => route.meta?.title || '智慧温室环控平台')
const pageSubtitle = computed(() => route.meta?.subtitle || '')
</script>

<style scoped>
.auth-viewport {
  min-height: 100vh;
}

.workspace-shell {
  display: flex;
  min-height: 100vh;
}

.workspace-body {
  flex: 1;
  min-width: 0;
  margin-left: var(--sidebar-w);
  display: flex;
  flex-direction: column;
}

.workspace-topbar {
  position: sticky;
  top: 0;
  z-index: 40;
  min-height: var(--topbar-h);
  padding: 12px 32px;
  background: var(--bg-glass);
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  border-bottom: 1px solid var(--border-subtle);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.topbar-heading {
  min-width: 0;
}

.topbar-title {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--text-primary);
  line-height: 1.25;
}

.topbar-sub {
  font-size: 12.5px;
  color: var(--text-tertiary);
  margin-top: 2px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.topbar-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.telemetry-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 34px;
  padding: 0 13px;
  border-radius: var(--radius-pill);
  background: var(--bg-surface);
  border: 1px solid var(--border-subtle);
  font-size: 12.5px;
  font-weight: 500;
  color: var(--text-secondary);
  transition: border-color 0.16s ease;
}

.telemetry-pill:hover {
  border-color: var(--accent-border);
  color: var(--text-primary);
}

.theme-toggle-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 13px;
  border-radius: var(--radius-pill);
  background: var(--bg-surface);
  border: 1px solid var(--border-subtle);
  font-size: 12.5px;
  font-weight: 600;
  color: var(--text-secondary);
  transition: all 0.16s ease;
}

.theme-toggle-btn:hover {
  background: var(--bg-subtle);
  color: var(--text-primary);
  border-color: var(--border-strong);
}

.workspace-main {
  flex: 1;
  padding: 24px 32px 44px;
}

.page-fade-enter-active,
.page-fade-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}
.page-fade-enter-from {
  opacity: 0;
  transform: translateY(6px);
}
.page-fade-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

/* ---- Toast Notifications ---- */
.toast-stack {
  position: fixed;
  top: 20px;
  right: 24px;
  z-index: 2000;
  display: flex;
  flex-direction: column;
  gap: 8px;
  pointer-events: none;
}

.toast-item {
  pointer-events: auto;
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 11px 16px;
  border-radius: var(--radius-sm);
  background: var(--bg-surface);
  border: 1px solid var(--border-strong);
  box-shadow: var(--shadow-md);
  font-size: 13px;
  font-weight: 550;
  color: var(--text-primary);
  cursor: pointer;
  max-width: 360px;
}

.toast-success {
  border-left: 3px solid var(--c-success);
  color: var(--c-success);
}
.toast-success span { color: var(--text-primary); }

.toast-error {
  border-left: 3px solid var(--c-danger);
  color: var(--c-danger);
}
.toast-error span { color: var(--text-primary); }

.toast-info {
  border-left: 3px solid var(--accent);
  color: var(--accent);
}
.toast-info span { color: var(--text-primary); }

.toast-pop-enter-active,
.toast-pop-leave-active {
  transition: all 0.22s ease;
}
.toast-pop-enter-from {
  opacity: 0;
  transform: translateX(24px);
}
.toast-pop-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

@media (max-width: 860px) {
  .workspace-body {
    margin-left: 0;
  }
  .workspace-topbar {
    padding: 12px 16px;
  }
  .topbar-sub,
  .telemetry-pill {
    display: none;
  }
  .workspace-main {
    padding: 16px 16px 88px;
  }
}
</style>
