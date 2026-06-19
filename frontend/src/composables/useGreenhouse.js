import { ref, onMounted, watch } from 'vue'
import { fetchGreenhouses } from '../api.js'

export function useGreenhouse() {
  const greenhouses = ref([])
  const currentGreenhouseId = ref('')

  async function initGreenhouseSelect() {
    try {
      const ghList = await fetchGreenhouses()
      greenhouses.value = ghList

      if (ghList.length === 0) {
        currentGreenhouseId.value = ''
        return
      }

      const saved = localStorage.getItem('currentGreenhouseId')
      if (saved && ghList.some(g => g.greenhouseId === saved)) {
        currentGreenhouseId.value = saved
      } else {
        currentGreenhouseId.value = ghList[0].greenhouseId
        localStorage.setItem('currentGreenhouseId', currentGreenhouseId.value)
      }
    } catch (err) {
      console.error('获取大棚列表失败:', err)
      greenhouses.value = []
      currentGreenhouseId.value = ''
    }
  }

  function onGreenhouseChange(newId) {
    if (newId && newId !== currentGreenhouseId.value) {
      currentGreenhouseId.value = newId
      localStorage.setItem('currentGreenhouseId', newId)
    }
  }

  // 监听当前大棚ID变化，自动持久化
  watch(currentGreenhouseId, (newId) => {
    if (newId) {
      localStorage.setItem('currentGreenhouseId', newId)
    }
  })

  return {
    greenhouses,
    currentGreenhouseId,
    initGreenhouseSelect,
    onGreenhouseChange
  }
}