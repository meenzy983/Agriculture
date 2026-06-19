<template>
  <div class="log-page nx-enter">
    <h2 class="nx-title">📜 联动日志</h2>
    <div class="log-list">
      <div v-for="l in logs" :key="l.logId" class="log-item nx-panel" :class="l.status">
        <div class="log-time">{{ formatTime(l.triggerTime) }}</div>
        <div class="log-body">
          <span class="gid">{{ l.greenhouseId }}</span>
          <span class="cond">{{ l.triggerConditions }}</span>
          <span class="arr">→</span>
          <span class="act">{{ l.execAction }}</span>
        </div>
        <span class="st" :class="l.status">{{ l.status === 'success' ? '✓' : '✕' }}</span>
        <div v-if="l.errorMsg" class="err">{{ l.errorMsg }}</div>
      </div>
      <div v-if="!logs.length" class="nx-empty">暂无日志</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { getLinkageLogs } from '../api.js';

const logs = ref([]);

// 格式化时间为用户友好的显示格式
function formatTime(timeStr) {
  if (!timeStr) return '--';

  try {
    // 处理各种时间格式
    const date = new Date(timeStr);

    // 检查日期是否有效
    if (isNaN(date.getTime())) {
      // 如果ISO解析失败，尝试其他格式
      const fallbackDate = new Date(timeStr.replace(/T/g, ' '));
      if (!isNaN(fallbackDate.getTime())) {
        return fallbackDate.toLocaleString('zh-CN', {
          year: 'numeric',
          month: '2-digit',
          day: '2-digit',
          hour: '2-digit',
          minute: '2-digit',
          second: '2-digit',
          hour12: false
        });
      }
      return timeStr; // 如果都失败，返回原始字符串
    }

    // 使用localeString格式化，避免时区问题
    return date.toLocaleString('zh-CN', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hour12: false
    });
  } catch (e) {
    console.error('时间格式化失败:', e);
    return timeStr || '--';
  }
}

onMounted(async () => {
  try {
    const n = new Date();
    const s = new Date(n.getTime() - 7*24*3600*1000);
    const r = await getLinkageLogs({
      startTime: s.toISOString(),
      endTime: n.toISOString()
    });
    logs.value = r?.data || [];
  } catch (e) {
    console.error('获取联动日志失败:', e);
    logs.value = [];
  }
});
</script>

<style scoped>
.log-page { max-width: 1200px; }
.log-list { display: flex; flex-direction: column; gap: 8px; }
.log-item { padding: var(--space-md) var(--space-lg); display: grid; grid-template-columns: 160px 1fr 32px; align-items: center; gap: var(--space-md); transition: border-color .15s; }
.log-item::before, .log-item::after { display: none; }
.log-item.success { border-left: 3px solid var(--green); }
.log-item.fail, .log-item.failed { border-left: 3px solid var(--red); }
.log-item:hover { border-color: var(--border-strong); }
.log-time { font-size: .75rem; color: var(--text-muted); font-family: var(--font-mono); }
.log-body { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; font-size: .82rem; font-family: var(--font-mono); }
.gid { background: var(--grad-primary-soft); padding: 2px 10px; border-radius: 5px; color: var(--cyan); font-weight: 700; border: 1px solid rgba(34,224,255,.2); }
.cond { color: var(--text-dim); }
.arr { color: var(--violet); font-weight: 700; }
.act { color: var(--text); }
.st { font-size: 1rem; text-align: center; width: 26px; height: 26px; line-height: 26px; border-radius: 50%; font-weight: 700; }
.st.success { color: var(--green); background: rgba(43,255,170,.1); }
.st.fail, .st.failed { color: var(--red); background: rgba(255,71,107,.1); }
.err { grid-column: 1/-1; font-size: .72rem; color: var(--red); font-family: var(--font-mono); padding-top: 4px; }
</style>