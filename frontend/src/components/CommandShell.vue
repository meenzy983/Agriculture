<template>
  <div class="command-mode command-shell">
    <CommandSidebar />

    <section class="command-workspace">
      <header class="command-topbar">
        <div class="topbar-title-group">
          <span class="system-kicker">GREENHOUSE OPERATIONS</span>
          <h1>{{ currentTitle }}</h1>
        </div>

        <div class="topbar-status">
          <div class="status-pill healthy"><span></span>系统在线</div>
          <div class="status-pill"><span></span>{{ clock }}</div>
          <UiModeToggle />
        </div>
      </header>

      <div class="command-brief">
        <div class="brief-card">
          <span class="brief-label">运行态势</span>
          <strong>稳定</strong>
        </div>
        <div class="brief-card">
          <span class="brief-label">监控重点</span>
          <strong>环境 / 设备 / 策略</strong>
        </div>
        <div class="brief-card warning">
          <span class="brief-label">告警优先</span>
          <strong>异常状态将突出显示</strong>
        </div>
      </div>

      <main class="command-content">
        <router-view v-slot="{ Component }">
          <transition name="view" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </section>

    <AiChatFloat />
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import AiChatFloat from './AiChatFloat.vue';
import CommandSidebar from './CommandSidebar.vue';
import UiModeToggle from './UiModeToggle.vue';

const route = useRoute();
const clock = ref('');
let clockTimer;

const titles = {
  Home: '系统首页',
  Dashboard: '数据看板',
  Overview: '大棚概览',
  DeviceControl: '设备控制',
  DeviceBinding: '设备绑定',
  Strategy: '联动策略',
  LinkageLog: '联动日志',
  Profile: '个人资料',
};

const currentTitle = computed(() => titles[route.name] || '绿洲指挥舱');

function tick() {
  clock.value = new Date().toLocaleTimeString('zh-CN', { hour12: false });
}

onMounted(() => {
  tick();
  clockTimer = setInterval(tick, 1000);
});

onUnmounted(() => clearInterval(clockTimer));
</script>
