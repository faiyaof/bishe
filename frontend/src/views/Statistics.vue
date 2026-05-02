<template>
  <div class="statistics-page">
    <!-- 时间范围筛选 -->
    <div class="card mb-3">
      <div class="card-body py-2">
        <div class="d-flex align-items-center gap-3 flex-wrap">
          <span class="fw-semibold text-muted small">时间范围</span>
          <div class="d-flex align-items-center gap-2">
            <input type="datetime-local" class="form-control form-control-sm" style="width:190px" v-model="filterStore.startDate" />
            <span class="text-muted">—</span>
            <input type="datetime-local" class="form-control form-control-sm" style="width:190px" v-model="filterStore.endDate" />
          </div>
          <button class="btn btn-primary btn-sm" @click="loadData">筛选</button>
          <button class="btn btn-outline-secondary btn-sm" @click="filterStore.clearFilter(); loadData()">清除</button>
        </div>
      </div>
    </div>

    <div v-if="loading" class="text-center py-5">
      <div class="spinner-border text-primary"></div>
      <p class="mt-2 text-muted">加载统计数据中...</p>
    </div>

    <div v-else-if="loadError" class="text-center py-5">
      <i class="bi bi-exclamation-triangle text-danger" style="font-size: 3rem;"></i>
      <p class="mt-2 text-danger">{{ loadError }}</p>
      <button class="btn btn-outline-primary btn-sm mt-2" @click="loadData">重新加载</button>
    </div>

    <div v-else class="row g-4">
      <!-- 清晰度分析 -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">指令清晰度与成功率</h5>
          </div>
          <div class="card-body">
            <div ref="clarityChart" class="chart-container"></div>
          </div>
        </div>
      </div>
      
      <!-- 代码长度分析 -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">代码长度与失败率趋势</h5>
          </div>
          <div class="card-body">
            <div ref="codeLengthChart" class="chart-container"></div>
          </div>
        </div>
      </div>
      
      <!-- Token分布 -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">Token消耗分布</h5>
          </div>
          <div class="card-body">
            <div ref="tokenChart" class="chart-container"></div>
          </div>
        </div>
      </div>
      
      <!-- 耗时分布 -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">生成耗时分布</h5>
          </div>
          <div class="card-body">
            <div ref="latencyChart" class="chart-container"></div>
          </div>
        </div>
      </div>
      
      <!-- 领域复杂度矩阵 -->
      <div class="col-12">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">领域×复杂度成功率热力图</h5>
          </div>
          <div class="card-body">
            <div ref="matrixChart" class="chart-container-large"></div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import axios from 'axios'
import { useFilterStore } from '../stores/filterStore'

const clarityChart = ref(null)
const codeLengthChart = ref(null)
const tokenChart = ref(null)
const latencyChart = ref(null)
const matrixChart = ref(null)

const loading = ref(true)
const loadError = ref('')
let charts = {}

const filterStore = useFilterStore()

async function loadData() {
  loading.value = true
  loadError.value = ''
  const params = filterStore.buildDateParams()
  try {
    const [clarityRes, codeLengthRes, tokenRes, latencyRes, matrixRes] = await Promise.all([
      axios.get('/api/logs/statistics/clarity', { params }),
      axios.get('/api/logs/statistics/codelength', { params }),
      axios.get('/api/logs/statistics/token', { params }),
      axios.get('/api/logs/statistics/latency', { params }),
      axios.get('/api/logs/statistics/matrix', { params })
    ])

    // 先关闭 loading 让 DOM 渲染出来
    loading.value = false
    await nextTick()

    renderClarityChart(clarityRes.data)
    renderCodeLengthChart(codeLengthRes.data)
    renderTokenChart(tokenRes.data)
    renderLatencyChart(latencyRes.data)
    renderMatrixChart(matrixRes.data)
  } catch (error) {
    console.error('加载数据失败:', error)
    loadError.value = error.response?.data?.message || '加载统计数据失败，请检查后端服务是否启动'
    loading.value = false
  }
}

function renderClarityChart(data) {
  if (!clarityChart.value) return
  if (charts.clarity) charts.clarity.dispose()
  charts.clarity = echarts.init(clarityChart.value)
  
  const option = {
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: data.map(d => `${d.clarityMin || 0}%-${d.clarityMax || 100}%`),
      axisLabel: { color: '#475569', rotate: 30, fontSize: 10 }
    },
    yAxis: { type: 'value', name: '成功率(%)', axisLabel: { color: '#475569' }, splitLine: { lineStyle: { color: '#e2e8f0' } } },
    series: [{
      type: 'bar',
      data: data.map(d => d.successRate || 0),
      itemStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#10b981' },
          { offset: 1, color: '#6366f1' }
        ])
      },
      label: { show: true, position: 'top', formatter: '{c}%', color: '#10b981' }
    }]
  }
  charts.clarity.setOption(option)
}

function renderCodeLengthChart(data) {
  if (!codeLengthChart.value) return
  if (charts.codeLength) charts.codeLength.dispose()
  charts.codeLength = echarts.init(codeLengthChart.value)
  
  const option = {
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: data.map(d => d.name || '未知'), axisLabel: { color: '#475569' } },
    yAxis: { type: 'value', name: '失败率(%)', axisLabel: { color: '#475569' }, splitLine: { lineStyle: { color: '#e2e8f0' } } },
    series: [{
      type: 'line',
      data: data.map(d => d.failureRate || 0),
      smooth: true,
      lineStyle: { color: '#ef4444', width: 3 },
      areaStyle: { color: 'rgba(239, 68, 68, 0.2)' },
      itemStyle: { color: '#ef4444' },
      label: { show: true, position: 'top', formatter: '{c}%', color: '#ef4444' }
    }]
  }
  charts.codeLength.setOption(option)
}

function renderTokenChart(data) {
  if (!tokenChart.value) return
  if (charts.token) charts.token.dispose()
  charts.token = echarts.init(tokenChart.value)
  
  const colors = ['#10b981', '#6366f1', '#f59e0b', '#ef4444', '#8b5cf6']
  
  const option = {
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: '70%',
      data: data.map((d, i) => ({
        value: d.count || 0,
        name: d.name || '未知',
        itemStyle: { color: colors[i % colors.length] }
      })),
      label: { color: '#0f172a' }
    }]
  }
  charts.token.setOption(option)
}

function renderLatencyChart(data) {
  if (!latencyChart.value) return
  if (charts.latency) charts.latency.dispose()
  charts.latency = echarts.init(latencyChart.value)
  
  const option = {
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: data.map(d => d.name || '未知'), axisLabel: { color: '#475569' } },
    yAxis: { type: 'value', name: '数量', axisLabel: { color: '#475569' }, splitLine: { lineStyle: { color: '#e2e8f0' } } },
    series: [{
      type: 'bar',
      data: data.map(d => d.count || 0),
      itemStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#8b5cf6' },
          { offset: 1, color: '#ef4444' }
        ])
      },
      label: { show: true, position: 'top', color: '#6366f1' }
    }]
  }
  charts.latency.setOption(option)
}

function renderMatrixChart(data) {
  if (!matrixChart.value) return
  if (charts.matrix) charts.matrix.dispose()
  charts.matrix = echarts.init(matrixChart.value)
  
  const domains = [...new Set(data.map(d => d.domain))].sort()
  const complexities = [...new Set(data.map(d => d.complexity))].sort((a, b) => a - b)
  
  const heatData = data.map(d => [
    domains.indexOf(d.domain),
    complexities.indexOf(d.complexity),
    d.successRate || 0
  ])
  
  const option = {
    tooltip: {
      position: 'top',
      formatter: (params) => `${domains[params.data[0]]} - 复杂度${complexities[params.data[1]]}<br/>成功率: ${params.data[2]}%`
    },
    grid: { left: '10%', right: '15%', bottom: '15%', top: '5%' },
    xAxis: {
      type: 'category',
      data: domains,
      axisLabel: { color: '#475569' }
    },
    yAxis: {
      type: 'category',
      data: complexities.map(c => `复杂度${c}`),
      axisLabel: { color: '#475569' }
    },
    visualMap: {
      min: 0,
      max: 100,
      calculable: true,
      orient: 'horizontal',
      left: 'center',
      bottom: '0%',
      inRange: { color: ['#ef4444', '#f59e0b', '#10b981'] },
      textStyle: { color: '#475569' }
    },
    series: [{
      type: 'heatmap',
      data: heatData,
      label: { show: true, formatter: (params) => `${params.data[2]}%`, color: '#fff' },
      emphasis: { itemStyle: { shadowBlur: 10, shadowColor: 'rgba(0, 0, 0, 0.5)' } }
    }]
  }
  charts.matrix.setOption(option)
}

function handleResize() {
  Object.values(charts).forEach(chart => chart?.resize())
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  Object.values(charts).forEach(chart => chart?.dispose())
})
</script>

<style scoped>
.statistics-page {
  padding: 20px;
}

.chart-container {
  height: 300px;
}

.chart-container-large {
  height: 400px;
}
</style>