import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import axios from 'axios'

export const useGeneratorStore = defineStore('generator', () => {
  const isGenerating = ref(false)
  const isFinished = ref(false)
  const statusMessage = ref('')
  const statusType = ref('info') // info, success, error
  const totalLogs = ref(0)
  const generatedLogs = ref(0)
  const errors = ref(0)
  
  // 生成配置
  const config = ref({
    apiKey: '',
    baseUrl: '',
    model: 'deepseek-coder',
    totalTarget: 100,
    batchSize: 10 // 每次请求生成 10 条，避免 HTTP 超时
  })

  // 从 localStorage 恢复配置
  const savedConfig = localStorage.getItem('generatorConfig')
  if (savedConfig) {
    Object.assign(config.value, JSON.parse(savedConfig))
  }

  const progress = computed(() => {
    if (totalLogs.value === 0) return 0
    return Math.min(100, Math.round((generatedLogs.value / totalLogs.value) * 100))
  })

  function saveConfig() {
    localStorage.setItem('generatorConfig', JSON.stringify(config.value))
  }

  async function startGeneration() {
    if (isGenerating.value) return
    
    saveConfig()
    isGenerating.value = true
    isFinished.value = false
    statusMessage.value = '正在连接 AI 服务，准备生成数据...'
    statusType.value = 'info'
    totalLogs.value = config.value.totalTarget
    generatedLogs.value = 0
    errors.value = 0

    const batches = Math.ceil(totalLogs.value / config.value.batchSize)
    
    for (let i = 0; i < batches; i++) {
      if (!isGenerating.value) {
        statusMessage.value = `生成已手动终止，已完成 ${generatedLogs.value} 条。`
        statusType.value = 'warning'
        break
      }
      
      const currentBatchSize = Math.min(
        config.value.batchSize, 
        totalLogs.value - generatedLogs.value
      )

      try {
        statusMessage.value = `正在生成第 ${i+1}/${batches} 批次...`
        const token = localStorage.getItem('token')
        const res = await axios.post('/api/analysis/generate-real', {
          count: currentBatchSize,
          batch_size: currentBatchSize,
          apiKey: config.value.apiKey,
          baseUrl: config.value.baseUrl,
          model: config.value.model
        }, {
          headers: { Authorization: `Bearer ${token}` },
          timeout: 120000 // 允许 2 分钟超时
        })
        
        if (res.data.success) {
          generatedLogs.value += currentBatchSize
          // 防止浮点或计算溢出
          if (generatedLogs.value > totalLogs.value) {
            generatedLogs.value = totalLogs.value
          }
        } else {
          errors.value++
          console.error('Batch generation failed:', res.data.message)
        }
      } catch (error) {
        errors.value++
        console.error('Batch request failed:', error)
      }
    }
    
    isGenerating.value = false
    isFinished.value = true
    
    if (errors.value === 0) {
      statusMessage.value = `✅ 生成完毕！成功生成 ${generatedLogs.value} 条真实日志数据。`
      statusType.value = 'success'
    } else {
      statusMessage.value = `⚠️ 生成结束，共 ${generatedLogs.value} 条，遇到 ${errors.value} 次网络/超时错误。`
      statusType.value = 'error'
    }
  }

  function stopGeneration() {
    isGenerating.value = false
  }

  function resetStatus() {
    isFinished.value = false
    statusMessage.value = ''
    generatedLogs.value = 0
    errors.value = 0
  }

  return { 
    isGenerating, isFinished, statusMessage, statusType, totalLogs, generatedLogs, errors, progress, config, 
    startGeneration, stopGeneration, resetStatus
  }
})
