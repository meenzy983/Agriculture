<template>
  <div class="profile-page nx-enter">
    <h2 class="nx-title">👤 个人资料</h2>

    <div class="profile-grid">
      <!-- 基本信息 -->
      <div class="nx-panel panel">
        <div class="nx-scanline"></div>
        <div class="profile-head">
          <div class="big-avatar">{{ (username.charAt(0) || 'U').toUpperCase() }}</div>
          <div>
            <div class="pf-name">{{ username || '用户' }}</div>
            <div class="pf-role">{{ isAdmin ? 'ADMIN' : 'SYSTEM OPERATOR' }}</div>
          </div>
        </div>
        <form @submit.prevent="save" class="form">
          <div class="field"><label>用户名</label><input :value="username" disabled class="nx-input" /></div>
          <div class="field"><label>昵称</label><input v-model="form.nickname" placeholder="新昵称" class="nx-input" /></div>
          <div class="field">
            <label>旧密码</label>
            <input v-model="form.oldPassword" type="password" placeholder="修改密码时必填" class="nx-input" :class="{ error: errors.oldPassword }" />
            <span class="error-msg" v-if="errors.oldPassword">{{ errors.oldPassword }}</span>
          </div>
          <div class="field">
            <label>新密码</label>
            <input v-model="form.newPassword" type="password" placeholder="8位+大小写+数字（留空不修改）" class="nx-input" :class="{ error: errors.newPassword }" />
            <span class="error-msg" v-if="errors.newPassword">{{ errors.newPassword }}</span>
          </div>
          <div class="field">
            <label>确认新密码</label>
            <input v-model="form.confirmPassword" type="password" placeholder="再次输入新密码" class="nx-input" :class="{ error: errors.confirmPassword }" />
            <span class="error-msg" v-if="errors.confirmPassword">{{ errors.confirmPassword }}</span>
          </div>
          <button class="nx-btn save-btn" :disabled="loading">{{ loading ? '保存中...' : '保存修改' }}</button>
        </form>
        <div v-if="msg" :class="['nx-msg', msgT === 'ok' ? 'ok' : 'err']" style="margin-top:14px">{{ msg }}</div>
      </div>

      <!-- 人脸管理 -->
      <div class="nx-panel panel">
        <div class="nx-scanline"></div>
        <div class="section-head"><span>🧬 人脸管理</span><small>FACE ID</small></div>

        <!-- 注册新人脸 -->
        <div class="face-register">
          <div v-if="!regMode" class="face-placeholder" @click="regMode = true">
            <span>+ 注册新人脸</span>
          </div>
          <div v-else class="face-capture">
            <div class="camera-box" @click="captureAndRegister">
              <video ref="regVideoRef" autoplay playsinline muted></video>
              <canvas ref="regCanvasRef" style="display:none"></canvas>
              <div v-if="regCameraError" class="cam-hint err">[ 摄像头不可用 — 点击重试 ]</div>
              <div v-else-if="!regCameraReady" class="cam-hint">[ 点击启用摄像头 ]</div>
            </div>
            <div class="face-form">
              <input v-model="regName" placeholder="姓名" class="nx-input" />
              <input v-model="regAge" type="number" placeholder="年龄（可选）" class="nx-input" />
              <div class="face-form-btns">
                <label class="nx-btn sm">📁 上传照片<input type="file" accept="image/*" @change="onRegFileSelect" hidden /></label>
                <button class="nx-btn sm" style="border-color:var(--border-strong);color:var(--text-dim)" @click="regMode = false; stopRegCamera()">取消</button>
              </div>
            </div>
          </div>
        </div>

        <!-- 已注册人脸列表 -->
        <div class="face-list">
          <div v-for="face in faces" :key="face.faceId" class="face-item">
            <div class="face-info">
              <span class="face-icon">👤</span>
              <span class="face-name">{{ face.username }}</span>
              <span v-if="face.age" class="face-age">{{ face.age }}岁</span>
            </div>
            <div class="face-meta">
              <span class="mono">{{ formatTime(face.createTime) }}</span>
              <button class="nx-btn sm danger" @click="removeFace(face.faceId)">删除</button>
            </div>
          </div>
          <div v-if="!faces.length" class="nx-empty">暂无已注册人脸</div>
        </div>
      </div>

      <!-- 通知配置 -->
      <div class="nx-panel panel">
        <div class="nx-scanline"></div>
        <div class="section-head"><span>🔔 告警通知</span><small>NOTIFICATIONS</small></div>
        <div class="notif-list">
          <div v-for="n in notifications" :key="n.id" class="notif-item">
            <div class="notif-info">
              <span :class="['notif-type', n.type]">{{ n.type === 'email' ? '📧 邮件' : '🔗 Webhook' }}</span>
              <span class="mono">{{ n.target }}</span>
            </div>
            <div class="notif-actions">
              <span :class="['status-dot', n.enable ? 'on' : 'off']"></span>
              <button class="nx-btn sm" @click="toggleNotif(n)">{{ n.enable ? '禁用' : '启用' }}</button>
              <button class="nx-btn sm danger" @click="deleteNotif(n.id)">删除</button>
            </div>
          </div>
          <div v-if="!notifications.length" class="nx-empty">暂无通知配置</div>
        </div>
        <div class="add-notif">
          <select v-model="newNotif.type" class="nx-input sel">
            <option value="email">邮件</option>
            <option value="webhook">Webhook</option>
          </select>
          <input v-model="newNotif.target" :placeholder="newNotif.type === 'email' ? '邮箱地址' : 'Webhook URL'" class="nx-input" />
          <button class="nx-btn" @click="addNotif">添加</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue';
import { updateProfile, registerFace, getFaceList, removeFace as removeFaceApi, getNotificationConfigs, saveNotificationConfig, deleteNotificationConfig } from '../api.js';

const username = ref('');
const form = ref({ nickname: '', oldPassword: '', newPassword: '', confirmPassword: '' });
const loading = ref(false), msg = ref(''), msgT = ref('');
const errors = ref({ oldPassword: '', newPassword: '', confirmPassword: '' });

const isAdmin = computed(() => localStorage.getItem('role') === 'admin');

// 人脸管理
const faces = ref([]);
const regMode = ref(false);
const regName = ref('');
const regAge = ref('');
const regCameraReady = ref(false);
const regCameraError = ref('');
const regVideoRef = ref(null);
const regCanvasRef = ref(null);
let regStream = null;

async function initRegCamera() {
  stopRegCamera();
  if (!window.isSecureContext || !navigator.mediaDevices?.getUserMedia) {
    regCameraError.value = '需要 HTTPS';
    return;
  }
  try {
    regStream = await navigator.mediaDevices.getUserMedia({ video: { width: { ideal: 640 }, height: { ideal: 480 }, facingMode: 'user' } });
    if (regVideoRef.value) { regVideoRef.value.srcObject = regStream; regCameraReady.value = true; regCameraError.value = ''; }
  } catch (e) {
    regCameraError.value = '摄像头不可用';
  }
}

function stopRegCamera() {
  if (regStream) { regStream.getTracks().forEach(t => t.stop()); regStream = null; regCameraReady.value = false; }
}

async function captureAndRegister() {
  if (!regCameraReady.value) { await initRegCamera(); return; }
  if (!regName.value) { showMsg('请输入姓名', 'err'); return; }
  const v = regVideoRef.value, c = regCanvasRef.value;
  if (!v || !c) return;
  c.width = v.videoWidth; c.height = v.videoHeight;
  c.getContext('2d').drawImage(v, 0, 0);
  const file = await new Promise(r => c.toBlob(b => r(b ? new File([b], 'face.jpg', { type: 'image/jpeg' }) : null), 'image/jpeg', 0.8));
  if (file) await doRegisterFace(file);
}

function onRegFileSelect(e) {
  const file = e.target.files[0]; if (!file) return;
  if (!regName.value) { showMsg('请输入姓名', 'err'); return; }
  doRegisterFace(file);
}

async function doRegisterFace(file) {
  try {
    const res = await registerFace(file, regName.value, regAge.value ? parseInt(regAge.value) : undefined);
    if (res.code === 200 || res.code === 0) {
      showMsg('人脸注册成功', 'ok');
      regName.value = ''; regAge.value = '';
      loadFaces();
    } else { showMsg(res.message || '注册失败', 'err'); }
  } catch (e) { showMsg(e.message || '注册失败', 'err'); }
}

async function loadFaces() {
  try {
    const res = await getFaceList();
    if (res?.data) faces.value = res.data;
  } catch {}
}

async function removeFace(faceId) {
  if (!confirm('确定删除此人脸？')) return;
  try {
    await removeFaceApi(faceId);
    showMsg('已删除', 'ok');
    loadFaces();
  } catch {}
}

watch(regMode, v => { if (v) initRegCamera(); else stopRegCamera(); });
onUnmounted(stopRegCamera);

// 通知配置
const notifications = ref([]);
const newNotif = ref({ type: 'email', target: '' });

async function loadNotifications() {
  try {
    const res = await getNotificationConfigs();
    if (res?.data) notifications.value = res.data;
  } catch {}
}

async function addNotif() {
  if (!newNotif.value.target) { showMsg('请输入通知目标', 'err'); return; }
  try {
    await saveNotificationConfig({ type: newNotif.value.type, target: newNotif.value.target, enable: true });
    newNotif.value.target = '';
    loadNotifications();
    showMsg('通知配置已添加', 'ok');
  } catch (e) { showMsg(e.message || '添加失败', 'err'); }
}

async function toggleNotif(n) {
  try {
    await saveNotificationConfig({ id: n.id, type: n.type, target: n.target, enable: !n.enable });
    loadNotifications();
  } catch {}
}

async function deleteNotif(id) {
  if (!confirm('确定删除此通知配置？')) return;
  try { await deleteNotificationConfig(id); loadNotifications(); } catch {}
}

// 密码验证
function validatePassword(password) {
  if (!password) return true;
  if (password.length < 8) return '密码长度至少8位';
  if (!/[a-z]/.test(password)) return '密码必须包含小写字母';
  if (!/[A-Z]/.test(password)) return '密码必须包含大写字母';
  if (!/[0-9]/.test(password)) return '密码必须包含数字';
  return '';
}

function validateForm() {
  errors.value = { oldPassword: '', newPassword: '', confirmPassword: '' };
  let isValid = true;
  if (form.value.newPassword && !form.value.oldPassword) { errors.value.oldPassword = '修改密码时必须填写旧密码'; isValid = false; }
  const pe = validatePassword(form.value.newPassword);
  if (pe) { errors.value.newPassword = pe; isValid = false; }
  if (form.value.newPassword !== form.value.confirmPassword) { errors.value.confirmPassword = '两次密码输入不一致'; isValid = false; }
  return isValid;
}

function showMsg(text, type) { msg.value = text; msgT.value = type; setTimeout(() => msg.value = '', 5000); }

function formatTime(t) { if (!t) return '--'; return t.replace('T', ' ').substring(0, 19); }

async function save() {
  errors.value = { oldPassword: '', newPassword: '', confirmPassword: '' };
  if (!validateForm()) return;
  loading.value = true; msg.value = ''; msgT.value = '';
  try {
    const body = {};
    if (form.value.newPassword) { body.oldPassword = form.value.oldPassword; body.newPassword = form.value.newPassword; }
    if (form.value.nickname) body.nickname = form.value.nickname;
    if (Object.keys(body).length === 0) { showMsg('没有任何修改', 'info'); loading.value = false; return; }
    const res = await updateProfile(body);
    if (res.success) {
      showMsg('修改成功', 'ok');
      if (form.value.nickname) { localStorage.setItem('username', form.value.nickname); username.value = form.value.nickname; }
      form.value = { nickname: '', oldPassword: '', newPassword: '', confirmPassword: '' };
    } else {
      showMsg(res.message || '修改失败', 'err');
      if (res.message?.includes('密码')) errors.value.oldPassword = '旧密码错误';
    }
  } catch (e) {
    showMsg(e.message || '修改失败', 'err');
    if (e.message?.includes('密码')) errors.value.oldPassword = '旧密码验证失败';
  } finally { loading.value = false; }
}

onMounted(() => {
  username.value = localStorage.getItem('username') || '';
  loadFaces();
  loadNotifications();
});
</script>

<style scoped>
.profile-page { max-width: 1100px; }
.profile-grid { display: grid; grid-template-columns: 1fr 1fr; gap: var(--space-lg); }
.panel { padding: var(--space-xl); position: relative; overflow: hidden; }
.profile-grid .panel:first-child { grid-row: 1 / 3; }
.profile-head { display: flex; align-items: center; gap: 16px; margin-bottom: var(--space-lg); padding-bottom: var(--space-lg); border-bottom: 1px solid var(--border); }
.big-avatar { width: 60px; height: 60px; border-radius: 16px; background: var(--grad-primary); display: flex; align-items: center; justify-content: center; font-size: 1.6rem; font-weight: 800; color: #04101e; box-shadow: var(--glow-cyan); }
.pf-name { font-size: 1.15rem; font-weight: 700; }
.pf-role { font-family: var(--font-mono); font-size: .64rem; color: var(--cyan-dim); letter-spacing: 1.5px; margin-top: 2px; }
.form { display: flex; flex-direction: column; gap: 16px; }
.field { display: flex; flex-direction: column; gap: 6px; }
.field label { font-size: .7rem; color: var(--text-muted); font-family: var(--font-mono); letter-spacing: 1px; text-transform: uppercase; }
.save-btn { margin-top: 4px; }
.nx-input.error { border-color: var(--red); }
.nx-input.error:focus { box-shadow: var(--glow-red); }
.error-msg { font-size: .7rem; color: var(--red); font-family: var(--font-mono); margin-top: 2px; }

.section-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: var(--space-lg); padding-bottom: 12px; border-bottom: 1px solid var(--border); font-weight: 700; }
.section-head small { font-size: .6rem; color: var(--text-muted); font-family: var(--font-mono); }

/* 人脸管理 */
.face-placeholder { display: flex; align-items: center; justify-content: center; min-height: 100px; border: 1px dashed var(--border-strong); border-radius: var(--radius-sm); cursor: pointer; color: var(--text-dim); font-family: var(--font-mono); transition: all .15s; margin-bottom: 14px; }
.face-placeholder:hover { border-color: var(--cyan); color: var(--cyan); }
.face-capture { margin-bottom: 14px; }
.camera-box { position: relative; background: #03060e; border-radius: var(--radius-sm); min-height: 160px; display: flex; align-items: center; justify-content: center; cursor: pointer; overflow: hidden; border: 1px solid var(--border-strong); margin-bottom: 10px; }
.camera-box video { width: 100%; height: 100%; object-fit: cover; }
.cam-hint { position: absolute; color: var(--text-muted); font-family: var(--font-mono); font-size: .78rem; }
.cam-hint.err { color: var(--red); }
.face-form { display: flex; gap: 8px; flex-wrap: wrap; }
.face-form input { flex: 1; min-width: 100px; }
.face-form-btns { display: flex; gap: 6px; width: 100%; }
.face-list { display: flex; flex-direction: column; gap: 6px; }
.face-item { display: flex; justify-content: space-between; align-items: center; padding: 10px 12px; border-radius: var(--radius-sm); background: var(--bg-input); border: 1px solid transparent; transition: all .15s; }
.face-item:hover { border-color: var(--border-strong); }
.face-info { display: flex; align-items: center; gap: 8px; }
.face-icon { font-size: 1.1rem; }
.face-name { font-weight: 600; font-size: .88rem; }
.face-age { font-size: .76rem; color: var(--text-muted); font-family: var(--font-mono); }
.face-meta { display: flex; align-items: center; gap: 10px; }
.mono { font-family: var(--font-mono); font-size: .72rem; color: var(--text-muted); }

/* 通知配置 */
.notif-list { display: flex; flex-direction: column; gap: 6px; margin-bottom: 14px; }
.notif-item { display: flex; justify-content: space-between; align-items: center; padding: 10px 12px; border-radius: var(--radius-sm); background: var(--bg-input); }
.notif-info { display: flex; align-items: center; gap: 10px; }
.notif-type { font-size: .76rem; padding: 2px 8px; border-radius: 4px; font-family: var(--font-mono); }
.notif-type.email { background: rgba(34,224,255,.12); color: var(--cyan); }
.notif-type.webhook { background: rgba(180,130,255,.12); color: #b482ff; }
.notif-actions { display: flex; align-items: center; gap: 8px; }
.status-dot { display: inline-block; width: 8px; height: 8px; border-radius: 50%; }
.status-dot.on { background: var(--green); box-shadow: 0 0 6px var(--green); }
.status-dot.off { background: var(--red); }
.add-notif { display: flex; gap: 8px; }
.add-notif .sel { width: auto; padding: 8px 10px; font-size: .82rem; }
.danger { border-color: var(--red); color: var(--red); }
.sm { padding: 4px 10px; font-size: .72rem; }

@media (max-width: 768px) {
  .profile-grid { grid-template-columns: 1fr; }
  .profile-grid .panel:first-child { grid-row: auto; }
}
</style>
