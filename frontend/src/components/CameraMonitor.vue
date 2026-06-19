<template>
  <div class="camera-page nx-enter">
    <div class="page-head">
      <h2 class="nx-title">📹 摄像头监控</h2>
      <button class="nx-btn" @click="showAdd = true">+ 添加摄像头</button>
    </div>
    <div class="cam-grid">
      <div v-for="(cam, i) in cameras" :key="i" class="cam-card nx-panel">
        <div class="nx-scanline"></div>
        <div class="cam-head">
          <span class="cam-name">{{ cam.name }}</span>
          <span :class="['nx-dot', 'on']"></span>
        </div>
        <div class="cam-preview" @dblclick="fullscreen(i)">
          <div class="cam-placeholder">
            <span>📹 {{ cam.name }}</span>
            <small>双击全屏</small>
          </div>
        </div>
        <div class="cam-actions">
          <button class="nx-btn sm" @click="removeCam(i)">移除</button>
        </div>
      </div>
      <div v-if="!cameras.length" class="nx-panel nx-empty" style="padding:60px;text-align:center;grid-column:1/-1">
        <div class="nx-scanline"></div>
        暂无摄像头，点击右上角添加
      </div>
    </div>
    <!-- Add dialog -->
    <div v-if="showAdd" class="modal-overlay" @click.self="showAdd=false">
      <div class="modal nx-panel">
        <div class="nx-scanline"></div>
        <h3>添加摄像头</h3>
        <div class="field"><label>名称</label><input v-model="newCam.name" class="nx-input" placeholder="大棚1号" /></div>
        <div class="field"><label>流地址</label><input v-model="newCam.url" class="nx-input" placeholder="rtsp://... 或 http://..." /></div>
        <div class="modal-btns">
          <button class="nx-btn" @click="addCam">添加</button>
          <button class="nx-btn" style="border-color:var(--border-strong);color:var(--text-dim)" @click="showAdd=false">取消</button>
        </div>
      </div>
    </div>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue';

const cameras = ref([]);
const showAdd = ref(false);
const newCam = ref({ name: '', url: '' });

function loadCams() {
  try { cameras.value = JSON.parse(localStorage.getItem('cameras') || '[]'); } catch { cameras.value = []; }
}
function saveCams() { localStorage.setItem('cameras', JSON.stringify(cameras.value)); }

function addCam() {
  if (!newCam.value.name) return;
  cameras.value.push({ ...newCam.value });
  newCam.value = { name: '', url: '' };
  showAdd.value = false;
  saveCams();
}

function removeCam(i) {
  if (!confirm('确定移除该摄像头？')) return;
  cameras.value.splice(i, 1);
  saveCams();
}

function fullscreen(i) {
  const el = document.querySelectorAll('.cam-preview')[i];
  if (el?.requestFullscreen) el.requestFullscreen();
}

onMounted(loadCams);
</script>
<style scoped>
.camera-page { max-width: 1400px; }
.page-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: var(--space-lg); }
.cam-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(340px, 1fr)); gap: var(--space-md); }
.cam-card { padding: var(--space-md); }
.cam-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.cam-name { font-weight: 700; font-size: .9rem; }
.cam-preview { position: relative; background: #03060e; border-radius: var(--radius-sm); aspect-ratio: 16/9; display: flex; align-items: center; justify-content: center; cursor: pointer; border: 1px solid var(--border); overflow: hidden; }
.cam-placeholder { text-align: center; color: var(--text-muted); font-family: var(--font-mono); }
.cam-placeholder span { font-size: 1.2rem; display: block; margin-bottom: 6px; }
.cam-placeholder small { font-size: .7rem; color: var(--text-muted); }
.cam-actions { display: flex; justify-content: flex-end; margin-top: 10px; }
.sm { padding: 4px 12px; font-size: .72rem; }
.modal-overlay { position: fixed; inset: 0; background: rgba(2,5,14,.8); backdrop-filter: blur(4px); display: flex; align-items: center; justify-content: center; z-index: 1000; }
.modal { padding: 30px; min-width: 360px; max-width: 440px; }
.modal h3 { font-family: var(--font-mono); color: var(--cyan); margin-bottom: 18px; font-size: 1rem; }
.field { margin-bottom: 14px; }
.field label { display: block; font-size: .7rem; color: var(--text-muted); font-family: var(--font-mono); margin-bottom: 6px; }
.modal-btns { display: flex; gap: 10px; margin-top: 20px; }
</style>
