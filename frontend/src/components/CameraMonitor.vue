<template>
  <div class="vd-page">
    <section class="vd-card vd-card-pad">
      <div class="vd-toolbar">
        <div>
          <div class="vd-card-title">
            <UiIcon name="camera" :size="17" />
            <span>多路温室视频巡检矩阵</span>
          </div>
          <div class="vd-card-sub">支持 HTTP/MJPEG 实时流预览与 RTSP 摄像机台账管理，双击画面可全屏巡检</div>
        </div>
        <button class="vd-btn vd-btn-primary" @click="showAdd = true">
          <UiIcon name="plus" :size="15" />
          <span>接入摄像机</span>
        </button>
      </div>
    </section>

    <section v-if="cameras.length" class="camera-grid">
      <article v-for="(cam, i) in cameras" :key="i" class="vd-card cam-unit">
        <div class="cam-topbar">
          <div class="cam-title-group">
            <span class="vd-dot vd-dot-online"></span>
            <strong>{{ cam.name }}</strong>
          </div>
          <button class="vd-btn vd-btn-ghost vd-btn-sm" @click="removeCam(i)" title="移除该路视频">
            <UiIcon name="trash" :size="14" />
          </button>
        </div>

        <div class="cam-viewport" :ref="el => setViewportRef(el, i)" @dblclick="fullscreen(i)">
          <img
            v-if="isHttpImageStream(cam.url)"
            :src="cam.url"
            :alt="cam.name"
            class="cam-media"
            @error="cam.streamError = true"
          />
          <video
            v-else-if="isHttpVideoStream(cam.url) && !cam.streamError"
            :src="cam.url"
            autoplay
            muted
            loop
            playsinline
            class="cam-media"
            @error="cam.streamError = true"
          ></video>
          <div v-else class="cam-standby">
            <UiIcon name="camera" :size="28" />
            <strong>{{ cam.name }}</strong>
            <code class="mono">{{ cam.url || '未配置视频流地址' }}</code>
            <small>双击切换全屏监看视图</small>
          </div>
          <span class="cam-osd mono">CH-{{ String(i + 1).padStart(2, '0') }} · LIVE</span>
        </div>
      </article>
    </section>

    <section v-else class="vd-card vd-empty">
      <UiIcon name="camera" :size="30" />
      <span>暂未接入温室巡检摄像机，点击右上角「接入摄像机」添加视频源</span>
    </section>

    <!-- Add Camera Modal -->
    <div v-if="showAdd" class="vd-modal-backdrop" @click.self="showAdd = false">
      <div class="vd-modal">
        <h3 class="vd-modal-title">接入温室巡检摄像机</h3>
        <p class="vd-modal-desc">配置将持久化保存在当前工作站浏览器存储中</p>
        <div class="modal-fields">
          <div class="vd-field">
            <label class="vd-label">机位名称</label>
            <input v-model="newCam.name" class="vd-input" placeholder="如 1号育苗棚东侧广角" />
          </div>
          <div class="vd-field">
            <label class="vd-label">视频流地址 (HTTP MJPEG / MP4 / RTSP)</label>
            <input v-model="newCam.url" class="vd-input mono" placeholder="http://... 或 rtsp://..." />
          </div>
        </div>
        <div style="display: flex; justify-content: flex-end; gap: 10px; margin-top: 20px">
          <button class="vd-btn vd-btn-secondary" @click="showAdd = false">取消</button>
          <button class="vd-btn vd-btn-primary" @click="addCam">保存接入</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import UiIcon from './UiIcon.vue'
import { useToast } from '../composables/useToast.js'

const toast = useToast()
const cameras = ref([])
const showAdd = ref(false)
const newCam = ref({ name: '', url: '' })
const viewportRefs = {}

function setViewportRef(el, idx) {
  if (el) viewportRefs[idx] = el
}

function isHttpImageStream(url) {
  if (!url) return false
  return /^https?:\/\/.+(mjpg|mjpeg|jpg|jpeg|png|webp|stream)/i.test(url)
}

function isHttpVideoStream(url) {
  if (!url) return false
  return /^https?:\/\/.+(mp4|webm|ogg)/i.test(url)
}

function loadCams() {
  try {
    cameras.value = JSON.parse(localStorage.getItem('cameras') || '[]')
  } catch {
    cameras.value = []
  }
}

function saveCams() {
  const clean = cameras.value.map(({ name, url }) => ({ name, url }))
  localStorage.setItem('cameras', JSON.stringify(clean))
}

function addCam() {
  if (!newCam.value.name.trim()) {
    toast.info('请填写摄像机机位名称')
    return
  }
  cameras.value.push({ name: newCam.value.name.trim(), url: newCam.value.url.trim() })
  newCam.value = { name: '', url: '' }
  showAdd.value = false
  saveCams()
  toast.success('摄像机机位已添加')
}

function removeCam(i) {
  const removed = cameras.value.splice(i, 1)[0]
  saveCams()
  toast.info(`已移除机位「${removed?.name || ''}」`)
}

function fullscreen(i) {
  const el = viewportRefs[i]
  if (el?.requestFullscreen) el.requestFullscreen()
}

onMounted(loadCams)
</script>

<style scoped>
.camera-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(360px, 1fr));
  gap: 18px;
}

.cam-unit {
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.cam-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.cam-title-group {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}

.cam-viewport {
  position: relative;
  aspect-ratio: 16 / 9;
  border-radius: 11px;
  background: #0e1612;
  border: 1px solid var(--border-subtle);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.cam-media {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cam-standby {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: rgba(236, 242, 238, 0.72);
  padding: 16px;
  text-align: center;
}

.cam-standby code {
  font-size: 11.5px;
  color: rgba(236, 242, 238, 0.45);
  max-width: 280px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cam-standby small {
  font-size: 11px;
  color: rgba(52, 179, 126, 0.8);
}

.cam-osd {
  position: absolute;
  top: 10px;
  left: 12px;
  padding: 2px 8px;
  border-radius: 5px;
  background: rgba(0, 0, 0, 0.55);
  color: #6ee2b0;
  font-size: 11px;
}

.modal-fields {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
</style>
