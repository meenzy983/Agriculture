import { ref, onMounted } from 'vue'
import { fetchGreenhouses } from '../api.js'

export function useGreenhouse() {
  const greenhouses = ref([])
  const currentGreenhouseId = ref('')

  async function initGreenhouseSelect() {
    try {
      const ghList = await fetchGreenhouses()
      greenhouses.value = ghList
      if (ghList.length === 0) return
      const saved = localStorage.getItem('currentGreenhouseId')
      if (saved && ghList.some(g => g.greenhouseId === saved)) {
        currentGreenhouseId.value = saved
      } else {
        currentGreenhouseId.value = ghList[0].greenhouseId
        localStorage.setItem('currentGreenhouseId', currentGreenhouseId.value)
      }
    } catch (err) {
      console.error('获取大棚列表失败:', err)
    }
  }

  function onGreenhouseChange() {
    localStorage.setItem('currentGreenhouseId', currentGreenhouseId.value)
  }

  onMounted(() => { initGreenhouseSelect() })

  return { greenhouses, currentGreenhouseId, initGreenhouseSelect, onGreenhouseChange }
}
