<template>
  <div class="login-page">
    <canvas ref="bgCanvas" class="bg-canvas"></canvas>
    <div class="scan-overlay"></div>

    <div class="login-card nx-panel">
      <div class="nx-scanline"></div>
      <div class="card-top">
        <div class="logo-ring">
          <span class="ring-glyph">⬡</span>
          <span>🛰️</span>
        </div>
        <h1>智慧大棚</h1>
        <p>// AGRICULTURAL IOT MONITORING PLATFORM</p>
      </div>
      <div class="tabs">
        <button :class="{ active: mode === 'account' }" @click="mode = 'account'"><span>▸</span> 账号登录</button>
        <button :class="{ active: mode === 'register' }" @click="mode = 'register'"><span>▸</span> 注册</button>
        <button :class="{ active: mode === 'face' }" @click="mode = 'face'"><span>▸</span> 人脸登录</button>
      </div>

      <form v-if="mode === 'account'" @submit.prevent="handleAccountLogin" class="form">
        <div class="field"><input v-model="loginForm.username" placeholder="用户名" /></div>
        <div class="field"><input v-model="loginForm.password" type="password" placeholder="密码" /></div>
        <button type="submit" class="btn-glow" :disabled="loading">{{ loading ? '认证中...' : '▶ 登 录' }}</button>
        <a class="link" @click="mode = 'forgot'">忘记密码？</a>
      </form>

      <form v-if="mode === 'forgot'" @submit.prevent="showCaptchaModal('reset')" class="form">
        <div class="field"><input v-model="forgotForm.email" type="email" placeholder="邮箱" /></div>
        <div class="row"><input v-model="forgotForm.code" placeholder="验证码" /><button type="button" class="btn-code" @click="showCaptchaModal('sendForgot')" :disabled="codeCountdown > 0">{{ codeCountdown > 0 ? codeCountdown+'s' : '发送' }}</button></div>
        <div class="field"><input v-model="forgotForm.newPassword" type="password" placeholder="新密码" /></div>
        <button class="btn-glow" :disabled="loading">{{ loading ? '重置中...' : '▶ 重置密码' }}</button>
        <a class="link" @click="mode = 'account'">← 返回登录</a>
      </form>

      <form v-if="mode === 'register'" @submit.prevent="doRegister" class="form">
        <div class="field"><input v-model="regForm.username" placeholder="用户名" /></div>
        <div class="field"><input v-model="regForm.email" type="email" placeholder="邮箱" /></div>
        <div class="row"><input v-model="regForm.code" placeholder="验证码" /><button type="button" class="btn-code" @click="showCaptchaModal('sendCode')" :disabled="codeCountdown > 0">{{ codeCountdown > 0 ? codeCountdown+'s' : '发送' }}</button></div>
        <div class="field"><input v-model="regForm.password" type="password" placeholder="密码 (8+)" /></div>
        <div class="field"><input v-model="regForm.confirmPassword" type="password" placeholder="确认密码" /></div>
        <button class="btn-glow" :disabled="loading" @click="showCaptchaModal('register')">{{ loading ? '注册中...' : '▶ 注 册' }}</button>
      </form>

      <div v-if="mode === 'face'" class="face-area">
        <div class="camera-box" @click="faceLogin">
          <video ref="videoRef" autoplay playsinline muted></video>
          <canvas ref="canvasRef" style="display:none"></canvas>
          <div class="cam-frame"></div>
          <span v-if="cameraError" class="cam-hint err">[ {{ cameraError }} — 点击重试 ]</span>
          <span v-else-if="!cameraReady" class="cam-hint">[ 点击启用摄像头 ]</span>
        </div>
        <label class="btn-file">📁 上传照片<input type="file" accept="image/*" @change="onFileSelect" hidden /></label>
      </div>

      <div v-if="message" :class="['msg', msgType]">{{ message }}</div>
    </div>

    <!-- 验证码弹窗 -->
    <div v-if="captchaModal.show" class="captcha-overlay" @click.self="closeCaptchaModal">
      <div class="captcha-modal nx-panel" @click.stop>
        <h3>🔐 人机验证</h3>
        <img v-if="captchaImage" :src="captchaImage" @click="refreshCaptcha" class="captcha-modal-img" title="点击换一张" />
        <input
          ref="captchaInputRef"
          v-model="captchaInput"
          placeholder="请输入图片中的字符"
          class="captcha-modal-inp"
          @keyup.enter="confirmCaptcha"
        />
        <div class="captcha-modal-btns">
          <button class="btn-cfm" @click="confirmCaptcha">确 认</button>
          <button class="btn-cancel" @click="closeCaptchaModal">取 消</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick, watch } from 'vue';
import { useRouter } from 'vue-router';
import { registerFace, loginFace, sendVerifyCode, sendCodeWithCaptcha, verifyCode, loginAccount, registerAccount, resetPassword, getCaptcha } from '../api.js';

const router = useRouter();
const mode = ref('account');
const loading = ref(false);
const message = ref('');
const msgType = ref('info');
const cameraReady = ref(false);
const codeCountdown = ref(0);
let videoStream = null, countdownTimer = null;
const videoRef = ref(null), canvasRef = ref(null), bgCanvas = ref(null), captchaInputRef = ref(null);
const loginForm = ref({ username: '', password: '' });
const regForm = ref({ username: '', email: '', code: '', password: '', confirmPassword: '' });
const forgotForm = ref({ email: '', code: '', newPassword: '' });

function showMessage(text, type = 'info') { message.value = text; msgType.value = type; setTimeout(() => message.value = '', 5000); }

// 验证码弹窗
const captchaModal = ref({ show: false, action: '' });
const captchaId = ref('');
const captchaImage = ref('');
const captchaInput = ref('');

async function refreshCaptcha() {
  try {
    const res = await getCaptcha();
    if (res.code === 200 && res.data) {
      captchaId.value = res.data.captchaId;
      captchaImage.value = res.data.image;
      captchaInput.value = '';
    }
  } catch (e) { /* ignore */ }
}

function showCaptchaModal(action) {
  captchaModal.value = { show: true, action };
  refreshCaptcha();
  captchaInput.value = '';

  // 自动聚焦到验证码输入框
  nextTick(() => {
    if (captchaInputRef.value) {
      captchaInputRef.value.focus();
    }
  });
}

function closeCaptchaModal() {
  captchaModal.value = { show: false, action: '' };
}

async function confirmCaptcha() {
  if (!captchaInput.value.trim()) { showMessage('请输入验证码', 'error'); return; }
  const action = captchaModal.value.action;
  closeCaptchaModal();
  switch (action) {
    case 'login': await doAccountLogin(); break;
    case 'register': await doRegisterSubmit(); break;
    case 'sendCode': await doSendCode(); break;
    case 'sendForgot': await doSendForgotCode(); break;
    case 'reset': await doResetSubmit(); break;
  }
}

const cameraError = ref('');
async function initCamera() {
  if (!window.isSecureContext) {
    cameraError.value = '需要 HTTPS 才能使用摄像头';
    showMessage('摄像头需要安全上下文(HTTPS)，请通过 https:// 访问', 'error');
    return;
  }
  if (!navigator.mediaDevices?.getUserMedia) {
    cameraError.value = '浏览器不支持摄像头';
    showMessage('当前浏览器或环境不支持摄像头访问', 'error');
    return;
  }
  stopCamera();
  try {
    videoStream = await navigator.mediaDevices.getUserMedia({ video: { width: { ideal: 640 }, height: { ideal: 480 }, facingMode: 'user' } });
    if (videoRef.value) { videoRef.value.srcObject = videoStream; cameraReady.value = true; cameraError.value = ''; }
  } catch (e) {
    cameraError.value = '摄像头不可用';
    if (e.name === 'NotAllowedError') showMessage('摄像头权限被拒绝，请在浏览器设置中允许', 'error');
    else if (e.name === 'NotFoundError') showMessage('未检测到摄像头设备', 'error');
    else if (e.name === 'NotReadableError') showMessage('摄像头被其他程序占用', 'error');
    else showMessage('摄像头不可用：' + (e.message || '未知错误'), 'error');
  }
}
function stopCamera() { if (videoStream) { videoStream.getTracks().forEach(t => t.stop()); videoStream = null; cameraReady.value = false; } }
async function capturePhoto() {
  if (!videoRef.value || !canvasRef.value) return null;
  const v = videoRef.value, c = canvasRef.value;
  c.width = v.videoWidth; c.height = v.videoHeight;
  c.getContext('2d').drawImage(v, 0, 0);
  return new Promise(r => c.toBlob(b => r(b ? new File([b], 'face.jpg', { type: 'image/jpeg' }) : null), 'image/jpeg', 0.8));
}

// 统一的人脸登录处理
async function handleFaceLogin(file) {
  loading.value = true;
  try {
    const res = await loginFace(file);
    if ((res.code === 0 || res.code === 200 || res.success) && res.data) {
      localStorage.setItem('token', res.data.token);
      localStorage.setItem('username', res.data.username);
      localStorage.setItem('faceId', res.data.faceId || '');
      router.push('/home');
    } else {
      showMessage(res.message || '识别失败', 'error');
    }
  } catch (e) {
    showMessage(e.message || '登录失败', 'error');
  } finally {
    loading.value = false;
  }
}

async function faceLogin() {
  if (!cameraReady.value) { await initCamera(); return; }
  const file = await capturePhoto();
  if (!file) { showMessage('拍照失败', 'error'); return; }
  await handleFaceLogin(file);
}

function onFileSelect(e) {
  const file = e.target.files[0]; if (!file) return;
  handleFaceLogin(file);
}

async function handleAccountLogin() {
  const { username, password } = loginForm.value;
  if (!username || !password) { showMessage('请输入用户名和密码', 'error'); return; }
  showCaptchaModal('login');
}

// 登录 — 弹窗验证后执行
async function doAccountLogin() {
  const { username, password } = loginForm.value;
  if (!username || !password) { showMessage('请输入用户名和密码', 'error'); return; }
  loading.value = true;
  try {
    const res = await loginAccount(username, password, captchaId.value, captchaInput.value.trim());
    if (res.success) {
      localStorage.setItem('token', res.token); localStorage.setItem('username', res.username);
      localStorage.setItem('userId', res.userId || ''); localStorage.setItem('role', res.role || 'user'); router.push('/home');
    } else { showMessage(res.message || '登录失败', 'error'); }
  } catch (e) { showMessage(e.message || '登录失败', 'error'); }
  finally { loading.value = false; }
}

// 注册发验证码
async function doSendCode() {
  if (!regForm.value.email) { showMessage('请输入邮箱', 'error'); return; }
  try {
    const res = await sendCodeWithCaptcha(regForm.value.email, captchaId.value, captchaInput.value.trim());
    if (res.code === 200 || res.success) { showMessage('验证码已发送', 'success'); codeCountdown.value = 60; countdownTimer = setInterval(() => { codeCountdown.value--; if (codeCountdown.value <= 0) clearInterval(countdownTimer); }, 1000); }
    else showMessage(res.message || '发送失败', 'error');
  } catch (e) { showMessage(e.message || '发送失败', 'error'); }
}

// 忘记密码发验证码
async function doSendForgotCode() {
  if (!forgotForm.value.email) { showMessage('请输入邮箱', 'error'); return; }
  try {
    const res = await sendCodeWithCaptcha(forgotForm.value.email, captchaId.value, captchaInput.value.trim());
    if (res.code === 200 || res.success) { showMessage('验证码已发送', 'success'); codeCountdown.value = 60; countdownTimer = setInterval(() => { codeCountdown.value--; if (codeCountdown.value <= 0) clearInterval(countdownTimer); }, 1000); }
    else showMessage(res.message || '发送失败', 'error');
  } catch (e) { showMessage(e.message || '发送失败', 'error'); }
}

// 注册提交
async function doRegisterSubmit() {
  const { username, email, code, password, confirmPassword } = regForm.value;
  if (!username || !email || !code || !password) { showMessage('请填写所有项', 'error'); return; }
  if (password !== confirmPassword) { showMessage('两次密码不一致', 'error'); return; }
  loading.value = true;
  try {
    const vr = await verifyCode(email, code);
    if (vr.code !== 200 && !vr.success) { showMessage(vr.message || '验证码错误', 'error'); return; }
    const res = await registerAccount(username, email, password, username, captchaId.value, captchaInput.value.trim());
    if (res.success) { regForm.value = { username: '', email: '', code: '', password: '', confirmPassword: '' }; mode.value = 'account'; loginForm.value.username = username; if (countdownTimer) { clearInterval(countdownTimer); codeCountdown.value = 0; } showMessage('注册成功', 'success'); }
    else showMessage(res.message || '注册失败', 'error');
  } catch (e) { showMessage(e.message || '注册失败', 'error'); }
  finally { loading.value = false; }
}

// 重置密码提交
async function doResetSubmit() {
  const { email, code, newPassword } = forgotForm.value;
  if (!email || !code || !newPassword) { showMessage('请填写所有项', 'error'); return; }
  loading.value = true;
  try {
    const vr = await verifyCode(email, code);
    if (vr.code !== 200 && !vr.success) { showMessage(vr.message || '验证码错误', 'error'); loading.value = false; return; }
    const res = await resetPassword(email, code, newPassword);
    if (res.success) { showMessage('密码重置成功', 'success'); forgotForm.value = { email: '', code: '', newPassword: '' }; mode.value = 'account'; }
    else showMessage(res.message || '重置失败', 'error');
  } catch (e) { showMessage(e.message || '重置失败', 'error'); }
  finally { loading.value = false; }
}

// 监听模式切换，自动管理摄像头
watch(mode, (newMode) => {
  if (newMode === 'face') {
    // 切换到人脸登录模式时初始化摄像头
    initCamera();
  } else {
    // 切换到其他模式时停止摄像头
    stopCamera();
  }
});

onMounted(() => {
  refreshCaptcha();
  // 只有当前模式是 face 时才初始化摄像头
  if (mode.value === 'face') {
    initCamera();
  }
  const c = bgCanvas.value; if (!c) return; const ctx = c.getContext('2d'); c.width = window.innerWidth; c.height = window.innerHeight; const dots = Array.from({length:80}, () => ({ x: Math.random()*c.width, y: Math.random()*c.height, r: Math.random()*1.6+.4, vx: (Math.random()-.5)*.35, vy: (Math.random()-.5)*.35 })); let anim; (function draw() { ctx.clearRect(0,0,c.width,c.height); for(let i=0;i<dots.length;i++){ const d=dots[i]; d.x+=d.vx; d.y+=d.vy; if(d.x<0||d.x>c.width)d.vx*=-1; if(d.y<0||d.y>c.height)d.vy*=-1; for(let j=i+1;j<dots.length;j++){ const e=dots[j]; const dx=d.x-e.x, dy=d.y-e.y; const dist=Math.sqrt(dx*dx+dy*dy); if(dist<120){ ctx.beginPath(); ctx.moveTo(d.x,d.y); ctx.lineTo(e.x,e.y); ctx.strokeStyle='rgba(34,224,255,'+(0.12*(1-dist/120))+')'; ctx.lineWidth=.6; ctx.stroke(); } } ctx.beginPath(); ctx.arc(d.x,d.y,d.r,0,Math.PI*2); ctx.fillStyle='rgba(106,240,255,.5)'; ctx.fill(); } anim=requestAnimationFrame(draw); })(); onUnmounted(() => cancelAnimationFrame(anim)); });
onUnmounted(() => { stopCamera(); if (countdownTimer) clearInterval(countdownTimer); });
</script>

<style scoped>
.login-page { min-height:100vh; display:flex; align-items:center; justify-content:center; background:var(--bg-void); position:relative; overflow:hidden; }
.bg-canvas { position:absolute; inset:0; pointer-events:none; }
.scan-overlay { position:absolute; inset:0; pointer-events:none; background:repeating-linear-gradient(0deg, transparent, transparent 2px, rgba(34,224,255,.012) 3px, transparent 4px); }

.login-card { background:linear-gradient(160deg, rgba(14,24,52,.85), rgba(6,11,28,.9)); backdrop-filter:blur(20px); -webkit-backdrop-filter:blur(20px); border:1px solid var(--border-strong); border-radius:var(--radius-lg); padding:42px 38px; width:100%; max-width:430px; box-shadow:0 0 60px rgba(34,224,255,.1), var(--shadow-panel); z-index:1; position:relative; overflow:hidden; }
.card-top { text-align:center; margin-bottom:28px; }
.logo-ring { position:relative; width:72px; height:72px; display:flex; align-items:center; justify-content:center; margin:0 auto 14px; font-size:1.7rem; }
.logo-ring .ring-glyph { position:absolute; font-size:4.5rem; color:var(--cyan); opacity:.2; animation:nx-pulse-glow 3s ease-in-out infinite; }
h1 { font-family:var(--font-mono); font-size:1.5rem; font-weight:800; letter-spacing:3px; background:var(--grad-primary); -webkit-background-clip:text; background-clip:text; color:transparent; }
.card-top p { font-size:.62rem; color:var(--cyan-dim); margin-top:6px; font-family:var(--font-mono); letter-spacing:1.5px; }
.tabs { display:flex; gap:4px; margin-bottom:24px; background:var(--bg-input); border:1px solid var(--border); border-radius:var(--radius-sm); padding:4px; }
.tabs button { flex:1; padding:9px 4px; border:none; background:transparent; border-radius:6px; font-size:.78rem; color:var(--text-dim); font-family:var(--font-mono); transition:.15s; }
.tabs button span { color:var(--cyan-dim); }
.tabs button.active { background:var(--grad-primary-soft); color:var(--cyan); font-weight:700; box-shadow:inset 0 0 12px rgba(34,224,255,.08); }
.tabs button.active span { color:var(--cyan); }
.form { display:flex; flex-direction:column; gap:13px; }
.field input { width:100%; padding:13px 15px; background:var(--bg-input); border:1px solid var(--border); border-radius:var(--radius-sm); color:var(--text); font-size:.9rem; outline:none; transition:all .15s; font-family:var(--font-mono); }
.field input:focus { border-color:var(--cyan); box-shadow:var(--glow-cyan-sm); }
.field input::placeholder { color:var(--text-muted); }
.row { display:flex; gap:8px; }
.row input { flex:1; padding:11px; background:var(--bg-input); border:1px solid var(--border); border-radius:var(--radius-sm); color:var(--text); font-size:.85rem; outline:none; font-family:var(--font-mono); }
.row input:focus { border-color:var(--cyan); }
.btn-code { padding:11px 16px; border:1px solid var(--border-strong); background:var(--bg-elevated); color:var(--cyan); font-size:.78rem; border-radius:var(--radius-sm); font-family:var(--font-mono); white-space:nowrap; transition:all .15s; }
.btn-code:hover:not(:disabled) { box-shadow:var(--glow-cyan-sm); }
.btn-code:disabled { opacity:.4; }
.btn-glow { position:relative; overflow:hidden; padding:14px; border:1px solid var(--cyan); background:var(--grad-primary-soft); color:var(--cyan); font-size:.95rem; font-weight:700; border-radius:var(--radius-sm); font-family:var(--font-mono); letter-spacing:2px; transition:.2s; }
.btn-glow:hover:not(:disabled) { box-shadow:var(--glow-cyan); color:var(--cyan-soft); }
.btn-glow:disabled { opacity:.4; }
.btn-glow::after { content:''; position:absolute; top:0; left:-120%; width:60%; height:100%; transform:skewX(-20deg); background:linear-gradient(90deg, transparent, rgba(255,255,255,.2), transparent); transition:left .5s; }
.btn-glow:hover::after { left:130%; }
.link { text-align:center; font-size:.78rem; color:var(--text-dim); cursor:pointer; font-family:var(--font-mono); transition:color .15s; }
.link:hover { color:var(--cyan); }
.face-area { display:flex; flex-direction:column; gap:12px; }
.camera-box { position:relative; background:#03060e; border-radius:var(--radius-md); min-height:210px; display:flex; align-items:center; justify-content:center; cursor:pointer; overflow:hidden; border:1px solid var(--border-strong); }
.camera-box video { width:100%; height:100%; object-fit:cover; }
.cam-frame { position:absolute; inset:14px; border:1px solid rgba(34,224,255,.3); border-radius:8px; pointer-events:none; box-shadow:inset 0 0 30px rgba(34,224,255,.06); }
.cam-frame::before, .cam-frame::after { content:''; position:absolute; width:20px; height:20px; border-color:var(--cyan); }
.cam-frame::before { top:-1px; left:-1px; border-top:2px solid; border-left:2px solid; }
.cam-frame::after { bottom:-1px; right:-1px; border-bottom:2px solid; border-right:2px solid; }
.cam-hint { position:absolute; color:var(--text-muted); font-family:var(--font-mono); font-size:.8rem; }
.cam-hint.err { color:var(--red); }
.btn-file { display:block; text-align:center; padding:11px; border:1px dashed var(--border-strong); border-radius:var(--radius-sm); cursor:pointer; color:var(--text-dim); font-size:.85rem; font-family:var(--font-mono); transition:all .15s; }
.btn-file:hover { border-color:var(--cyan); color:var(--cyan); }
.msg { margin-top:16px; padding:11px 14px; border-radius:var(--radius-sm); font-size:.82rem; text-align:center; font-family:var(--font-mono); }
.msg.success { background:rgba(43,255,170,.1); border:1px solid rgba(43,255,170,.25); color:var(--green); }
.msg.error { background:rgba(255,71,107,.1); border:1px solid rgba(255,71,107,.25); color:var(--red); }
.msg.info { background:rgba(34,224,255,.06); border:1px solid var(--border); color:var(--text-dim); }

.captcha-overlay { position:fixed; inset:0; background:rgba(2,5,14,.8); backdrop-filter:blur(4px); display:flex; align-items:center; justify-content:center; z-index:1000; }
.captcha-modal { background:linear-gradient(160deg, rgba(14,24,52,.95), rgba(8,14,32,.95)); border:1px solid var(--cyan); border-radius:var(--radius-lg); padding:30px 26px; text-align:center; min-width:330px; box-shadow:0 0 50px rgba(34,224,255,.2); }
.captcha-modal h3 { font-family:var(--font-mono); color:var(--cyan); margin-bottom:18px; font-size:1rem; letter-spacing:1px; }
.captcha-modal-img { height:58px; border-radius:var(--radius-sm); cursor:pointer; border:1px solid var(--border-strong); margin-bottom:14px; }
.captcha-modal-inp { width:100%; padding:11px 14px; background:var(--bg-input); border:1px solid var(--border); border-radius:var(--radius-sm); color:var(--text); font-size:1rem; outline:none; text-transform:uppercase; text-align:center; letter-spacing:4px; margin-bottom:18px; font-family:var(--font-mono); }
.captcha-modal-inp:focus { border-color:var(--cyan); box-shadow:var(--glow-cyan-sm); }
.captcha-modal-btns { display:flex; gap:10px; }
.btn-cfm { flex:1; padding:11px; border:1px solid var(--cyan); background:var(--grad-primary-soft); color:var(--cyan); border-radius:var(--radius-sm); font-weight:700; font-family:var(--font-mono); transition:all .15s; }
.btn-cfm:hover { box-shadow:var(--glow-cyan); }
.btn-cancel { flex:1; padding:11px; border:1px solid var(--border-strong); background:transparent; color:var(--text-dim); border-radius:var(--radius-sm); font-family:var(--font-mono); transition:all .15s; }
.btn-cancel:hover { border-color:var(--text-dim); color:var(--text); }
</style>
