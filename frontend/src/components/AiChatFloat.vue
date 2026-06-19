<template>
  <div v-if="isLoggedIn" class="ai-assistant">
    <div v-if="expanded" class="chat-panel" @mousedown="startDrag">
      <div class="chat-header" @mousedown.stop="startDrag">
        <span class="chat-title">🤖 AI 智能助手</span>
        <div class="header-btns">
          <button @click.stop="resetSession" title="重置">↺</button>
          <button @click.stop="minimize" title="最小化">─</button>
        </div>
      </div>

      <div class="status-bar">
        <span class="status-dot" :class="wsStatus"></span>
        <span class="status-text">{{ statusLabel }}</span>
        <span v-if="awake" class="wake-tag">🎙️ 聆听中</span>
      </div>
      <div class="volume-bar" v-if="awake">
        <div class="volume-fill" :style="{ width: volumePct + '%' }"></div>
      </div>

      <div class="chat-messages" ref="msgRef">
        <div v-if="msgs.length===0 && !currentText" class="empty">
          你好！我是智慧大棚 AI 助手。<br>可以查询数据、控制设备、回答种植问题。<br>点击 🎙️ 语音输入，或直接打字。
        </div>
        <div v-for="(m,i) in msgs" :key="i" :class="['msg',m.role]">
          <div class="bubble">{{ m.text }}</div>
          <div class="time">{{ m.time }}</div>
        </div>
        <div v-if="currentText" class="msg user"><div class="bubble">{{ currentText }}</div></div>
        <div v-if="assistantText" class="msg assistant"><div class="bubble">{{ assistantText }}</div></div>
        <div v-if="loading" class="msg assistant"><div class="bubble typing">思考中...</div></div>
      </div>

      <div class="chat-input">
        <button class="mic-toggle" :class="{ active: awake }" @click="toggleMic" :title="awake ? '关闭麦克风' : '开启语音'">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
            <path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z" fill="currentColor"/>
            <path d="M19 10v2a7 7 0 0 1-14 0v-2" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
            <line x1="12" y1="19" x2="12" y2="23" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
          </svg>
        </button>
        <button class="file-upload-btn" @click="$refs.fileInput.click()" title="上传文档/图片">📎</button>
        <input ref="fileInput" type="file" accept="image/*,.pdf,.doc,.docx,.txt,.xlsx,.xls,.csv" hidden @change="onFileSelect" />
        <input v-model="input" @keyup.enter="send" :placeholder="awake ? '语音输入中...' : '输入问题...'" :disabled="loading" />
        <button class="send-btn" @click="send" :disabled="loading||!input.trim()">发送</button>
      </div>
    </div>

    <div class="float-ball" :class="{ pulsing: awake && listening }" @click="togglePanel" @mousedown.stop="startBallDrag">
      🤖
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()

const isLoggedIn = ref(!!localStorage.getItem('token'))
const expanded = ref(false)

// 监听路由变化和 storage 事件，保持登录状态响应式
function updateLoginState() {
  isLoggedIn.value = !!localStorage.getItem('token')
}

let removeAfterEach = null
const msgs = ref([])
const input = ref('')
const loading = ref(false)
const msgRef = ref(null)

// Voice
const awake = ref(false)
const listening = ref(false)
const volumePct = ref(0)
const currentText = ref('')
const assistantText = ref('')

let ws = null, audioCtx = null, mediaStream = null, scriptNode = null
let reconnectTimer = null, awakeTimeout = null

const wsStatus = computed(() => {
  if (!ws || ws.readyState !== WebSocket.OPEN) return 'disconnected'
  if (awake.value) return 'active'
  return 'ready'
})
const statusLabel = computed(() => {
  if (!ws || ws.readyState !== WebSocket.OPEN) return '未连接语音服务'
  if (awake.value) return '正在聆听...'
  return '语音就绪'
})

// --- Panel ---
function togglePanel() {
  if (!expanded.value) {
    expanded.value = true
    connectWs()
    // 打开面板时启动麦克风（有用户点击手势，不会被浏览器拦截）
    // 后端持续做唤醒词检测，检测到唤醒词自动进入语音模式
    if (!mediaStream) startMic()
  } else {
    minimize()
  }
}
function minimize() { expanded.value = false }
function resetSession() {
  msgs.value = []; currentText.value = ''; assistantText.value = ''
  awake.value = false; listening.value = false
  if (ws && ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify({ type: 'reset' }))
}

// --- Voice ---
let micRequested = false

function toggleMic() {
  if (awake.value) { stopListening(); return }
  // WebSocket 未连接：标记等待，连上后自动启麦
  if (!ws || ws.readyState !== WebSocket.OPEN) {
    micRequested = true
    connectWs()
    return
  }
  // WebSocket 已就绪：直接启麦并发送唤醒
  startMic()
  sendWake()
}
function connectWs() {
  if (ws && ws.readyState === WebSocket.OPEN) return
  const proto = location.protocol === 'https:' ? 'wss' : 'ws'
  ws = new WebSocket(`${proto}://${location.host}/ws/voice`)
  ws.binaryType = 'arraybuffer'
  ws.onopen = () => {
    // 用户之前点了麦克风按钮，等待连接完成后启麦
    if (micRequested) {
      micRequested = false
      startMic()
      sendWake()
    }
  }
  ws.onmessage = (e) => handleMsg(e)
  ws.onclose = () => { stopMic(); reconnectTimer = setTimeout(connectWs, 3000) }
  ws.onerror = () => {}
}
function disconnectWs() { micRequested = false; clearTimeout(reconnectTimer); stopMic(); if (ws) { ws.close(); ws = null } }

function handleMsg(e) {
  if (typeof e.data === 'string') {
    const msg = JSON.parse(e.data)
    const t = msg.event || msg.type
    if (t === 'volume') { volumePct.value = Math.min(100, (msg.data?.rms || 0) * 500) }
    else if (t === 'wake_word') {
      expanded.value = true; awake.value = true; listening.value = true
      currentText.value = ''; assistantText.value = ''
      resetAwakeTimer(30000); scroll()
    } else if (t === 'user_text') {
      currentText.value = msg.data?.text || ''; assistantText.value = ''; scroll()
    } else if (t === 'assistant_start') { assistantText.value = '' }
    else if (t === 'assistant_chunk') { assistantText.value += msg.data?.text || ''; scroll() }
    else if (t === 'assistant_done') {
      clearTimeout(wsResponseTimer); loading.value = false
      const reply = (msg.data?.text || assistantText.value || '').trim()
      if (reply) {
        msgs.value.push({ role: 'assistant', text: reply, time: now() })
        currentText.value = ''; assistantText.value = ''; scroll()
      } else {
        msgs.value.push({ role: 'assistant', text: 'AI 助手暂时无响应，请重试', time: now() })
        currentText.value = ''; assistantText.value = ''; scroll()
      }
    } else if (t === 'error') {
      clearTimeout(wsResponseTimer); loading.value = false
      msgs.value.push({ role: 'assistant', text: '服务异常：' + (msg.data?.message || '未知错误'), time: now() }); scroll()
    } else if (t === 'sleep') {
      awake.value = false; listening.value = false; volumePct.value = 0
      if (currentText.value) { msgs.value.push({ role: 'user', text: currentText.value, time: now() }); currentText.value = '' }
    }
  } else if (e.data instanceof ArrayBuffer) { playAudio(e.data) }
}

function startMic() {
  if (mediaStream) return // 已在捕获中，避免重复
  if (!window.isSecureContext || !navigator.mediaDevices?.getUserMedia) {
    msgs.value.push({ role: 'assistant', text: '麦克风需要 HTTPS 安全环境才能使用', time: now() }); scroll()
    return
  }
  navigator.mediaDevices.getUserMedia({ audio: { sampleRate: 44100, channelCount: 1, echoCancellation: true, noiseSuppression: true } })
    .then(stream => {
      mediaStream = stream; audioCtx = new AudioContext({ sampleRate: 44100 })
      const src = audioCtx.createMediaStreamSource(stream)
      scriptNode = audioCtx.createScriptProcessor(4096, 1, 1)
      scriptNode.onaudioprocess = (ev) => {
        if (!ws || ws.readyState !== WebSocket.OPEN) return
        const f = ev.inputBuffer.getChannelData(0)
        const i16 = new Int16Array(f.length)
        for (let i = 0; i < f.length; i++) { const s = Math.max(-1, Math.min(1, f[i])); i16[i] = s < 0 ? s * 0x8000 : s * 0x7FFF }
        ws.send(i16.buffer)
      }
      src.connect(scriptNode); scriptNode.connect(audioCtx.destination)
    }).catch(e => {
      const reason = e?.name === 'NotAllowedError' ? '麦克风权限被拒绝' : e?.name === 'NotFoundError' ? '未检测到麦克风' : '麦克风不可用'
      msgs.value.push({ role: 'assistant', text: reason + '，请检查浏览器权限设置', time: now() }); scroll()
    })
}
function stopMic() {
  if (scriptNode) { scriptNode.disconnect(); scriptNode = null }
  if (audioCtx) { audioCtx.close(); audioCtx = null }
  if (mediaStream) { mediaStream.getTracks().forEach(t => t.stop()); mediaStream = null }
}
function stopListening() {
  awake.value = false; listening.value = false; volumePct.value = 0
  if (ws && ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify({ type: 'sleep' }))
}
function playAudio(buf) {
  const ctx = new AudioContext()
  ctx.decodeAudioData(buf, d => { const s = ctx.createBufferSource(); s.buffer = d; s.connect(ctx.destination); s.start(); s.onended = () => resetAwakeTimer(8000) }).catch(() => ctx.close())
}
function sendWake() {
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify({ type: 'wake' }))
    awake.value = true; listening.value = true; resetAwakeTimer(30000)
  }
}
function resetAwakeTimer(ms) { clearTimeout(awakeTimeout); awakeTimeout = setTimeout(() => { awake.value = false; listening.value = false; volumePct.value = 0 }, ms) }

// --- Text send (voice or keyboard) ---
let wsResponseTimer = null
async function send() {
  const t = input.value.trim(); if (!t || loading.value) return
  msgs.value.push({ role: 'user', text: t, time: now() }); input.value = ''; loading.value = true; assistantText.value = ''; scroll()

  // WebSocket 优先（流式回复 + TTS）
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify({ type: 'text', text: t }))
    // 超时兜底：20 秒没收到 assistant_done 就走 REST
    clearTimeout(wsResponseTimer)
    wsResponseTimer = setTimeout(async () => {
      if (!loading.value) return
      loading.value = false
      msgs.value.push({ role: 'assistant', text: 'AI 助手响应超时，请稍后重试', time: now() })
      scroll()
    }, 20000)
    return
  }

  // REST 兜底（WebSocket 未连接时）
  try {
    const r = await fetch('/api/agent/execute', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + localStorage.getItem('token') },
      body: JSON.stringify({ text: t })
    })
    const d = await r.json()
    const reply = d?.data?.speakText || d?.data?.result || d?.message || '抱歉，暂时无法回答。'
    msgs.value.push({ role: 'assistant', text: reply, time: now() })
  } catch (e) { msgs.value.push({ role: 'assistant', text: 'AI 服务暂时不可用：' + e.message, time: now() }) }
  loading.value = false; scroll()
}

// --- Utils ---
function scroll() { nextTick(() => { if (msgRef.value) msgRef.value.scrollTop = msgRef.value.scrollHeight }) }
function now() { return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) }

// --- File Upload ---
const fileInput = ref(null)
const uploading = ref(false)

async function onFileSelect(e) {
  const file = e.target.files[0]; if (!file) return
  const maxSize = 20 * 1024 * 1024
  if (file.size > maxSize) { msgs.value.push({ role: 'assistant', text: `文件过大（最大 20MB）`, time: now() }); scroll(); return }
  msgs.value.push({ role: 'user', text: `📎 ${file.name}`, time: now() }); scroll()
  uploading.value = true
  try {
    const formData = new FormData(); formData.append('file', file)
    const r = await fetch('/api/agent/upload', {
      method: 'POST',
      headers: { 'Authorization': 'Bearer ' + localStorage.getItem('token') },
      body: formData
    })
    const d = await r.json()
    const reply = d?.data?.text || d?.data?.result || d?.message || '已收到文件，正在处理...'
    msgs.value.push({ role: 'assistant', text: reply, time: now() })
  } catch (e) {
    msgs.value.push({ role: 'assistant', text: '文件上传失败：' + e.message, time: now() })
  }
  uploading.value = false; scroll()
  e.target.value = ''
}

// --- Drag ---
let dragging = false, ox = 0, oy = 0
function startDrag(e) { dragging = true; const r = e.currentTarget.closest('.chat-panel').getBoundingClientRect(); ox = e.clientX - r.left; oy = e.clientY - r.top; document.addEventListener('mousemove', onDrag); document.addEventListener('mouseup', stopDrag) }
function startBallDrag(e) { dragging = true; const r = e.currentTarget.getBoundingClientRect(); ox = e.clientX - r.left; oy = e.clientY - r.top; document.addEventListener('mousemove', onDrag); document.addEventListener('mouseup', stopDrag) }
function onDrag(e) { if (!dragging) return; const el = document.querySelector('.chat-panel') || e.currentTarget.closest('.ai-assistant')?.querySelector('.float-ball'); if (el) { el.style.left = (e.clientX - ox) + 'px'; el.style.top = (e.clientY - oy) + 'px'; el.style.right = 'auto'; el.style.bottom = 'auto' } }
function stopDrag() { dragging = false; document.removeEventListener('mousemove', onDrag); document.removeEventListener('mouseup', stopDrag) }

watch(isLoggedIn, v => { if (!v) disconnectWs() })

onMounted(() => {
  updateLoginState()
  removeAfterEach = router.afterEach(updateLoginState)
})

onUnmounted(() => {
  disconnectWs()
  clearTimeout(awakeTimeout)
  if (removeAfterEach) { removeAfterEach(); removeAfterEach = null }
})
</script>

<style scoped>
.ai-assistant { position: fixed; bottom: 24px; right: 24px; z-index: 10000; }

.float-ball {
  width: 58px; height: 58px; border-radius: 50%;
  background: var(--grad-primary);
  color: #04101e; font-size: 26px;
  display: flex; align-items: center; justify-content: center;
  cursor: pointer; box-shadow: var(--glow-cyan), 0 4px 16px rgba(0,0,0,0.4);
  transition: transform 0.2s; position: relative;
  border: 1px solid rgba(106,240,255,.5);
}
.float-ball:hover { transform: scale(1.1) rotate(8deg); }
.float-ball.pulsing::after {
  content: ''; position: absolute; width: 100%; height: 100%; border-radius: 50%;
  border: 2px solid rgba(34,224,255,0.7); animation: pulse-ring 1.5s ease-out infinite;
}
@keyframes pulse-ring { 0% { transform: scale(1); opacity: 1; } 100% { transform: scale(1.9); opacity: 0; } }

.chat-panel {
  position: fixed; bottom: 96px; right: 24px; width: 390px; height: 520px;
  background: linear-gradient(160deg, rgba(14,24,52,.96), rgba(6,11,28,.98));
  backdrop-filter: blur(20px); -webkit-backdrop-filter: blur(20px);
  border: 1px solid var(--border-strong);
  border-radius: 18px; box-shadow: 0 0 50px rgba(34,224,255,.12), var(--shadow-panel);
  display: flex; flex-direction: column; overflow: hidden; user-select: none;
}
.chat-header {
  background: var(--grad-primary); color: #04101e;
  padding: 13px 16px; display: flex; justify-content: space-between;
  align-items: center; cursor: move; flex-shrink: 0;
}
.chat-title { font-weight: 700; font-size: 15px; font-family: var(--font-mono); }
.header-btns { display: flex; gap: 6px; }
.header-btns button { background: rgba(4,16,30,0.2); border: none; color: #04101e; width: 24px; height: 24px; border-radius: 50%; cursor: pointer; font-size: 13px; display: flex; align-items: center; justify-content: center; transition: background .15s; }
.header-btns button:hover { background: rgba(4,16,30,0.4); }

.status-bar { display: flex; align-items: center; gap: 8px; padding: 8px 16px; border-bottom: 1px solid var(--border); font-size: 12px; color: var(--text-dim); flex-shrink: 0; font-family: var(--font-mono); }
.status-dot { width: 8px; height: 8px; border-radius: 50%; }
.status-dot.ready { background: var(--green); box-shadow: var(--glow-green); }
.status-dot.active { background: var(--red); box-shadow: var(--glow-red); animation: blink 1s infinite; }
.status-dot.disconnected { background: var(--text-muted); }
@keyframes blink { 0%,100% { opacity: 1; } 50% { opacity: 0.3; } }
.wake-tag { margin-left: auto; background: rgba(255,71,107,.12); color: var(--red); padding: 2px 9px; border-radius: 10px; font-size: 11px; font-weight: 600; border: 1px solid rgba(255,71,107,.2); }
.volume-bar { height: 3px; background: var(--bg-input); flex-shrink: 0; }
.volume-fill { height: 100%; background: var(--grad-primary); transition: width 0.1s; box-shadow: var(--glow-cyan-sm); }

.chat-messages { flex: 1; overflow-y: auto; padding: 14px; display: flex; flex-direction: column; gap: 10px; }
.empty { text-align: center; color: var(--text-muted); margin-top: 60px; font-size: 13.5px; line-height: 1.9; font-family: var(--font-mono); }
.msg { display: flex; flex-direction: column; gap: 3px; max-width: 85%; }
.msg.user { align-self: flex-end; align-items: flex-end; }
.msg.assistant { align-self: flex-start; align-items: flex-start; }
.bubble { padding: 10px 14px; border-radius: 14px; font-size: 14px; line-height: 1.55; word-break: break-word; white-space: pre-wrap; }
.msg.user .bubble { background: var(--grad-primary); color: #04101e; font-weight: 500; border-bottom-right-radius: 4px; }
.msg.assistant .bubble { background: var(--bg-elevated); color: var(--text); border: 1px solid var(--border); border-bottom-left-radius: 4px; }
.typing { color: var(--text-muted); font-style: italic; }
.time { font-size: 11px; color: var(--text-muted); font-family: var(--font-mono); }

.chat-input { display: flex; gap: 8px; padding: 12px; border-top: 1px solid var(--border); flex-shrink: 0; align-items: center; }
.file-upload-btn {
  width: 34px; height: 34px; border-radius: 50%; border: 1px solid var(--border-strong);
  background: var(--bg-input); color: var(--text-dim); cursor: pointer;
  display: flex; align-items: center; justify-content: center;
  transition: all 0.2s; flex-shrink: 0; font-size: 16px;
}
.file-upload-btn:hover { border-color: var(--cyan); color: var(--cyan); }
.mic-toggle {
  width: 38px; height: 38px; border-radius: 50%; border: 1px solid var(--border-strong);
  background: var(--bg-input); color: var(--cyan); cursor: pointer;
  display: flex; align-items: center; justify-content: center;
  transition: all 0.2s; flex-shrink: 0;
}
.mic-toggle:hover { box-shadow: var(--glow-cyan-sm); }
.mic-toggle.active { background: var(--red); color: #fff; border-color: var(--red); box-shadow: var(--glow-red); }
.chat-input input { flex: 1; border: 1px solid var(--border); border-radius: 10px; padding: 9px 13px; font-size: 14px; outline: none; background: var(--bg-input); color: var(--text); font-family: var(--font-mono); }
.chat-input input:focus { border-color: var(--cyan); box-shadow: var(--glow-cyan-sm); }
.chat-input input::placeholder { color: var(--text-muted); }
.send-btn { background: var(--grad-primary); color: #04101e; border: none; border-radius: 10px; padding: 9px 18px; cursor: pointer; font-size: 14px; font-weight: 700; white-space: nowrap; font-family: var(--font-mono); transition: box-shadow .15s; }
.send-btn:disabled { opacity: 0.4; cursor: not-allowed; }
.send-btn:hover:not(:disabled) { box-shadow: var(--glow-cyan); }
</style>
