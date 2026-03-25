<template>
  <div class="collection-page">
    <h2 class="mb-4">模拟数据生成</h2>

    <div class="row">
      <div class="col-md-8">
        <div class="card">
          <div class="card-header">
            <h5 class="mb-0">生成模拟日志</h5>
          </div>
          <div class="card-body">
            <p class="text-muted mb-4">
              使用系统内置的数据生成器创建模拟日志数据，用于测试和演示。
            </p>
            
            <div class="mb-4">
              <label class="form-label">生成日志数量</label>
              <div class="input-group" style="max-width: 300px;">
                <input 
                  type="number" 
                  class="form-control" 
                  v-model.number="logCount" 
                  min="1" 
                  max="10000"
                  placeholder="输入数量"
                >
                <span class="input-group-text">条</span>
              </div>
              <div class="form-text">支持 1-10000 条</div>
            </div>

            <div class="mb-4">
              <label class="form-label">快速选择</label>
              <div class="btn-group d-block">
                <button class="btn btn-outline-secondary" @click="logCount = 10">10条</button>
                <button class="btn btn-outline-secondary" @click="logCount = 50">50条</button>
                <button class="btn btn-outline-secondary" @click="logCount = 100">100条</button>
                <button class="btn btn-outline-secondary" @click="logCount = 500">500条</button>
                <button class="btn btn-outline-secondary" @click="logCount = 1000">1000条</button>
              </div>
            </div>

            <button 
              class="btn btn-primary btn-lg" 
              @click="generateLogs" 
              :disabled="loading || !logCount || logCount < 1"
            >
              <span v-if="loading" class="spinner-border spinner-border-sm me-2"></span>
              {{ loading ? '生成中...' : '生成模拟日志' }}
            </button>
          </div>
        </div>
      </div>

      <div class="col-md-4">
        <div class="card mb-3">
          <div class="card-header bg-info text-white">
            <h6 class="mb-0">说明</h6>
          </div>
          <div class="card-body">
            <ul class="mb-0">
              <li>生成的日志包含模拟的提示词、代码生成结果、编译状态等信息</li>
              <li>数据会自动保存到数据库中</li>
              <li>可在"日志查询"页面查看生成的数据</li>
              <li>可在"统计分析"页面查看数据统计</li>
            </ul>
          </div>
        </div>

        <div class="card" v-if="lastResult">
          <div class="card-header bg-success text-white">
            <h6 class="mb-0">上次生成结果</h6>
          </div>
          <div class="card-body">
            <p><strong>生成数量:</strong> {{ lastResult.generatedCount }} 条</p>
            <p><strong>耗时:</strong> {{ lastResult.timeMs }} ms</p>
            <p class="mb-0 text-muted">{{ formatDate(lastResult.timestamp) }}</p>
          </div>
        </div>
      </div>
    </div>

    <div v-if="toast.show" class="toast-container position-fixed bottom-0 end-0 p-3">
      <div class="toast show" :class="'bg-' + toast.type">
        <div class="toast-body text-white">
          {{ toast.message }}
          <button type="button" class="btn-close btn-close-white ms-2" @click="toast.show = false"></button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import axios from 'axios'

const loading = ref(false)
const logCount = ref(100)
const lastResult = ref(null)
const toast = ref({ show: false, message: '', type: 'success' })

const showToast = (message, type = 'success') => {
  toast.value = { show: true, message, type }
  setTimeout(() => { toast.value.show = false }, 3000)
}

const generateLogs = async () => {
  if (!logCount.value || logCount.value < 1) {
    showToast('请输入有效的日志数量', 'warning')
    return
  }
  
  loading.value = true
  try {
    const res = await axios.post('/api/test/generate-logs', { count: logCount.value })
    
    if (res.data.success) {
      lastResult.value = {
        ...res.data,
        timestamp: new Date()
      }
      showToast(res.data.message, 'success')
    } else {
      showToast(res.data.message || '生成失败', 'danger')
    }
  } catch (error) {
    showToast('生成失败: ' + (error.response?.data?.message || error.message), 'danger')
  } finally {
    loading.value = false
  }
}

const formatDate = (date) => {
  if (!date) return ''
  return new Date(date).toLocaleString('zh-CN')
}
</script>

<style scoped>
.collection-page {
  padding: 20px;
}
</style>