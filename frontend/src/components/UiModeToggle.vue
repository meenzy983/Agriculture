<template>
  <button class="ui-mode-toggle" type="button" @click="toggleUiMode" :title="title">
    <span class="toggle-dot" :class="uiMode"></span>
    <span class="toggle-copy">
      <span class="toggle-label">{{ label }}</span>
      <span class="toggle-hint">点击切换界面</span>
    </span>
  </button>
</template>

<script setup>
import { computed } from 'vue';
import { useUiMode } from '../composables/useUiMode';

const { uiMode, toggleUiMode } = useUiMode();

const label = computed(() => (uiMode.value === 'command' ? '指挥舱模式' : '经典模式'));
const title = computed(() => `当前为${label.value}，点击切换`);
</script>

<style scoped>
.ui-mode-toggle {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  min-width: 142px;
  padding: 8px 12px;
  border: 1px solid rgba(34, 224, 255, 0.28);
  border-radius: 999px;
  background: rgba(8, 16, 36, 0.72);
  color: var(--text, #e8f0ff);
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.18);
  transition: transform 0.18s ease, border-color 0.18s ease, box-shadow 0.18s ease;
}

.ui-mode-toggle:hover {
  transform: translateY(-1px);
  border-color: var(--cyan, #22e0ff);
  box-shadow: 0 0 18px rgba(34, 224, 255, 0.22);
}

.toggle-dot {
  width: 12px;
  height: 12px;
  border-radius: 999px;
  background: var(--text-muted, #6b7280);
  box-shadow: 0 0 0 4px rgba(255, 255, 255, 0.04);
}

.toggle-dot.command {
  background: var(--green, #2bffaa);
  box-shadow: 0 0 12px rgba(43, 255, 170, 0.55), 0 0 0 4px rgba(43, 255, 170, 0.08);
}

.toggle-dot.classic {
  background: var(--cyan, #22e0ff);
  box-shadow: 0 0 12px rgba(34, 224, 255, 0.45), 0 0 0 4px rgba(34, 224, 255, 0.08);
}

.toggle-copy {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.1;
}

.toggle-label {
  font-size: 0.78rem;
  font-weight: 700;
}

.toggle-hint {
  margin-top: 2px;
  font-size: 0.62rem;
  color: var(--text-muted, #8a96aa);
}

@media (max-width: 768px) {
  .ui-mode-toggle { min-width: auto; padding: 8px 10px; }
  .toggle-hint { display: none; }
}
</style>
