<template>
  <div v-if="isLoggedIn" class="assistant-root">
    <transition name="drawer-pop">
      <section v-if="expanded" class="assistant-drawer">
        <header class="drawer-header">
          <div class="drawer-brand">
            <div class="drawer-badge">
              <UiIcon name="sparkles" :size="15" />
            </div>
            <div>
              <div class="drawer-title">农艺与环控 AI 助手</div>
              <div class="drawer-status">
                <span class="status-dot" :class="wsStatus"></span>
                <span>{{ statusLabel }}</span>
              </div>
            </div>
          </div>
          <div class="drawer-actions">
            <button class="icon-action" @click="resetSession" title="清空会话">
              <UiIcon name="refresh" :size="15" />
            </button>
            <button class="icon-action" @click="minimize" title="收起面板">
              <UiIcon name="close" :size="16" />
            </button>
          </div>
        </header>

        <div v-if="awake" class="voice-meter">
          <div class="voice-meter-fill" :style="{ width: volumePct + '%' }"></div>
        </div>

        <div class="drawer-body" ref="msgRef">
          <div v-if="msgs.length === 0 && !currentText" class="welcome-box">
            <p class="welcome-title">可直接查询温室状态、排查异常或下发控制指令</p>
            <div class="quick-prompts">
              <button
                v-for="p in quickPrompts"
                :key="p"
                class="prompt-chip"
                @click="usePrompt(p)"
              >
                {{ p }}
              </button>
            </div>
          </div>

          <div v-for="(m, i) in msgs" :key="i" :class="['chat-row', m.role]">
            <div class="chat-bubble">{{ m.text }}</div>
            <span class="chat-time num">{{ m.time }}</span>
          </div>

          <div v-if="currentText" class="chat-row user">
            <div class="chat-bubble">{{ currentText }}</div>
          </div>

          <div v-if="assistantText" class="chat-row assistant">
            <div class="chat-bubble">{{ assistantText }}</div>
          </div>

          <div v-if="loading && !assistantText" class="chat-row assistant">
            <div class="chat-bubble thinking">正在检索环控状态并生成回复...</div>
          </div>
        </div>

        <footer class="drawer-footer">
          <button
            class="tool-btn"
            :class="{ active: awake }"
            @click="toggleMic"
            :title="awake ? '停止语音聆听' : '启动离线语音识别 / 唤醒'"
          >
            <UiIcon name="mic" :size="16" />
          </button>

          <button class="tool-btn" @click="fileInput?.click()" title="上传图片或文档分析">
            <UiIcon name="paperclip" :size="16" />
          </button>
          <input
            ref="fileInput"
            type="file"
            accept="image/*,.pdf,.doc,.docx,.txt,.xlsx,.xls,.csv"
            hidden
            @change="onFileSelect"
          />

          <input
            v-model="input"
            class="chat-input"
            @keyup.enter="send"
            :placeholder="awake ? '正在聆听语音指令...' : '输入问题或设备控制指令...'"
            :disabled="loading"
          />

          <button class="send-btn" @click="send" :disabled="loading || !input.trim()" title="发送">
            <UiIcon name="send" :size="15" />
          </button>
        </footer>
      </section>
    </transition>

    <button
      class="assistant-fab"
      :class="{ listening: awake }"
      @click="togglePanel"
      title="打开农艺与环控 AI 助手"
    >
      <UiIcon :name="expanded ? 'close' : 'sparkles'" :size="20" />
      <span v-if="!expanded" class="fab-label">AI 环控</span>
    </button>
  </div>
</template>

<script setup>
import { ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import UiIcon from './UiIcon.vue'

const router = useRouter()
const isLoggedIn = ref(!!localStorage.getItem('token'))
const expanded = ref(false)

const quickPrompts = [
  '查看所有大棚运行状态',
  '查询 1 号大棚实时温湿度',
  '打开 1 号大棚补光灯',
  '当前有哪些未处理告警？'
]

const msgs = ref([])
const input = ref('')
const loading = ref(false)
const msgRef = ref(null)
const fileInput = ref(null)

const awake = ref(false)
const listening = ref(false)
const volumePct = ref(0)
const currentText = ref('')
const assistantText = ref('')
const wsReady = ref(false)

let ws = null
let audioCtx = null
let mediaStream = null
let scriptNode = null
let reconnectTimer = null
let awakeTimeout = null
let wsResponseTimer = null
let removeAfterEach = null
let micRequested = false

function updateLoginState() {
  isLoggedIn.value = !!localStorage.getItem('token')
}

const wsStatus = computed(() => {
  if (!wsReady.value) return 'offline'
  if (awake.value) return 'listening'
  return 'online'
})

const statusLabel = computed(() => {
  if (awake.value) return '离线语音聆听中'
  if (wsReady.value) return '内置智能体与语音就绪'
  return '内置智能体就绪'
})

function togglePanel() {
  expanded.value = !expanded.value
  if (expanded.value) {
    connectWs()
    scroll()
  }
}

function minimize() {
  expanded.value = false
}

function resetSession() {
  msgs.value = []
  currentText.value = ''
  assistantText.value = ''
  awake.value = false
  listening.value = false
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify({ type: 'sleep' }))
  }
}

function usePrompt(p) {
  input.value = p
  send()
}

function toggleMic() {
  if (awake.value) {
    stopListening()
    return
  }
  if (!ws || ws.readyState !== WebSocket.OPEN) {
    micRequested = true
    connectWs()
    return
  }
  startMic()
  sendWake()
}

function connectWs() {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return
  const proto = location.protocol === 'https:' ? 'wss' : 'ws'
  ws = new WebSocket(`${proto}://${location.host}/ws/voice`)
  ws.binaryType = 'arraybuffer'
  ws.onopen = () => {
    wsReady.value = true
    if (micRequested) {
      micRequested = false
      startMic()
      sendWake()
    }
  }
  ws.onmessage = (e) => handleMsg(e)
  ws.onclose = () => {
    wsReady.value = false
    stopMic()
    if (expanded.value && isLoggedIn.value) {
      reconnectTimer = setTimeout(connectWs, 3500)
    }
  }
  ws.onerror = () => {}
}

function disconnectWs() {
  micRequested = false
  clearTimeout(reconnectTimer)
  stopMic()
  wsReady.value = false
  if (ws) {
    try { ws.close() } catch {}
    ws = null
  }
}

function handleMsg(e) {
  if (typeof e.data === 'string') {
    const msg = JSON.parse(e.data)
    const t = msg.event || msg.type
    if (t === 'volume') {
      const pct = msg.data?.rms != null
        ? msg.data.rms * 100
        : Math.min(100, ((msg.data?.energy || 0) / 35))
      volumePct.value = Math.min(100, Math.max(4, Math.round(pct)))
    } else if (t === 'wake_word') {
      expanded.value = true
      awake.value = true
      listening.value = true
      currentText.value = ''
      assistantText.value = ''
      resetAwakeTimer(30000)
      scroll()
    } else if (t === 'user_text') {
      const txt = (msg.data?.text || '').replace(/^\[文字\]\s*/, '')
      if (txt && !msg.data?.empty && !(msg.data?.text || '').startsWith('[文字]')) {
        currentText.value = txt
      }
      scroll()
    } else if (t === 'assistant_start') {
      assistantText.value = ''
    } else if (t === 'assistant_chunk') {
      assistantText.value += (msg.data?.chunk || msg.data?.text || '')
      scroll()
    } else if (t === 'assistant_done') {
      clearTimeout(wsResponseTimer)
      loading.value = false
      if (currentText.value) {
        msgs.value.push({ role: 'user', text: currentText.value, time: now() })
        currentText.value = ''
      }
      const reply = (msg.data?.text || assistantText.value || '').trim()
      msgs.value.push({
        role: 'assistant',
        text: reply || '暂时没有获取到回复，请稍后重试。',
        time: now()
      })
      assistantText.value = ''
      scroll()
    } else if (t === 'error') {
      clearTimeout(wsResponseTimer)
      loading.value = false
      msgs.value.push({
        role: 'assistant',
        text: '服务提示：' + (msg.data?.message || '请求未完成'),
        time: now()
      })
      assistantText.value = ''
      scroll()
    } else if (t === 'sleep') {
      awake.value = false
      listening.value = false
      volumePct.value = 0
      stopMic()
    }
  } else if (e.data instanceof ArrayBuffer) {
    playAudio(e.data)
  }
}

function startMic() {
  if (mediaStream) return
  if (!window.isSecureContext || !navigator.mediaDevices?.getUserMedia) {
    msgs.value.push({ role: 'assistant', text: '浏览器语音采集需要 HTTPS 或 localhost 安全上下文。', time: now() })
    scroll()
    return
  }
  navigator.mediaDevices.getUserMedia({
    audio: { sampleRate: 44100, channelCount: 1, echoCancellation: true, noiseSuppression: true }
  }).then(stream => {
    mediaStream = stream
    audioCtx = new AudioContext({ sampleRate: 44100 })
    const src = audioCtx.createMediaStreamSource(stream)
    scriptNode = audioCtx.createScriptProcessor(4096, 1, 1)
    scriptNode.onaudioprocess = (ev) => {
      if (!ws || ws.readyState !== WebSocket.OPEN) return
      const f = ev.inputBuffer.getChannelData(0)
      const i16 = new Int16Array(f.length)
      for (let i = 0; i < f.length; i++) {
        const s = Math.max(-1, Math.min(1, f[i]))
        i16[i] = s < 0 ? s * 0x8000 : s * 0x7FFF
      }
      ws.send(i16.buffer)
    }
    src.connect(scriptNode)
    scriptNode.connect(audioCtx.destination)
  }).catch(e => {
    const reason = e?.name === 'NotAllowedError' ? '麦克风权限被拒绝' : '未检测到可用麦克风'
    msgs.value.push({ role: 'assistant', text: reason + '，仍可直接使用文字对话。', time: now() })
    awake.value = false
    scroll()
  })
}

function stopMic() {
  if (scriptNode) { scriptNode.disconnect(); scriptNode = null }
  if (audioCtx) { audioCtx.close(); audioCtx = null }
  if (mediaStream) { mediaStream.getTracks().forEach(t => t.stop()); mediaStream = null }
}

function stopListening() {
  awake.value = false
  listening.value = false
  volumePct.value = 0
  stopMic()
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify({ type: 'sleep' }))
  }
}

function playAudio(buf) {
  const ctx = new AudioContext()
  ctx.decodeAudioData(buf, decoded => {
    const s = ctx.createBufferSource()
    s.buffer = decoded
    s.connect(ctx.destination)
    s.start()
    s.onended = () => resetAwakeTimer(8000)
  }).catch(() => ctx.close())
}

function sendWake() {
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify({ type: 'wake' }))
    awake.value = true
    listening.value = true
    resetAwakeTimer(30000)
  }
}

function resetAwakeTimer(ms) {
  clearTimeout(awakeTimeout)
  awakeTimeout = setTimeout(() => {
    awake.value = false
    listening.value = false
    volumePct.value = 0
    stopMic()
  }, ms)
}

async function send() {
  const t = input.value.trim()
  if (!t || loading.value) return
  msgs.value.push({ role: 'user', text: t, time: now() })
  input.value = ''
  loading.value = true
  assistantText.value = ''
  scroll()

  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify({ type: 'text', text: t }))
    clearTimeout(wsResponseTimer)
    wsResponseTimer = setTimeout(() => {
      if (!loading.value) return
      loading.value = false
      msgs.value.push({ role: 'assistant', text: '响应超时，请稍后重试。', time: now() })
      scroll()
    }, 25000)
    return
  }

  try {
    const r = await fetch('/api/agent/execute', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer ' + localStorage.getItem('token')
      },
      body: JSON.stringify({ text: t })
    })
    const d = await r.json()
    const reply = d?.data?.result || d?.data?.speakText || d?.message || '抱歉，暂时无法处理该请求。'
    msgs.value.push({ role: 'assistant', text: reply, time: now() })
  } catch (e) {
    msgs.value.push({ role: 'assistant', text: '服务连接异常：' + e.message, time: now() })
  }
  loading.value = false
  scroll()
}

async function onFileSelect(e) {
  const file = e.target.files[0]
  if (!file) return
  if (file.size > 20 * 1024 * 1024) {
    msgs.value.push({ role: 'assistant', text: '文件体积不能超过 20MB。', time: now() })
    scroll()
    return
  }
  msgs.value.push({ role: 'user', text: `[附件] ${file.name}`, time: now() })
  scroll()
  try {
    const formData = new FormData()
    formData.append('file', file)
    const r = await fetch('/api/agent/upload', {
      method: 'POST',
      headers: { 'Authorization': 'Bearer ' + localStorage.getItem('token') },
      body: formData
    })
    const d = await r.json()
    const reply = d?.data?.text || d?.data?.result || d?.message || '已成功接收附件。'
    msgs.value.push({ role: 'assistant', text: reply, time: now() })
  } catch (err) {
    msgs.value.push({ role: 'assistant', text: '上传失败：' + err.message, time: now() })
  }
  scroll()
  e.target.value = ''
}

function scroll() {
  nextTick(() => {
    if (msgRef.value) msgRef.value.scrollTop = msgRef.value.scrollHeight
  })
}

function now() {
  return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

watch(isLoggedIn, v => { if (!v) { expanded.value = false; disconnectWs() } })

onMounted(() => {
  updateLoginState()
  removeAfterEach = router.afterEach(updateLoginState)
})

onUnmounted(() => {
  disconnectWs()
  clearTimeout(awakeTimeout)
  clearTimeout(wsResponseTimer)
  if (removeAfterEach) removeAfterEach()
})
</script>

<style scoped>
.assistant-root {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 900;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 12px;
}

.assistant-fab {
  height: 46px;
  padding: 0 18px;
  border-radius: var(--radius-pill);
  background: var(--accent);
  color: var(--text-inverse);
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  font-weight: 650;
  box-shadow: var(--shadow-md);
  transition: transform 0.18s ease, background-color 0.18s ease;
}

.assistant-fab:hover {
  background: var(--accent-hover);
  transform: translateY(-2px);
}

.assistant-fab.listening {
  background: var(--c-danger);
}

.assistant-drawer {
  width: 392px;
  height: 520px;
  max-width: calc(100vw - 32px);
  max-height: calc(100vh - 120px);
  background: var(--bg-surface);
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.drawer-header {
  padding: 14px 16px;
  border-bottom: 1px solid var(--border-subtle);
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: var(--bg-subtle);
}

.drawer-brand {
  display: flex;
  align-items: center;
  gap: 10px;
}

.drawer-badge {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--accent);
  color: var(--text-inverse);
  display: grid;
  place-items: center;
}

.drawer-title {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--text-primary);
}

.drawer-status {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  color: var(--text-tertiary);
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--text-tertiary);
}
.status-dot.online { background: var(--c-success); }
.status-dot.listening { background: var(--c-danger); }

.drawer-actions {
  display: flex;
  gap: 4px;
}

.icon-action {
  width: 28px;
  height: 28px;
  border-radius: 7px;
  display: grid;
  place-items: center;
  color: var(--text-secondary);
}
.icon-action:hover {
  background: var(--bg-surface);
  color: var(--text-primary);
}

.voice-meter {
  height: 3px;
  background: var(--bg-subtle);
}
.voice-meter-fill {
  height: 100%;
  background: var(--accent);
  transition: width 0.1s linear;
}

.drawer-body {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.welcome-box {
  margin: auto 0;
  padding: 12px 4px;
  text-align: center;
}

.welcome-title {
  font-size: 13px;
  color: var(--text-secondary);
  margin-bottom: 14px;
}

.quick-prompts {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 7px;
}

.prompt-chip {
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  background: var(--bg-subtle);
  border: 1px solid var(--border-subtle);
  font-size: 12px;
  color: var(--text-secondary);
  transition: all 0.15s ease;
}

.prompt-chip:hover {
  border-color: var(--accent);
  color: var(--accent);
  background: var(--accent-soft);
}

.chat-row {
  display: flex;
  flex-direction: column;
  gap: 3px;
  max-width: 86%;
}

.chat-row.user {
  align-self: flex-end;
  align-items: flex-end;
}

.chat-row.assistant {
  align-self: flex-start;
  align-items: flex-start;
}

.chat-bubble {
  padding: 10px 13px;
  border-radius: 13px;
  font-size: 13.5px;
  line-height: 1.55;
  white-space: pre-wrap;
  word-break: break-word;
}

.chat-row.user .chat-bubble {
  background: var(--accent);
  color: var(--text-inverse);
  border-bottom-right-radius: 4px;
}

.chat-row.assistant .chat-bubble {
  background: var(--bg-subtle);
  color: var(--text-primary);
  border: 1px solid var(--border-subtle);
  border-bottom-left-radius: 4px;
}

.chat-bubble.thinking {
  color: var(--text-tertiary);
}

.chat-time {
  font-size: 10.5px;
  color: var(--text-tertiary);
}

.drawer-footer {
  padding: 10px 12px;
  border-top: 1px solid var(--border-subtle);
  display: flex;
  align-items: center;
  gap: 6px;
  background: var(--bg-surface);
}

.tool-btn {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  border: 1px solid var(--border-subtle);
  background: var(--bg-subtle);
  color: var(--text-secondary);
  display: grid;
  place-items: center;
  flex-shrink: 0;
  transition: all 0.15s ease;
}

.tool-btn:hover {
  color: var(--text-primary);
  border-color: var(--border-strong);
}

.tool-btn.active {
  background: var(--c-danger);
  border-color: var(--c-danger);
  color: #ffffff;
}

.chat-input {
  flex: 1;
  min-width: 0;
  height: 34px;
  padding: 0 11px;
  border-radius: 9px;
  border: 1px solid var(--border-strong);
  background: var(--bg-surface);
  font-size: 13px;
  outline: none;
}

.chat-input:focus {
  border-color: var(--accent);
}

.send-btn {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: var(--accent);
  color: var(--text-inverse);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.send-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.drawer-pop-enter-active,
.drawer-pop-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}
.drawer-pop-enter-from,
.drawer-pop-leave-to {
  opacity: 0;
  transform: translateY(12px) scale(0.97);
}

@media (max-width: 860px) {
  .assistant-root {
    right: 16px;
    bottom: 76px;
  }
  .fab-label {
    display: none;
  }
  .assistant-fab {
    width: 46px;
    padding: 0;
    justify-content: center;
  }
}
</style>
