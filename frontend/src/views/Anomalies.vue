<template>
  <div class="anomalies-page">
    <!-- 统计概览 -->
    <div class="row g-4 mb-4">
      <div class="col-md-4">
        <div class="stat-card">
          <div class="stat-icon warning">
            <i class="bi bi-exclamation-triangle"></i>
          </div>
          <div class="stat-value">{{ anomalies.length }}</div>
          <div class="stat-label">异常日志数量</div>
        </div>
      </div>
      <div class="col-md-4">
        <div class="stat-card">
          <div class="stat-icon danger">
            <i class="bi bi-graph-up"></i>
          </div>
          <div class="stat-value">{{ (threshold || 0).toFixed(0) }}ms</div>
          <div class="stat-label">异常阈值 (3σ)</div>
        </div>
      </div>
      <div class="col-md-4">
        <div class="stat-card">
          <div class="stat-icon primary">
            <i class="bi bi-percent"></i>
          </div>
          <div class="stat-value">{{ anomalyRate }}%</div>
          <div class="stat-label">异常比例</div>
        </div>
      </div>
    </div>
    
    <!-- 异常列表 -->
    <div class="card">
      <div class="card-header d-flex justify-content-between align-items-center">
        <h5 class="card-title">异常日志列表</h5>
        <div>
          <button class="btn btn-outline-primary btn-sm me-2" @click="loadAnomalies">
            <i class="bi bi-arrow-clockwise"></i> 刷新
          </button>
          <button class="btn btn-outline-success btn-sm" @click="exportAnomalies">
            <i class="bi bi-download"></i> 导出
          </button>
        </div>
      </div>
      <div class="card-body">
        <div class="table-responsive">
          <table class="table table-hover">
            <thead>
              <tr>
                <th>指令</th>
                <th>领域</th>
                <th>复杂度</th>
                <th>耗时(ms)</th>
                <th>Token</th>
                <th>状态</th>
                <th>诊断建议</th>
                <th>检测方式</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in anomalies" :key="item.id">
                <td class="text-truncate" style="max-width: 200px;">{{ item.prompt }}</td>
                <td><span class="badge bg-info">{{ item.domain }}</span></td>
                <td>{{ item.complexity }}</td>
                <td class="text-danger fw-bold">{{ item.latencyMs }}</td>
                <td>{{ item.tokenOutput }}</td>
                <td>
                  <span class="badge" :class="item.success ? 'bg-success' : 'bg-danger'">
                    {{ item.success ? '成功' : '失败' }}
                  </span>
                </td>
                <td>
                  <span class="badge bg-light text-dark border">{{ item.diagnosis || '分析中...' }}</span>
                </td>
                <td>
                  <span class="badge bg-warning me-1" v-if="item.is_isolation_forest">孤立森林</span>
                  <span class="badge bg-danger" v-if="item.is_3sigma">3σ</span>
                </td>
                <td>
                  <button class="btn btn-sm btn-outline-primary" @click="viewDetail(item)">
                    <i class="bi bi-eye"></i>
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        
        <div class="text-center text-muted py-4" v-if="anomalies.length === 0">
          <i class="bi bi-check-circle display-4"></i>
          <p class="mt-2">暂无异常日志</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import axios from 'axios'

const anomalies = ref([])
const threshold = ref(0)

const anomalyRate = computed(() => {
  if (anomalies.value.length === 0) return 0
  return ((anomalies.value.length / 10000) * 100).toFixed(2)
})

async function loadAnomalies() {
  try {
    const res = await axios.get('/api/analysis/anomalies')
    if (res.data.success) {
      anomalies.value = res.data.anomalies
      threshold.value = res.data.threshold_3sigma
    }
  } catch (error) {
    console.error('加载异常数据失败:', error)
  }
}

function viewDetail(item) {
  alert(`异常诊断报告:\n\n` +
        `指令: ${item.prompt}\n` +
        `诊断结果: ${item.diagnosis}\n` +
        `耗时: ${item.latencyMs}ms\n` +
        `复杂度: ${item.complexity}\n` +
        `检测阈值: ${(threshold.value || 0).toFixed(0)}ms`);
}

function exportAnomalies() {
  const data = JSON.stringify(anomalies.value, null, 2)
  const blob = new Blob([data], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'anomalies.json'
  a.click()
}

onMounted(() => {
  loadAnomalies()
})
</script>
