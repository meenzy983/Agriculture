<template>
  <div class="profile-page nx-enter">
    <h2 class="nx-title">👤 个人资料</h2>
    <div class="nx-panel panel">
      <div class="nx-scanline"></div>
      <div class="profile-head">
        <div class="big-avatar">{{ (username.charAt(0) || 'U').toUpperCase() }}</div>
        <div>
          <div class="pf-name">{{ username || '用户' }}</div>
          <div class="pf-role">SYSTEM OPERATOR</div>
        </div>
      </div>
      <form @submit.prevent="save" class="form">
        <div class="field"><label>用户名</label><input :value="username" disabled class="nx-input" /></div>
        <div class="field"><label>昵称</label><input v-model="form.nickname" placeholder="新昵称" class="nx-input" /></div>
        <div class="field"><label>旧密码</label><input v-model="form.oldPassword" type="password" placeholder="留空不修改密码" class="nx-input" /></div>
        <div class="field"><label>新密码</label><input v-model="form.newPassword" type="password" placeholder="8位+大小写+数字" class="nx-input" /></div>
        <button class="nx-btn save-btn" :disabled="loading">{{ loading ? '保存中...' : '保存修改' }}</button>
      </form>
      <div v-if="msg" :class="['nx-msg', msgT === 'ok' ? 'ok' : 'err']" style="margin-top:14px">{{ msg }}</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { updateProfile } from '../api.js';
const username = ref('');
const form = ref({ nickname: '', oldPassword: '', newPassword: '' });
const loading = ref(false), msg = ref(''), msgT = ref('');
onMounted(() => { username.value = localStorage.getItem('username') || ''; });

async function save() {
  loading.value = true;
  try {
    const body = {};
    if (form.value.nickname) body.nickname = form.value.nickname;
    if (form.value.newPassword) { body.oldPassword = form.value.oldPassword; body.newPassword = form.value.newPassword; }
    const res = await updateProfile(body);
    if (res.success) {
      msg.value = '修改成功'; msgT.value = 'ok';
      if (form.value.nickname) { localStorage.setItem('username', form.value.nickname); username.value = form.value.nickname; }
      form.value = { nickname: '', oldPassword: '', newPassword: '' };
    }
    else { msg.value = res.message; msgT.value = 'err'; }
  } catch (e) { msg.value = e.message || '修改失败'; msgT.value = 'err'; }
  setTimeout(() => msg.value = '', 3000);
  loading.value = false;
}
</script>

<style scoped>
.profile-page { max-width: 560px; }
.panel { padding: var(--space-xl); position: relative; overflow: hidden; }
.profile-head { display: flex; align-items: center; gap: 16px; margin-bottom: var(--space-lg); padding-bottom: var(--space-lg); border-bottom: 1px solid var(--border); }
.big-avatar { width: 60px; height: 60px; border-radius: 16px; background: var(--grad-primary); display: flex; align-items: center; justify-content: center; font-size: 1.6rem; font-weight: 800; color: #04101e; box-shadow: var(--glow-cyan); }
.pf-name { font-size: 1.15rem; font-weight: 700; }
.pf-role { font-family: var(--font-mono); font-size: .64rem; color: var(--cyan-dim); letter-spacing: 1.5px; margin-top: 2px; }
.form { display: flex; flex-direction: column; gap: 16px; }
.field { display: flex; flex-direction: column; gap: 6px; }
.field label { font-size: .7rem; color: var(--text-muted); font-family: var(--font-mono); letter-spacing: 1px; text-transform: uppercase; }
.save-btn { margin-top: 4px; }
</style>
