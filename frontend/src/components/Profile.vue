<template>
  <div class="vd-page">
    <div class="profile-bento">
      <!-- Left: Account Profile & Password Security -->
      <section class="vd-card vd-card-pad">
        <div class="identity-banner">
          <div class="avatar-lg">{{ (username.charAt(0) || 'U').toUpperCase() }}</div>
          <div>
            <h2 class="id-name">{{ username || '操作员' }}</h2>
            <span class="vd-badge" :class="isAdmin ? 'vd-badge-success' : 'vd-badge-neutral'">
              {{ isAdmin ? '系统管理员 (ADMIN)' : '温室环控员 (OPERATOR)' }}
            </span>
          </div>
        </div>

        <form @submit.prevent="save" class="profile-form">
          <div class="vd-field">
            <label class="vd-label">登录用户名（不可变更）</label>
            <input :value="username" disabled class="vd-input mono" />
          </div>

          <div class="vd-field">
            <label class="vd-label">显示昵称</label>
            <input v-model="form.nickname" class="vd-input" placeholder="输入新的显示名称" />
          </div>

          <div class="divider-line"><span>安全密码变更（留空则保持原密码）</span></div>

          <div class="vd-field">
            <label class="vd-label">当前旧密码</label>
            <input
              v-model="form.oldPassword"
              type="password"
              class="vd-input"
              placeholder="修改密码时需校验旧密码"
            />
            <span v-if="errors.oldPassword" class="err-txt">{{ errors.oldPassword }}</span>
          </div>

          <div class="vd-field">
            <label class="vd-label">新登录密码</label>
            <input
              v-model="form.newPassword"
              type="password"
              class="vd-input"
              placeholder="至少8位，含大小写字母与数字"
            />
            <span v-if="errors.newPassword" class="err-txt">{{ errors.newPassword }}</span>
          </div>

          <div class="vd-field">
            <label class="vd-label">确认新密码</label>
            <input
              v-model="form.confirmPassword"
              type="password"
              class="vd-input"
              placeholder="再次输入新密码"
            />
            <span v-if="errors.confirmPassword" class="err-txt">{{ errors.confirmPassword }}</span>
          </div>

          <button type="submit" class="vd-btn vd-btn-primary vd-btn-lg" :disabled="loading">
            {{ loading ? '正在保存...' : '保存账户资料' }}
          </button>
        </form>
      </section>

      <!-- Right Stack: Face ID Registry + Alert Notification Channels -->
      <div class="right-stack">
        <!-- 1. Face Biometric Management -->
        <section class="vd-card vd-card-pad">
          <div class="vd-card-header">
            <div>
              <div class="vd-card-title">
                <UiIcon name="face" :size="17" />
                <span>人脸生物特征库</span>
              </div>
              <div class="vd-card-sub">录入活体人脸特征向量，用于免密刷脸鉴权登录</div>
            </div>
            <button
              class="vd-btn vd-btn-sm"
              :class="regMode ? 'vd-btn-secondary' : 'vd-btn-primary'"
              @click="regMode = !regMode"
            >
              <UiIcon :name="regMode ? 'close' : 'plus'" :size="14" />
              <span>{{ regMode ? '收起录入' : '录入新人脸' }}</span>
            </button>
          </div>

          <div v-if="regMode" class="face-reg-box">
            <div class="reg-camera" @click="captureAndRegister">
              <video ref="regVideoRef" autoplay playsinline muted></video>
              <canvas ref="regCanvasRef" style="display: none"></canvas>
              <div v-if="regCameraError" class="cam-overlay err">{{ regCameraError }}（点击重试）</div>
              <div v-else-if="!regCameraReady" class="cam-overlay">点击启用摄像头</div>
            </div>

            <div class="reg-inputs">
              <input v-model="regName" class="vd-input" placeholder="关联账号/人员姓名 (必填)" />
              <input v-model="regAge" type="number" class="vd-input num" placeholder="年龄 (可选)" />
            </div>

            <div class="reg-btns">
              <button type="button" class="vd-btn vd-btn-primary" @click="captureAndRegister">
                抓拍并提取特征入库
              </button>
              <label class="vd-btn vd-btn-secondary">
                <span>上传人像照片</span>
                <input type="file" accept="image/*" hidden @change="onRegFileSelect" />
              </label>
            </div>
          </div>

          <div v-if="faces.length" class="item-list">
            <div v-for="face in faces" :key="face.faceId" class="list-row">
              <div class="row-left">
                <div class="mini-avatar"><UiIcon name="user" :size="15" /></div>
                <div>
                  <strong>{{ face.username }}</strong>
                  <span v-if="face.age" class="sub-tag">{{ face.age }} 岁</span>
                  <div class="mono row-sub">{{ formatTime(face.createTime) }}</div>
                </div>
              </div>
              <button class="vd-btn vd-btn-danger vd-btn-sm" @click="deleteFace(face.faceId)">
                注销特征
              </button>
            </div>
          </div>
          <div v-else class="vd-empty" style="padding: 24px 0">暂未录入人脸生物特征</div>
        </section>

        <!-- 2. Alert Notification Subscriptions -->
        <section class="vd-card vd-card-pad">
          <div class="vd-card-header">
            <div>
              <div class="vd-card-title">
                <UiIcon name="bell" :size="17" />
                <span>越界告警通知订阅</span>
              </div>
              <div class="vd-card-sub">环境指标越界触发告警时，自动异步推送至邮箱或 Webhook</div>
            </div>
          </div>

          <form @submit.prevent="addNotif" class="notif-add-bar">
            <select v-model="newNotif.type" class="vd-select">
              <option value="email">SMTP 邮件</option>
              <option value="webhook">HTTP Webhook</option>
            </select>
            <input
              v-model="newNotif.target"
              class="vd-input mono"
              :placeholder="newNotif.type === 'email' ? '填写接收告警的邮箱地址' : 'https://hooks.example.com/...'"
              required
            />
            <button type="submit" class="vd-btn vd-btn-primary">添加渠道</button>
          </form>

          <div v-if="notifications.length" class="item-list" style="margin-top: 14px">
            <div v-for="n in notifications" :key="n.id" class="list-row">
              <div class="row-left">
                <span class="vd-badge" :class="n.type === 'email' ? 'vd-badge-info' : 'vd-badge-neutral'">
                  {{ n.type === 'email' ? '邮件' : 'Webhook' }}
                </span>
                <span class="mono target-txt">{{ n.target }}</span>
              </div>
              <div class="row-actions">
                <button
                  class="vd-btn vd-btn-sm"
                  :class="n.enable ? 'vd-btn-soft' : 'vd-btn-secondary'"
                  @click="toggleNotif(n)"
                >
                  {{ n.enable ? '推送中' : '已暂停' }}
                </button>
                <button class="vd-btn vd-btn-danger vd-btn-sm" @click="deleteNotif(n.id)">
                  删除
                </button>
              </div>
            </div>
          </div>
          <div v-else class="vd-empty" style="padding: 24px 0">暂未配置外部告警推送渠道</div>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import {
  updateProfile,
  registerFace,
  getFaceList,
  removeFace as removeFaceApi,
  getNotificationConfigs,
  saveNotificationConfig,
  deleteNotificationConfig
} from '../api.js'
import UiIcon from './UiIcon.vue'
import { useToast } from '../composables/useToast.js'

const toast = useToast()
const username = ref('')
const isAdmin = computed(() => localStorage.getItem('role') === 'admin')

const form = ref({ nickname: '', oldPassword: '', newPassword: '', confirmPassword: '' })
const loading = ref(false)
const errors = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })

// ---- Face Management ----
const faces = ref([])
const regMode = ref(false)
const regName = ref('')
const regAge = ref('')
const regCameraReady = ref(false)
const regCameraError = ref('')
const regVideoRef = ref(null)
const regCanvasRef = ref(null)
let regStream = null

function formatTime(t) {
  if (!t) return '--'
  return String(t).replace('T', ' ').substring(0, 19)
}

async function initRegCamera() {
  stopRegCamera()
  if (!window.isSecureContext || !navigator.mediaDevices?.getUserMedia) {
    regCameraError.value = '摄像头需要 HTTPS 或 localhost 安全上下文'
    return
  }
  try {
    regStream = await navigator.mediaDevices.getUserMedia({
      video: { width: { ideal: 640 }, height: { ideal: 480 }, facingMode: 'user' }
    })
    if (regVideoRef.value) {
      regVideoRef.value.srcObject = regStream
      regCameraReady.value = true
      regCameraError.value = ''
    }
  } catch {
    regCameraError.value = '未检测到可用摄像头'
  }
}

function stopRegCamera() {
  if (regStream) {
    regStream.getTracks().forEach(t => t.stop())
    regStream = null
    regCameraReady.value = false
  }
}

async function captureAndRegister() {
  if (!regCameraReady.value) {
    await initRegCamera()
    return
  }
  if (!regName.value.trim()) {
    toast.info('请先填写关联人员姓名')
    return
  }
  const v = regVideoRef.value
  const c = regCanvasRef.value
  if (!v || !c) return
  c.width = v.videoWidth || 640
  c.height = v.videoHeight || 480
  c.getContext('2d').drawImage(v, 0, 0)
  const file = await new Promise(resolve =>
    c.toBlob(b => resolve(b ? new File([b], 'face.jpg', { type: 'image/jpeg' }) : null), 'image/jpeg', 0.85)
  )
  if (file) await submitRegisterFace(file)
}

function onRegFileSelect(e) {
  const file = e.target.files[0]
  e.target.value = ''
  if (!file) return
  if (!regName.value.trim()) {
    toast.info('请先填写关联人员姓名再上传照片')
    return
  }
  submitRegisterFace(file)
}

async function submitRegisterFace(file) {
  try {
    const res = await registerFace(file, regName.value.trim(), regAge.value ? parseInt(regAge.value) : undefined)
    if (res.code === 200 || res.code === 0) {
      toast.success('人脸特征注册成功')
      regName.value = ''
      regAge.value = ''
      regMode.value = false
      await loadFaces()
    } else {
      toast.error(res.message || '人脸注册失败')
    }
  } catch (e) {
    toast.error(e.message || '人脸注册失败')
  }
}

async function loadFaces() {
  try {
    const res = await getFaceList()
    faces.value = res?.data || []
  } catch {}
}

async function deleteFace(faceId) {
  try {
    await removeFaceApi(faceId)
    toast.info('已注销人脸特征记录')
    await loadFaces()
  } catch (e) {
    toast.error(e.message || '删除失败')
  }
}

watch(regMode, val => {
  if (val) {
    if (!regName.value) regName.value = username.value
    initRegCamera()
  } else {
    stopRegCamera()
  }
})

// ---- Alert Notifications ----
const notifications = ref([])
const newNotif = ref({ type: 'email', target: '' })

async function loadNotifications() {
  try {
    const res = await getNotificationConfigs()
    notifications.value = res?.data || []
  } catch {}
}

async function addNotif() {
  if (!newNotif.value.target.trim()) return
  try {
    await saveNotificationConfig({
      type: newNotif.value.type,
      target: newNotif.value.target.trim(),
      enable: true
    })
    newNotif.value.target = ''
    toast.success('告警推送渠道已添加')
    await loadNotifications()
  } catch (e) {
    toast.error(e.message || '添加失败')
  }
}

async function toggleNotif(n) {
  try {
    await saveNotificationConfig({ id: n.id, type: n.type, target: n.target, enable: !n.enable })
    await loadNotifications()
  } catch (e) {
    toast.error(e.message)
  }
}

async function deleteNotif(id) {
  try {
    await deleteNotificationConfig(id)
    toast.info('已移除告警通知配置')
    await loadNotifications()
  } catch (e) {
    toast.error(e.message)
  }
}

// ---- Password & Profile Save ----
function validatePassword(pwd) {
  if (!pwd) return ''
  if (pwd.length < 8) return '新密码长度至少 8 位'
  if (!/[a-z]/.test(pwd)) return '需包含小写字母'
  if (!/[A-Z]/.test(pwd)) return '需包含大写字母'
  if (!/[0-9]/.test(pwd)) return '需包含数字'
  return ''
}

function validateForm() {
  errors.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  let ok = true
  if (form.value.newPassword && !form.value.oldPassword) {
    errors.value.oldPassword = '修改密码必须输入当前旧密码'
    ok = false
  }
  const pe = validatePassword(form.value.newPassword)
  if (pe) {
    errors.value.newPassword = pe
    ok = false
  }
  if (form.value.newPassword !== form.value.confirmPassword) {
    errors.value.confirmPassword = '两次输入的新密码不一致'
    ok = false
  }
  return ok
}

async function save() {
  if (!validateForm()) return
  const body = {}
  if (form.value.nickname.trim()) body.nickname = form.value.nickname.trim()
  if (form.value.newPassword) {
    body.oldPassword = form.value.oldPassword
    body.newPassword = form.value.newPassword
  }
  if (!Object.keys(body).length) {
    toast.info('未检测到需要保存的变更')
    return
  }
  loading.value = true
  try {
    const res = await updateProfile(body)
    if (res.success) {
      toast.success('个人资料更新成功')
      if (body.nickname) {
        localStorage.setItem('username', body.nickname)
        username.value = body.nickname
      }
      form.value = { nickname: '', oldPassword: '', newPassword: '', confirmPassword: '' }
    } else {
      toast.error(res.message || '保存失败')
    }
  } catch (e) {
    toast.error(e.message || '保存失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  username.value = localStorage.getItem('username') || ''
  loadFaces()
  loadNotifications()
})

onUnmounted(stopRegCamera)
</script>

<style scoped>
.profile-bento {
  display: grid;
  grid-template-columns: minmax(340px, 0.95fr) minmax(380px, 1.25fr);
  gap: 20px;
  align-items: start;
}

.identity-banner {
  display: flex;
  align-items: center;
  gap: 15px;
  padding-bottom: 18px;
  margin-bottom: 18px;
  border-bottom: 1px solid var(--border-subtle);
}

.avatar-lg {
  width: 54px;
  height: 54px;
  border-radius: 14px;
  background: var(--accent);
  color: var(--text-inverse);
  font-size: 22px;
  font-weight: 800;
  display: grid;
  place-items: center;
}

.id-name {
  font-size: 18px;
  font-weight: 750;
  margin-bottom: 4px;
}

.profile-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.divider-line {
  margin: 6px 0 2px;
  padding-top: 12px;
  border-top: 1px solid var(--border-subtle);
  font-size: 12px;
  font-weight: 600;
  color: var(--text-tertiary);
}

.err-txt {
  font-size: 12px;
  color: var(--c-danger);
}

.right-stack {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.face-reg-box {
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-canvas);
  border: 1px solid var(--border-subtle);
  margin-bottom: 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.reg-camera {
  position: relative;
  aspect-ratio: 16 / 10;
  max-height: 210px;
  border-radius: 10px;
  background: #0d1511;
  overflow: hidden;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
}

.reg-camera video {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cam-overlay {
  position: absolute;
  color: rgba(240, 245, 242, 0.78);
  font-size: 13px;
}

.cam-overlay.err {
  color: #f48fb1;
}

.reg-inputs {
  display: grid;
  grid-template-columns: 1.6fr 1fr;
  gap: 8px;
}

.reg-btns {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.notif-add-bar {
  display: grid;
  grid-template-columns: 140px 1fr auto;
  gap: 8px;
}

.item-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.list-row {
  padding: 11px 14px;
  border-radius: 10px;
  background: var(--bg-canvas);
  border: 1px solid var(--border-subtle);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.row-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.mini-avatar {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: var(--accent-soft);
  color: var(--accent);
  display: grid;
  place-items: center;
}

.sub-tag {
  margin-left: 8px;
  font-size: 12px;
  color: var(--text-tertiary);
}

.row-sub {
  font-size: 11.5px;
  color: var(--text-tertiary);
}

.target-txt {
  font-size: 12.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row-actions {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}

@media (max-width: 960px) {
  .profile-bento {
    grid-template-columns: 1fr;
  }
  .notif-add-bar {
    grid-template-columns: 1fr;
  }
}
</style>
