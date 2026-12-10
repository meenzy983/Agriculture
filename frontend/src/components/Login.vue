<template>
  <div class="auth-layout">
    <!-- Left Architectural Botanical Showcase -->
    <aside class="auth-showcase">
      <svg class="contour-bg" viewBox="0 0 800 900" fill="none" aria-hidden="true">
        <path d="M-80 220 C 160 120, 420 340, 860 140" stroke="rgba(255,255,255,0.08)" stroke-width="1.5" />
        <path d="M-80 380 C 200 260, 460 480, 860 300" stroke="rgba(255,255,255,0.07)" stroke-width="1.5" />
        <path d="M-80 540 C 240 420, 500 640, 860 460" stroke="rgba(255,255,255,0.06)" stroke-width="1.5" />
        <path d="M-80 700 C 260 580, 540 780, 860 620" stroke="rgba(255,255,255,0.05)" stroke-width="1.5" />
      </svg>

      <div class="showcase-brand">
        <div class="showcase-logo">
          <UiIcon name="leaf" :size="20" :strokeWidth="2.2" />
        </div>
        <span>VERDANT ATELIER</span>
      </div>

      <div class="showcase-main">
        <span class="showcase-kicker">CONTROLLED-ENVIRONMENT AGRICULTURE</span>
        <h1>智慧温室<br />精密环境控制平台</h1>
        <p>
          集多舱室实时遥测、防抖滞回自动化策略、活体生物特征鉴权与内置农艺智能体于一体的现代化设施农业作业中枢。
        </p>

        <div class="feature-pillars">
          <div class="pillar">
            <UiIcon name="activity" :size="18" />
            <div>
              <strong>秒级遥测与多维建模</strong>
              <span>温湿度、光照与土壤含水率实时追踪与跨周期对比</span>
            </div>
          </div>
          <div class="pillar">
            <UiIcon name="workflow" :size="18" />
            <div>
              <strong>闭环联动与阈值防护</strong>
              <span>支持持续防抖、滞回区间控制与多渠道越界告警</span>
            </div>
          </div>
          <div class="pillar">
            <UiIcon name="face" :size="18" />
            <div>
              <strong>活体人脸与离线语音协同</strong>
              <span>本地视觉特征鉴权与唤醒词语音交互无缝衔接</span>
            </div>
          </div>
        </div>
      </div>

      <div class="showcase-foot">
        <span>Architecture v2.0 · Lightweight Single-Node Stack</span>
      </div>
    </aside>

    <!-- Right Authentication Console -->
    <main class="auth-console">
      <div class="auth-top-tools">
        <button class="vd-btn vd-btn-ghost vd-btn-sm" @click="toggleTheme">
          <UiIcon :name="theme === 'light' ? 'moon' : 'sun'" :size="15" />
          <span>{{ theme === 'light' ? '夜巡深色' : '晨曦浅色' }}</span>
        </button>
      </div>

      <div class="auth-box">
        <div class="auth-header">
          <h2>{{ modeTitle }}</h2>
          <p>{{ modeSubtitle }}</p>
        </div>

        <div v-if="mode !== 'forgot'" class="vd-segmented auth-tabs">
          <button type="button" :class="{ active: mode === 'account' }" @click="mode = 'account'">
            账号登录
          </button>
          <button type="button" :class="{ active: mode === 'face' }" @click="mode = 'face'">
            人脸识别
          </button>
          <button type="button" :class="{ active: mode === 'register' }" @click="mode = 'register'">
            注册账号
          </button>
        </div>

        <!-- 1. Account Password Login -->
        <form v-if="mode === 'account'" @submit.prevent="handleAccountLogin" class="auth-form">
          <div class="vd-field">
            <label class="vd-label">用户名</label>
            <input v-model="loginForm.username" class="vd-input" placeholder="请输入账号名称" autocomplete="username" />
          </div>
          <div class="vd-field">
            <div class="label-split">
              <label class="vd-label">登录密码</label>
              <button type="button" class="text-link" @click="mode = 'forgot'">忘记密码？</button>
            </div>
            <input
              v-model="loginForm.password"
              type="password"
              class="vd-input"
              placeholder="请输入密码"
              autocomplete="current-password"
            />
          </div>
          <button type="submit" class="vd-btn vd-btn-primary vd-btn-lg full-btn" :disabled="loading">
            {{ loading ? '正在验证身份...' : '登录环控平台' }}
          </button>
        </form>

        <!-- 2. Forgot Password -->
        <form v-if="mode === 'forgot'" @submit.prevent="handleResetRequest" class="auth-form">
          <div class="vd-field">
            <label class="vd-label">注册邮箱</label>
            <input v-model="forgotForm.email" type="email" class="vd-input" placeholder="name@example.com" />
          </div>
          <div class="vd-field">
            <label class="vd-label">邮箱验证码</label>
            <div class="code-row">
              <input v-model="forgotForm.code" class="vd-input mono" placeholder="6位数字验证码" />
              <button
                type="button"
                class="vd-btn vd-btn-secondary"
                :disabled="codeCountdown > 0"
                @click="requestSendCode('sendForgot')"
              >
                {{ codeCountdown > 0 ? `${codeCountdown}s 后重发` : '获取验证码' }}
              </button>
            </div>
          </div>
          <div class="vd-field">
            <label class="vd-label">设置新密码</label>
            <input
              v-model="forgotForm.newPassword"
              type="password"
              class="vd-input"
              placeholder="至少8位，含大小写字母与数字"
            />
          </div>
          <button type="submit" class="vd-btn vd-btn-primary vd-btn-lg full-btn" :disabled="loading">
            {{ loading ? '正在重置...' : '确认重置密码' }}
          </button>
          <button type="button" class="vd-btn vd-btn-ghost full-btn" @click="mode = 'account'">
            返回账号登录
          </button>
        </form>

        <!-- 3. Account Registration -->
        <form v-if="mode === 'register'" @submit.prevent="requestRegister" class="auth-form">
          <div class="vd-field">
            <label class="vd-label">用户名</label>
            <input v-model="regForm.username" class="vd-input" placeholder="设置登录用户名" />
          </div>
          <div class="vd-field">
            <label class="vd-label">电子邮箱</label>
            <input v-model="regForm.email" type="email" class="vd-input" placeholder="用于接收验证码与告警通知" />
          </div>
          <div class="vd-field">
            <label class="vd-label">邮箱验证码</label>
            <div class="code-row">
              <input v-model="regForm.code" class="vd-input mono" placeholder="6位验证码" />
              <button
                type="button"
                class="vd-btn vd-btn-secondary"
                :disabled="codeCountdown > 0"
                @click="requestSendCode('sendCode')"
              >
                {{ codeCountdown > 0 ? `${codeCountdown}s 后重发` : '发送验证码' }}
              </button>
            </div>
          </div>
          <div class="two-cols">
            <div class="vd-field">
              <label class="vd-label">登录密码</label>
              <input v-model="regForm.password" type="password" class="vd-input" placeholder="8位+大小写+数字" />
            </div>
            <div class="vd-field">
              <label class="vd-label">确认密码</label>
              <input v-model="regForm.confirmPassword" type="password" class="vd-input" placeholder="再次输入密码" />
            </div>
          </div>
          <button type="submit" class="vd-btn vd-btn-primary vd-btn-lg full-btn" :disabled="loading">
            {{ loading ? '正在创建账号...' : '完成注册' }}
          </button>
        </form>

        <!-- 4. Biometric Face Login -->
        <div v-if="mode === 'face'" class="face-panel">
          <div class="camera-stage" @click="faceLogin">
            <video ref="videoRef" autoplay playsinline muted></video>
            <canvas ref="canvasRef" style="display: none"></canvas>
            <div class="reticle-frame"></div>
            <div v-if="cameraError" class="camera-prompt error">
              <UiIcon name="alert" :size="20" />
              <span>{{ cameraError }}（点击重试）</span>
            </div>
            <div v-else-if="!cameraReady" class="camera-prompt">
              <UiIcon name="face" :size="24" />
              <span>点击启动摄像头采集活体图像</span>
            </div>
          </div>

          <div class="face-actions">
            <button
              type="button"
              class="vd-btn vd-btn-primary vd-btn-lg"
              :disabled="loading"
              @click="faceLogin"
            >
              <UiIcon name="face" :size="17" />
              <span>{{ loading ? '活体与特征比对中...' : (cameraReady ? '抓拍并验证登录' : '启动摄像头') }}</span>
            </button>

            <label class="vd-btn vd-btn-secondary">
              <span>上传照片识别</span>
              <input type="file" accept="image/*" hidden @change="onFileSelect" />
            </label>
          </div>
        </div>

        <div v-if="message" class="inline-feedback" :class="msgType">
          <UiIcon :name="msgType === 'success' ? 'check' : 'alert'" :size="15" />
          <span>{{ message }}</span>
        </div>
      </div>
    </main>

    <!-- Graphic Captcha Verification Modal -->
    <div v-if="captchaModal.show" class="vd-modal-backdrop" @click.self="closeCaptchaModal">
      <div class="vd-modal captcha-dialog">
        <h3 class="vd-modal-title">人机安全校验</h3>
        <p class="vd-modal-desc">请输入下方图形中的 4 位字符，点击图片可刷新</p>
        <div class="captcha-preview-row">
          <img
            v-if="captchaImage"
            :src="captchaImage"
            alt="验证码"
            class="captcha-img"
            @click="refreshCaptcha"
            title="点击刷新验证码"
          />
          <button type="button" class="vd-btn vd-btn-ghost vd-btn-sm" @click="refreshCaptcha">
            <UiIcon name="refresh" :size="15" />
            <span>换一张</span>
          </button>
        </div>
        <input
          ref="captchaInputRef"
          v-model="captchaInput"
          class="vd-input mono captcha-inp"
          placeholder="输入 4 位验证码"
          maxlength="6"
          @keyup.enter="confirmCaptcha"
        />
        <div class="captcha-btns">
          <button type="button" class="vd-btn vd-btn-secondary" @click="closeCaptchaModal">取消</button>
          <button type="button" class="vd-btn vd-btn-primary" @click="confirmCaptcha">确认提交</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import {
  loginFace,
  sendCodeWithCaptcha,
  loginAccount,
  registerAccount,
  resetPassword,
  getCaptcha
} from '../api.js'
import UiIcon from './UiIcon.vue'
import { useTheme } from '../composables/useTheme.js'

const router = useRouter()
const route = useRoute()
const { theme, toggleTheme } = useTheme()

const mode = ref('account')
const loading = ref(false)
const message = ref('')
const msgType = ref('info')

const cameraReady = ref(false)
const cameraError = ref('')
const codeCountdown = ref(0)
let videoStream = null
let countdownTimer = null

const videoRef = ref(null)
const canvasRef = ref(null)
const captchaInputRef = ref(null)

const loginForm = ref({ username: '', password: '' })
const regForm = ref({ username: '', email: '', code: '', password: '', confirmPassword: '' })
const forgotForm = ref({ email: '', code: '', newPassword: '' })

const captchaModal = ref({ show: false, action: '' })
const captchaId = ref('')
const captchaImage = ref('')
const captchaInput = ref('')

const modeTitle = computed(() => ({
  account: '欢迎登录系统',
  face: '人脸生物特征鉴权',
  register: '创建操作员账号',
  forgot: '找回登录密码'
}[mode.value]))

const modeSubtitle = computed(() => ({
  account: '使用系统分配的操作员或管理员凭据进入工作台',
  face: '请正视摄像头完成 MTCNN 检测、活体校验与特征比对',
  register: '绑定有效电子邮箱以接收安全校验码及告警通知',
  forgot: '验证注册邮箱后即可重新设定高强度登录密码'
}[mode.value]))

function showMessage(text, type = 'info') {
  message.value = text
  msgType.value = type
}

async function refreshCaptcha() {
  try {
    const res = await getCaptcha()
    if (res.code === 200 && res.data) {
      captchaId.value = res.data.captchaId
      captchaImage.value = res.data.image
      captchaInput.value = ''
    }
  } catch {}
}

function showCaptchaModal(action) {
  captchaModal.value = { show: true, action }
  captchaInput.value = ''
  refreshCaptcha()
  nextTick(() => captchaInputRef.value?.focus())
}

function closeCaptchaModal() {
  captchaModal.value = { show: false, action: '' }
}

async function confirmCaptcha() {
  if (!captchaInput.value.trim()) {
    showMessage('请先填写图形验证码', 'error')
    return
  }
  const action = captchaModal.value.action
  closeCaptchaModal()
  if (action === 'login') await doAccountLogin()
  else if (action === 'register') await doRegisterSubmit()
  else if (action === 'sendCode') await doSendCode(regForm.value.email)
  else if (action === 'sendForgot') await doSendCode(forgotForm.value.email)
}

function handleAccountLogin() {
  if (!loginForm.value.username || !loginForm.value.password) {
    showMessage('请输入用户名与密码', 'error')
    return
  }
  message.value = ''
  showCaptchaModal('login')
}

function requestSendCode(action) {
  const email = action === 'sendCode' ? regForm.value.email : forgotForm.value.email
  if (!email) {
    showMessage('请先填写电子邮箱地址', 'error')
    return
  }
  showCaptchaModal(action)
}

function requestRegister() {
  const { username, email, code, password, confirmPassword } = regForm.value
  if (!username || !email || !code || !password) {
    showMessage('请完整填写所有注册字段', 'error')
    return
  }
  if (password !== confirmPassword) {
    showMessage('两次输入的密码不一致', 'error')
    return
  }
  showCaptchaModal('register')
}

async function doAccountLogin() {
  loading.value = true
  try {
    const res = await loginAccount(
      loginForm.value.username.trim(),
      loginForm.value.password,
      captchaId.value,
      captchaInput.value.trim()
    )
    if (res.success) {
      localStorage.setItem('token', res.token)
      localStorage.setItem('username', res.username)
      localStorage.setItem('userId', res.userId || '')
      localStorage.setItem('role', res.role || 'user')
      const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/home'
      router.push(redirect)
    } else {
      showMessage(res.message || '账号或密码错误', 'error')
    }
  } catch (e) {
    showMessage(e.message || '登录请求失败', 'error')
  } finally {
    loading.value = false
  }
}

async function doSendCode(email) {
  try {
    const res = await sendCodeWithCaptcha(email.trim(), captchaId.value, captchaInput.value.trim())
    if (res.code === 200 || res.success) {
      showMessage('邮箱验证码已发送，请在 5 分钟内查收', 'success')
      codeCountdown.value = 60
      if (countdownTimer) clearInterval(countdownTimer)
      countdownTimer = setInterval(() => {
        codeCountdown.value--
        if (codeCountdown.value <= 0) clearInterval(countdownTimer)
      }, 1000)
    } else {
      showMessage(res.message || '验证码发送失败', 'error')
    }
  } catch (e) {
    showMessage(e.message || '验证码发送失败', 'error')
  }
}

async function doRegisterSubmit() {
  const { username, email, code, password } = regForm.value
  loading.value = true
  try {
    const res = await registerAccount(
      username.trim(),
      email.trim(),
      password,
      username.trim(),
      code.trim(),
      captchaId.value,
      captchaInput.value.trim()
    )
    if (res.success) {
      loginForm.value.username = username.trim()
      regForm.value = { username: '', email: '', code: '', password: '', confirmPassword: '' }
      mode.value = 'account'
      showMessage('账号注册成功，请登录', 'success')
    } else {
      showMessage(res.message || '注册失败', 'error')
    }
  } catch (e) {
    showMessage(e.message || '注册失败', 'error')
  } finally {
    loading.value = false
  }
}

async function handleResetRequest() {
  const { email, code, newPassword } = forgotForm.value
  if (!email || !code || !newPassword) {
    showMessage('请填写邮箱、验证码及新密码', 'error')
    return
  }
  loading.value = true
  try {
    const res = await resetPassword(email.trim(), code.trim(), newPassword)
    if (res.success) {
      forgotForm.value = { email: '', code: '', newPassword: '' }
      mode.value = 'account'
      showMessage('密码重置成功，请使用新密码登录', 'success')
    } else {
      showMessage(res.message || '重置失败', 'error')
    }
  } catch (e) {
    showMessage(e.message || '重置失败', 'error')
  } finally {
    loading.value = false
  }
}

// ---- Camera & Face Login ----
async function initCamera() {
  if (!window.isSecureContext) {
    cameraError.value = '摄像头访问需要 HTTPS 或 localhost 安全上下文'
    return
  }
  if (!navigator.mediaDevices?.getUserMedia) {
    cameraError.value = '当前浏览器不支持摄像头调用'
    return
  }
  stopCamera()
  try {
    videoStream = await navigator.mediaDevices.getUserMedia({
      video: { width: { ideal: 640 }, height: { ideal: 480 }, facingMode: 'user' }
    })
    if (videoRef.value) {
      videoRef.value.srcObject = videoStream
      cameraReady.value = true
      cameraError.value = ''
    }
  } catch (e) {
    cameraError.value = e.name === 'NotAllowedError' ? '摄像头权限已被浏览器拦截' : '未检测到可用摄像头'
  }
}

function stopCamera() {
  if (videoStream) {
    videoStream.getTracks().forEach(t => t.stop())
    videoStream = null
    cameraReady.value = false
  }
}

async function capturePhoto() {
  if (!videoRef.value || !canvasRef.value) return null
  const v = videoRef.value
  const c = canvasRef.value
  c.width = v.videoWidth || 640
  c.height = v.videoHeight || 480
  c.getContext('2d').drawImage(v, 0, 0)
  return new Promise(resolve =>
    c.toBlob(b => resolve(b ? new File([b], 'face.jpg', { type: 'image/jpeg' }) : null), 'image/jpeg', 0.85)
  )
}

async function submitFaceFile(file) {
  loading.value = true
  message.value = ''
  try {
    const res = await loginFace(file)
    if ((res.code === 0 || res.code === 200 || res.success) && res.data) {
      localStorage.setItem('token', res.data.token)
      localStorage.setItem('username', res.data.username)
      localStorage.setItem('faceId', res.data.faceId || '')
      localStorage.setItem('role', res.data.role || 'user')
      router.push('/home')
    } else {
      showMessage(res.message || '人脸未匹配或未通过活体检测', 'error')
    }
  } catch (e) {
    showMessage(e.message || '人脸识别失败', 'error')
  } finally {
    loading.value = false
  }
}

async function faceLogin() {
  if (!cameraReady.value) {
    await initCamera()
    return
  }
  const file = await capturePhoto()
  if (!file) {
    showMessage('图像抓拍失败，请重试', 'error')
    return
  }
  await submitFaceFile(file)
}

function onFileSelect(e) {
  const file = e.target.files[0]
  if (file) submitFaceFile(file)
  e.target.value = ''
}

watch(mode, (val) => {
  message.value = ''
  if (val === 'face') initCamera()
  else stopCamera()
})

onMounted(() => {
  if (mode.value === 'face') initCamera()
})

onUnmounted(() => {
  stopCamera()
  if (countdownTimer) clearInterval(countdownTimer)
})
</script>

<style scoped>
.auth-layout {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(400px, 1.08fr) minmax(380px, 1fr);
  background: var(--bg-surface);
}

.auth-showcase {
  position: relative;
  overflow: hidden;
  padding: 44px 52px;
  background: linear-gradient(155deg, #0d2319 0%, #143526 55%, #0c1d15 100%);
  color: #f0f5f2;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.contour-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}

.showcase-brand {
  position: relative;
  display: flex;
  align-items: center;
  gap: 11px;
  font-size: 14px;
  font-weight: 800;
  letter-spacing: 0.1em;
}

.showcase-logo {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: rgba(52, 179, 126, 0.22);
  border: 1px solid rgba(52, 179, 126, 0.4);
  color: #5ee2a8;
  display: grid;
  place-items: center;
}

.showcase-main {
  position: relative;
  max-width: 500px;
  margin: 40px 0;
}

.showcase-kicker {
  display: inline-block;
  font-family: var(--font-mono);
  font-size: 11.5px;
  letter-spacing: 0.14em;
  color: #6ee2b0;
  margin-bottom: 14px;
}

.showcase-main h1 {
  font-size: clamp(2rem, 3.2vw, 2.75rem);
  font-weight: 800;
  line-height: 1.16;
  letter-spacing: -0.025em;
  margin-bottom: 16px;
}

.showcase-main > p {
  font-size: 14.5px;
  line-height: 1.7;
  color: rgba(240, 245, 242, 0.74);
  margin-bottom: 34px;
}

.feature-pillars {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.pillar {
  display: flex;
  align-items: flex-start;
  gap: 13px;
  padding: 14px 16px;
  border-radius: 13px;
  background: rgba(255, 255, 255, 0.045);
  border: 1px solid rgba(255, 255, 255, 0.08);
  color: #6ee2b0;
}

.pillar strong {
  display: block;
  font-size: 13.5px;
  color: #ffffff;
  margin-bottom: 2px;
}

.pillar span {
  display: block;
  font-size: 12.5px;
  color: rgba(240, 245, 242, 0.65);
}

.showcase-foot {
  position: relative;
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: rgba(240, 245, 242, 0.45);
}

/* ---- Right Console ---- */
.auth-console {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 36px 28px;
  background: var(--bg-canvas);
}

.auth-top-tools {
  position: absolute;
  top: 20px;
  right: 24px;
}

.auth-box {
  width: 100%;
  max-width: 420px;
  background: var(--bg-surface);
  border: 1px solid var(--border-subtle);
  border-radius: var(--radius-lg);
  padding: 34px 32px;
  box-shadow: var(--shadow-md);
}

.auth-header {
  margin-bottom: 22px;
}

.auth-header h2 {
  font-size: 22px;
  font-weight: 750;
  letter-spacing: -0.02em;
  color: var(--text-primary);
}

.auth-header p {
  font-size: 13px;
  color: var(--text-secondary);
  margin-top: 4px;
}

.auth-tabs {
  width: 100%;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  margin-bottom: 22px;
}

.auth-tabs button {
  justify-content: center;
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.label-split {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.text-link {
  font-size: 12px;
  font-weight: 600;
  color: var(--accent);
}
.text-link:hover {
  text-decoration: underline;
}

.code-row {
  display: flex;
  gap: 8px;
}
.code-row input {
  flex: 1;
}

.two-cols {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.full-btn {
  width: 100%;
  margin-top: 4px;
}

/* ---- Face Biometric Stage ---- */
.face-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.camera-stage {
  position: relative;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-md);
  background: #0d1511;
  border: 1px solid var(--border-strong);
  overflow: hidden;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
}

.camera-stage video {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.reticle-frame {
  position: absolute;
  inset: 20px;
  border: 1.5px dashed rgba(52, 179, 126, 0.45);
  border-radius: 14px;
  pointer-events: none;
}

.camera-prompt {
  position: absolute;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  color: rgba(240, 245, 242, 0.78);
  font-size: 13px;
  text-align: center;
  padding: 0 20px;
}

.camera-prompt.error {
  color: #f48fb1;
}

.face-actions {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 8px;
}

.inline-feedback {
  margin-top: 16px;
  padding: 10px 13px;
  border-radius: var(--radius-sm);
  font-size: 13px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.inline-feedback.success {
  background: var(--c-success-soft);
  color: var(--c-success);
}

.inline-feedback.error {
  background: var(--c-danger-soft);
  color: var(--c-danger);
}

.inline-feedback.info {
  background: var(--bg-subtle);
  color: var(--text-secondary);
}

/* ---- Captcha Dialog ---- */
.captcha-dialog {
  max-width: 360px;
}

.captcha-preview-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.captcha-img {
  height: 52px;
  border-radius: 8px;
  border: 1px solid var(--border-strong);
  cursor: pointer;
}

.captcha-inp {
  width: 100%;
  height: 40px;
  text-align: center;
  font-size: 16px;
  letter-spacing: 0.25em;
  text-transform: uppercase;
  margin-bottom: 18px;
}

.captcha-btns {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

@media (max-width: 900px) {
  .auth-layout {
    grid-template-columns: 1fr;
  }
  .auth-showcase {
    display: none;
  }
}
</style>
