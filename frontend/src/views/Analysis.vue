<template>
  <div class="analysis-page">
    <!-- 特征重要性 -->
    <div class="row g-4 mb-4">
      <div class="col-md-8">
        <div class="card">
          <div class="card-header d-flex justify-content-between align-items-center">
            <h5 class="card-title">特征重要性分析</h5>
            <button class="btn btn-primary btn-sm" @click="loadFeatureImportance">
              <i class="bi bi-arrow-clockwise"></i> 刷新
            </button>
          </div>
          <div class="card-body">
            <div ref="featureChart" style="height: 400px;"></div>
          </div>
        </div>
      </div>
      
      <div class="col-md-4">
        <div class="card h-100">
          <div class="card-header">
            <h5 class="card-title">模型信息</h5>
          </div>
          <div class="card-body">
            <div class="mb-3">
              <label class="form-label text-muted">预测准确率</label>
              <div class="display-6 text-success">{{ (modelAccuracy * 100).toFixed(1) }}%</div>
            </div>
            <div class="mb-3">
              <label class="form-label text-muted">算法</label>
              <div>随机森林 (Random Forest)</div>
            </div>
            <div class="mb-3">
              <label class="form-label text-muted">特征数量</label>
              <div>{{ Object.keys(featureImportance).length }}</div>
            </div>
          </div>
        </div>
      </div>
    </div>
    
    <!-- 分析洞察 -->
    <div class="card mb-4">
      <div class="card-header">
        <h5 class="card-title">分析洞察</h5>
      </div>
      <div class="card-body">
        <div class="insight-card" v-for="(insight, index) in insights" :key="index">
          <h6><i class="bi bi-lightbulb"></i> 洞察 {{ index + 1 }}</h6>
          <p>{{ insight }}</p>
        </div>
      </div>
    </div>
    
    <!-- 预测工具 -->
    <div class="card">
      <div class="card-header">
        <h5 class="card-title">成功概率预测</h5>
      </div>
      <div class="card-body">
        <div class="row g-3">
          <div class="col-md-3">
            <label class="form-label">指令领域</label>
            <select class="form-select" v-model="predictForm.domain">
              <option v-for="d in domains" :key="d" :value="d">{{ d }}</option>
            </select>
          </div>
          <div class="col-md-3">
            <label class="form-label">复杂度 (1-5)</label>
            <input type="number" class="form-control" v-model.number="predictForm.complexity" min="1" max="5">
          </div>
          <div class="col-md-3">
            <label class="form-label">清晰度 (0-1)</label>
            <input type="number" class="form-control" v-model.number="predictForm.clarity_score" min="0" max="1" step="0.1">
          </div>
          <div class="col-md-3">
            <label class="form-label">&nbsp;</label>
            <button class="btn btn-primary w-100" @click="predict">
              <i class="bi bi-cpu"></i> 预测
            </button>
          </div>
        </div>
        
        <div class="mt-4" v-if="prediction">
          <div class="row">
            <div class="col-md-4">
              <div class="p-3 bg-dark rounded text-center">
                <div class="text-muted">成功概率</div>
                <div class="display-6" :class="prediction.success_probability > 50 ? 'text-success' : 'text-danger'">
                  {{ prediction.success_probability }}%
                </div>
              </div>
            </div>
            <div class="col-md-4">
              <div class="p-3 bg-dark rounded text-center">
                <div class="text-muted">失败概率</div>
                <div class="display-6 text-danger">{{ prediction.failure_probability }}%</div>
              </div>
            </div>
            <div class="col-md-4">
              <div class="p-3 bg-dark rounded text-center">
                <div class="text-muted">预测结果</div>
                <div class="display-6" :class="prediction.prediction === 'success' ? 'text-success' : 'text-danger'">
                  {{ prediction.prediction === 'success' ? '成功' : '失败' }}
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import axios from 'axios'

const featureChart = ref(null)
const featureImportance = ref({})
const modelAccuracy = ref(0)
const insights = ref([])
const prediction = ref(null)

const domains = ['算法', 'Web', '数据处理', '系统', '科学计算', '脚本化', '数据库', '机器学习', '测试', '安全']

const predictForm = ref({
  domain: '算法',
  complexity: 3,
  clarity_score: 0.7
})

let chart = null

const featureNames = {
  domain_encoded: '指令领域',
  complexity: '指令复杂度',
  clarity_score: '指令清晰度',
  text_length: '指令长度',
  code_lines: '代码行数',
  token_output: 'Token消耗',
  latency_ms: '生成耗时'
}

async function loadFeatureImportance() {
  try {
    const res = await axios.get('/api/analysis/feature-importance')
    if (res.data.success) {
      featureImportance.value = res.data.feature_importance
      modelAccuracy.value = res.data.model_accuracy
      insights.value = res.data.insights
      renderFeatureChart()
    }
  } catch (error) {
    console.error('加载特征重要性失败:', error)
  }
}

function renderFeatureChart() {
  if (!featureChart.value) return
  
  if (chart) chart.dispose()
  chart = echarts.init(featureChart.value)
  
  const features = Object.keys(featureImportance.value)
  const importance = Object.values(featureImportance.value)
  
  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: '#1e293b',
      borderColor: '#334155',
      textStyle: { color: '#f1f5f9' }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'value',
      max: Math.max(...importance) * 1.2,
      axisLabel: { color: '#94a3b8', formatter: v => (v * 100).toFixed(1) + '%' }
    },
    yAxis: {
      type: 'category',
      data: features.map(f => featureNames[f] || f),
      axisLabel: { color: '#94a3b8' }
    },
    series: [{
      type: 'bar',
      data: importance.map(v => ({
        value: v,
        itemStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
            { offset: 0, color: '#6366f1' },
            { offset: 1, color: '#10b981' }
          ])
        }
      })),
      label: {
        show: true,
        position: 'right',
        formatter: p => (p.value * 100).toFixed(1) + '%',
        color: '#10b981'
      }
    }]
  }
  
  chart.setOption(option)
}

async function predict() {
  try {
    const res = await axios.post('/api/analysis/predict', {
      ...predictForm.value,
      text_length: 100,
      code_lines: 30
    })
    if (res.data.success) {
      prediction.value = res.data
    }
  } catch (error) {
    console.error('预测失败:', error)
  }
}

function handleResize() {
  chart?.resize()
}

onMounted(() => {
  loadFeatureImportance()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
})
</script>
