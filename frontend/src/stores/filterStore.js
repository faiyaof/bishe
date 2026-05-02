/**
 * 全局筛选条件状态管理 (Pinia Store)
 * 跨页面持久化时间范围选择，使用 sessionStorage 保证刷新不丢失
 */
import { defineStore } from 'pinia'
import { ref, watch } from 'vue'

export const useFilterStore = defineStore('filter', () => {
  // 从 sessionStorage 恢复上次选择的时间范围
  const saved = JSON.parse(sessionStorage.getItem('globalFilter') || '{}')

  const startDate = ref(saved.startDate || '')
  const endDate = ref(saved.endDate || '')

  // 监听变化，自动持久化到 sessionStorage
  watch([startDate, endDate], () => {
    sessionStorage.setItem('globalFilter', JSON.stringify({
      startDate: startDate.value,
      endDate: endDate.value
    }))
  }, { deep: true })

  function clearFilter() {
    startDate.value = ''
    endDate.value = ''
  }

  /**
   * 构建用于后端请求的日期参数
   * 如果未选择时间范围，返回空对象（后端查全量）
   */
  function buildDateParams() {
    const p = {}
    if (startDate.value) p.startDate = startDate.value.replace('T', ' ') + ':00'
    if (endDate.value) p.endDate = endDate.value.replace('T', ' ') + ':00'
    return p
  }

  return { startDate, endDate, clearFilter, buildDateParams }
})
