<template>
  <div class="dashboard">
    <!-- 统计卡片 -->
    <div class="row g-4 mb-4">
      <div class="col-md-3">
        <div class="stat-card">
          <div class="stat-icon primary">
            <i class="bi bi-file-text"></i>
          </div>
          <div class="stat-value">{{ stats.totalLogs?.toLocaleString() || 0 }}</div>
          <div class="stat-label">总日志数</div>
        </div>
      </div>
      <div class="col-md-3">
        <div class="stat-card">
          <div class="stat-icon success">
            <i class="bi bi-check-circle"></i>
          </div>
          <div class="stat-value">{{ stats.successRate || 0 }}%</div>
          <div class="stat-label">成功率</div>
        </div>
      </div>
      <div class="col-md-3">
        <div class="stat-card">
          <div class="stat-icon warning">
            <i class="bi bi-clock"></i>
          </div>
          <div class="stat-value">{{ stats.avgLatency || 0 }}ms</div>
          <div class="stat-label">平均耗时</div>
        </div>
      </div>
      <div class="col-md-3">
        <div class="stat-card">
          <div class="stat-icon danger">
            <i class="bi bi-cpu"></i>
          </div>
          <div class="stat-value">{{ stats.avgTokenOutput || 0 }}</div>
          <div class="stat-label">平均Token</div>
        </div>
      </div>
    </div>

    <!-- 图表区域 -->
    <div class="row g-4 mb-4">
      <!-- 领域分布 -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">领域分布统计</h5>
          </div>
          <div class="card-body">
            <div ref="domainChart" class="chart-container"></div>
          </div>
        </div>
      </div>
      
      <!-- 复杂度分布 -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">复杂度分布</h5>
          </div>
          <div class="card-body">
            <div ref="complexityChart" class="chart-container"></div>
          </div>
        </div>
      </div>
    </div>

    <div class="row g-4 mb-4">
      <!-- 错误类型 -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">高频错误类型</h5>
          </div>
          <div class="card-body">
            <div ref="errorChart" class="chart-container"></div>
          </div>
        </div>
      </div>
      
      <!-- 时间序列 -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">生成趋势分析</h5>
          </div>
          <div class="card-body">
            <div ref="timeseriesChart" class="chart-container"></div>
          </div>
        </div>
      </div>
    </div>

    <div class="row g-4">
      <!-- 领域-复杂度热力图 -->
      <div class="col-md-12">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">领域×复杂度 成功率热力图</h5>
          </div>
          <div class="card-body">
            <div ref="heatmapChart" style="height: 400px;"></div>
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

// 数据
const stats = ref({})
const domainData = ref([])
const complexityData = ref([])
const errorData = ref([])
const timeseriesData = ref([])
const matrixData = ref([])

// 图表引用
const domainChart = ref(null)
const complexityChart = ref(null)
const errorChart = ref(null)
const timeseriesChart = ref(null)
const heatmapChart = ref(null)

// 图表实例
let charts = {}

// 加载数据
async function loadData() {
  try {
    const [statsRes, domainRes, complexityRes, errorRes, timeseriesRes, matrixRes] = await Promise.all([
      axios.get('/api/logs/statistics/overall'),
      axios.get('/api/logs/statistics/domain'),
      axios.get('/api/logs/statistics/complexity'),
      axios.get('/api/logs/statistics/errors'),
      axios.get('/api/logs/statistics/timeseries?interval=day'),
      axios.get('/api/logs/statistics/matrix')
    ])
    
    stats.value = statsRes.data
    domainData.value = domainRes.data
    complexityData.value = complexityRes.data
    errorData.value = errorRes.data
    timeseriesData.value = timeseriesRes.data
    matrixData.value = matrixRes.data
    
    renderCharts()
  } catch (error) {
    console.error('加载数据失败:', error)
  }
}

// 渲染图表
function renderCharts() {
  renderDomainChart()
  renderComplexityChart()
  renderErrorChart()
  renderTimeseriesChart()
  renderHeatmapChart()
}

// 领域分布图
function renderDomainChart() {
  if (!domainChart.value) return
  
  if (charts.domain) charts.domain.dispose()
  charts.domain = echarts.init(domainChart.value)
  
  const option = {
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#1e293b',
      borderColor: '#334155',
      textStyle: { color: '#f1f5f9' }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: domainData.value.map(d => d.domain),
      axisLabel: { color: '#94a3b8', rotate: 45 },
      axisLine: { lineStyle: { color: '#334155' } }
    },
    yAxis: [
      { type: 'value', name: '数量', axisLabel: { color: '#94a3b8' }, splitLine: { lineStyle: { color: '#334155' } } },
      { type: 'value', name: '成功率(%)', axisLabel: { color: '#94a3b8' }, splitLine: { show: false } }
    ],
    series: [
      {
        name: '总数',
        type: 'bar',
        data: domainData.value.map(d => d.total),
        itemStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: '#6366f1' },
            { offset: 1, color: '#8b5cf6' }
          ])
        }
      },
      {
        name: '成功率',
        type: 'line',
        yAxisIndex: 1,
        data: domainData.value.map(d => d.successRate),
        lineStyle: { color: '#10b981', width: 3 },
        itemStyle: { color: '#10b981' }
      }
    ]
  }
  
  charts.domain.setOption(option)
}

// 复杂度分布图
function renderComplexityChart() {
  if (!complexityChart.value) return
  
  if (charts.complexity) charts.complexity.dispose()
  charts.complexity = echarts.init(complexityChart.value)
  
  const option = {
    tooltip: { trigger: 'item', backgroundColor: '#1e293b', borderColor: '#334155', textStyle: { color: '#f1f5f9' } },
    legend: { orient: 'vertical', right: '5%', top: 'center', textStyle: { color: '#94a3b8' } },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      center: ['40%', '50%'],
      itemStyle: { borderRadius: 10, borderColor: '#1e293b', borderWidth: 2 },
      label: { show: true, formatter: '{b}\n{d}%', color: '#f1f5f9' },
      data: complexityData.value.map((d, i) => ({
        value: d.total,
        name: `复杂度 ${d.complexity}`,
        itemStyle: { color: ['#10b981', '#f59e0b', '#ef4444', '#6366f1', '#8b5cf6'][i] }
      }))
    }]
  }
  
  charts.complexity.setOption(option)
}

// 错误类型图
function renderErrorChart() {
  if (!errorChart.value) return
  
  if (charts.error) charts.error.dispose()
  charts.error = echarts.init(errorChart.value)
  
  const colors = ['#ef4444', '#f59e0b', '#6366f1', '#10b981', '#8b5cf6']
  
  const option = {
    tooltip: { trigger: 'axis', backgroundColor: '#1e293b', borderColor: '#334155', textStyle: { color: '#f1f5f9' } },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'value', axisLabel: { color: '#94a3b8' }, splitLine: { lineStyle: { color: '#334155' } } },
    yAxis: {
      type: 'category',
      data: errorData.value.map(d => d.errorType),
      axisLabel: { color: '#94a3b8' }
    },
    series: [{
      type: 'bar',
      data: errorData.value.map((d, i) => ({
        value: d.count,
        itemStyle: { color: colors[i % colors.length] }
      })),
      label: { show: true, position: 'right', color: '#f1f5f9' }
    }]
  }
  
  charts.error.setOption(option)
}

// 时间序列图
function renderTimeseriesChart() {
  if (!timeseriesChart.value) return
  
  if (charts.timeseries) charts.timeseries.dispose()
  charts.timeseries = echarts.init(timeseriesChart.value)
  
  const data = timeseriesData.value.slice(-30)
  
  const option = {
    tooltip: { trigger: 'axis', backgroundColor: '#1e293b', borderColor: '#334155', textStyle: { color: '#f1f5f9' } },
    legend: { data: ['总数', '成功数', '成功率'], textStyle: { color: '#94a3b8' }, top: 0 },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: data.map(d => d.date),
      axisLabel: { color: '#94a3b8', rotate: 45 }
    },
    yAxis: [
      { type: 'value', name: '数量', axisLabel: { color: '#94a3b8' }, splitLine: { lineStyle: { color: '#334155' } } },
      { type: 'value', name: '成功率(%)', axisLabel: { color: '#94a3b8' }, splitLine: { show: false } }
    ],
    series: [
      { name: '总数', type: 'bar', data: data.map(d => d.total), itemStyle: { color: 'rgba(99, 102, 241, 0.6)' } },
      { name: '成功数', type: 'bar', data: data.map(d => d.success), itemStyle: { color: 'rgba(16, 185, 129, 0.6)' } },
      { name: '成功率', type: 'line', yAxisIndex: 1, data: data.map(d => d.successRate), lineStyle: { color: '#f59e0b' }, smooth: true }
    ]
  }
  
  charts.timeseries.setOption(option)
}

// 热力图
function renderHeatmapChart() {
  if (!heatmapChart.value || matrixData.value.length === 0) return
  
  if (charts.heatmap) charts.heatmap.dispose()
  charts.heatmap = echarts.init(heatmapChart.value)
  
  const domains = [...new Set(matrixData.value.map(d => d.domain))]
  const complexities = [1, 2, 3, 4, 5]
  
  const heatmapData = matrixData.value.map(d => [
    domains.indexOf(d.domain),
    complexities.indexOf(d.complexity),
    d.successRate
  ])
  
  const option = {
    tooltip: {
      position: 'top',
      backgroundColor: '#1e293b',
      borderColor: '#334155',
      textStyle: { color: '#f1f5f9' },
      formatter: p => `${domains[p.data[0]]} - 复杂度${complexities[p.data[1]]}<br/>成功率: ${p.data[2]}%`
    },
    grid: { left: '15%', right: '10%', top: '10%', bottom: '15%' },
    xAxis: { type: 'category', data: domains, axisLabel: { color: '#94a3b8', rotate: 45 } },
    yAxis: { type: 'category', data: complexities.map(c => `复杂度 ${c}`), axisLabel: { color: '#94a3b8' } },
    visualMap: {
      min: 0, max: 100, calculable: true, orient: 'horizontal', left: 'center', bottom: '0%',
      inRange: { color: ['#ef4444', '#f59e0b', '#10b981'] },
      textStyle: { color: '#94a3b8' }
    },
    series: [{
      type: 'heatmap',
      data: heatmapData,
      label: { show: true, formatter: p => p.data[2] + '%', color: '#f1f5f9', fontSize: 11 }
    }]
  }
  
  charts.heatmap.setOption(option)
}

// 窗口大小改变时重绘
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
