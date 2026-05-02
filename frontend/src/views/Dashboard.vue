<template>
  <div class="dashboard">
    <!-- 时间范围筛选 -->
    <div class="card mb-4">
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

    <!-- 统计卡片 -->
    <div class="row g-4 mb-4">
      <div class="col-md-3">
        <div class="stat-card">
          <div class="stat-icon primary">
            <i class="bi bi-file-text"></i>
          </div>
          <div class="stat-value">{{ stats.totalLogs?.toLocaleString() || 0 }}</div>
          <div class="stat-label">总日志数</div>
          <div class="stat-subtext mt-1" style="font-size: 0.75rem; color: #6c757d;">
            <span v-if="stats.apiCount > 0" class="text-primary fw-bold me-2"><i class="bi bi-cloud-check"></i> API真实: {{ stats.apiCount }}</span>
            <span v-if="stats.simCount > 0" class="text-secondary fw-bold"><i class="bi bi-cpu"></i> 模拟: {{ stats.simCount }}</span>
          </div>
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

    <div class="row g-4 mb-4">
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

    <!-- 实时采集流 -->
    <div class="row g-4">
      <div class="col-md-12">
        <div class="card">
          <div class="card-header d-flex justify-content-between align-items-center">
            <h5 class="card-title mb-0">实时采集流 (Proxy Captures)</h5>
            <span class="badge bg-success pulse">
              <i class="bi bi-broadcast"></i> 实时监听中
            </span>
          </div>
          <div class="card-body p-0">
            <div class="activity-feed">
              <div v-for="log in recentLogs" :key="log.id" class="feed-item p-3 border-bottom">
                <div class="d-flex justify-content-between align-items-start">
                  <div>
                    <span class="badge bg-secondary me-2">{{ formatDate(log.timestamp) }}</span>
                    <span class="badge" :class="log.sourceType === 'api' ? 'bg-primary' : (log.isSeed ? 'bg-success' : 'bg-info')">
                      {{ log.sourceType === 'api' ? (log.model?.name || 'API生成') : (log.isSeed ? 'SEED (真实)' : 'SIM (模拟)') }}
                    </span>
                    <p class="mt-2 mb-0 text-truncate" style="max-width: 800px;">{{ log.prompt?.text }}</p>
                  </div>
                  <div class="text-end">
                    <div :class="log.compile?.success ? 'text-success' : 'text-danger'">
                      {{ log.compile?.success ? '生成成功' : '生成失败' }}
                    </div>
                    <small class="text-muted">{{ log.generation?.latencyMs }}ms</small>
                  </div>
                </div>
              </div>
              <div v-if="recentLogs.length === 0" class="p-4 text-center text-muted">
                等待数据接入...
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { useFilterStore } from '../stores/filterStore'
import axios from 'axios'

// 数据
const stats = ref({})
const domainData = ref([])
const complexityData = ref([])
const errorData = ref([])
const timeseriesData = ref([])
const matrixData = ref([])
const recentLogs = ref([])
const refreshInterval = ref(null)

// 全局筛选条件 (跨页面持久化)
const filterStore = useFilterStore()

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
  const params = filterStore.buildDateParams()
  try {
    const [statsRes, domainRes, complexityRes, errorRes, timeseriesRes, matrixRes] = await Promise.all([
      axios.get('/api/logs/statistics/overall'),
      axios.get('/api/logs/statistics/domain', { params }),
      axios.get('/api/logs/statistics/complexity', { params }),
      axios.get('/api/logs/statistics/errors', { params }),
      axios.get('/api/logs/statistics/timeseries', { params: { interval: 'day', ...params } }),
      axios.get('/api/logs/statistics/matrix', { params })
    ])
    
    stats.value = statsRes.data
    domainData.value = domainRes.data
    complexityData.value = complexityRes.data
    errorData.value = errorRes.data
    timeseriesData.value = timeseriesRes.data
    matrixData.value = matrixRes.data
    
    // 获取最近5条日志作为活动流
    const recentRes = await axios.post('/api/logs/query', { page: 0, size: 5, sortBy: 'timestamp', sortOrder: 'desc' })
    recentLogs.value = recentRes.data.content

    await nextTick()
    renderCharts()
  } catch (error) {
    console.error('加载数据失败:', error)
  }
}

function formatDate(dateStr) {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleTimeString('zh-CN')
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
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: domainData.value.map(d => d.domain),
      axisLabel: { color: '#475569', rotate: 45 },
      axisLine: { lineStyle: { color: '#e2e8f0' } }
    },
    yAxis: [
      { type: 'value', name: '数量', axisLabel: { color: '#475569' }, splitLine: { lineStyle: { color: '#e2e8f0' } } },
      { type: 'value', name: '成功率(%)', axisLabel: { color: '#475569' }, splitLine: { show: false } }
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
    tooltip: { trigger: 'item' },
    legend: { orient: 'vertical', right: '5%', top: 'center', textStyle: { color: '#475569' } },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      center: ['40%', '50%'],
      itemStyle: { borderRadius: 10, borderColor: '#ffffff', borderWidth: 2 },
      label: { 
        show: true, 
        formatter: '{b}\n{d}%', 
        color: '#0f172a',
        minShowLabelAngle: 0 // 💡 专家修正：强制显示所有标签，杜绝“其他”归并
      },
      data: [1, 2, 3, 4, 5].map((level) => {
        // 💡 专家修正：确保 1-5 级全部展示，即使某项数据为 0
        const d = complexityData.value.find(item => item.complexity === level) || { total: 0 };
        return {
          value: d.total,
          name: `复杂度 ${level}`,
          itemStyle: { 
            color: ['#14b8a6', '#0ea5e9', '#f59e0b', '#ef4444', '#8b5cf6'][level - 1] 
          }
        };
      })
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
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'value', axisLabel: { color: '#475569' }, splitLine: { lineStyle: { color: '#e2e8f0' } } },
    yAxis: {
      type: 'category',
      data: errorData.value.map(d => d.errorType),
      axisLabel: { color: '#475569' }
    },
    series: [{
      type: 'bar',
      data: errorData.value.map((d, i) => ({
        value: d.count,
        // 💡 专家修正：使用取模运算分配颜色，防止颜色用尽后回退到默认绿色
        itemStyle: { color: colors[i % colors.length] }
      })),
      label: { 
        show: true, 
        position: 'right', 
        color: '#0f172a',
        fontWeight: 'bold'
      }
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
    tooltip: { trigger: 'axis' },
    legend: { data: ['总数', '成功数', '成功率'], textStyle: { color: '#475569' }, top: 0 },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: data.map(d => d.date),
      axisLabel: { color: '#475569', rotate: 45 }
    },
    yAxis: [
      { type: 'value', name: '数量', axisLabel: { color: '#475569' }, splitLine: { lineStyle: { color: '#e2e8f0' } } },
      { type: 'value', name: '成功率(%)', axisLabel: { color: '#475569' }, splitLine: { show: false } }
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
      formatter: p => `${domains[p.data[0]]} - 复杂度${complexities[p.data[1]]}<br/>成功率: ${p.data[2]}%`
    },
    grid: { left: '15%', right: '10%', top: '10%', bottom: '15%' },
    xAxis: { type: 'category', data: domains, axisLabel: { color: '#475569', rotate: 45 } },
    yAxis: { type: 'category', data: complexities.map(c => `复杂度 ${c}`), axisLabel: { color: '#475569' } },
    visualMap: {
      min: 0, max: 100, calculable: true, orient: 'horizontal', left: 'center', bottom: '0%',
      inRange: { color: ['#ef4444', '#f59e0b', '#10b981'] },
      textStyle: { color: '#475569' }
    },
    series: [{
      type: 'heatmap',
      data: heatmapData,
      label: { show: true, formatter: p => p.data[2] + '%', color: '#fff', fontSize: 11 }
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
  
  // 设置自动刷新 (10秒一次)
  refreshInterval.value = setInterval(() => {
    loadData()
  }, 10000)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  Object.values(charts).forEach(chart => chart?.dispose())
  
  if (refreshInterval.value) {
    clearInterval(refreshInterval.value)
  }
})
</script>

<style scoped>
.chart-container {
  height: 300px;
}

.stat-card {
  background: white;
  padding: 20px;
  border-radius: 12px;
  display: flex;
  flex-direction: column;
  align-items: center;
  box-shadow: 0 4px 6px -1px rgb(0 0 0 / 0.1);
  transition: transform 0.2s;
}

.stat-card:hover {
  transform: translateY(-5px);
}

.stat-icon {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  margin-bottom: 12px;
}

.stat-icon.primary { background: #e0e7ff; color: #6366f1; }
.stat-icon.success { background: #d1fae5; color: #10b981; }
.stat-icon.warning { background: #fef3c7; color: #f59e0b; }
.stat-icon.danger { background: #fee2e2; color: #ef4444; }

.stat-value {
  font-size: 24px;
  font-weight: 700;
  color: #0f172a;
}

.stat-label {
  font-size: 14px;
  color: #64748b;
  margin-top: 4px;
}

.pulse {
  display: inline-block;
  animation: pulse-animation 2s infinite;
}

@keyframes pulse-animation {
  0% { opacity: 1; }
  50% { opacity: 0.5; }
  100% { opacity: 1; }
}

.feed-item {
  transition: background 0.3s;
}

.feed-item:hover {
  background: #f8fafc;
}
</style>
