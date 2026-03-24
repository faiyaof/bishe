<template>
  <div class="statistics-page">
    <div class="row g-4">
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
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import axios from 'axios'

const clarityChart = ref(null)
const codeLengthChart = ref(null)
const tokenChart = ref(null)
const latencyChart = ref(null)

let charts = {}

async function loadData() {
  try {
    const clarityRes = await axios.get('/api/logs/statistics/clarity')
    renderClarityChart(clarityRes.data)
    renderCodeLengthChart()
    renderTokenChart()
    renderLatencyChart()
  } catch (error) {
    console.error('加载数据失败:', error)
  }
}

function renderClarityChart(data) {
  if (!clarityChart.value) return
  if (charts.clarity) charts.clarity.dispose()
  charts.clarity = echarts.init(clarityChart.value)
  
  const option = {
    tooltip: { trigger: 'axis', backgroundColor: '#1e293b', borderColor: '#334155', textStyle: { color: '#f1f5f9' } },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: data.map(d => `${d.clarityMin || 0}%-${d.clarityMax || 100}%`),
      axisLabel: { color: '#94a3b8', rotate: 30, fontSize: 10 }
    },
    yAxis: { type: 'value', name: '成功率(%)', axisLabel: { color: '#94a3b8' }, splitLine: { lineStyle: { color: '#334155' } } },
    series: [{
      type: 'bar',
      data: data.map(d => d.successRate),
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

function renderCodeLengthChart() {
  if (!codeLengthChart.value) return
  if (charts.codeLength) charts.codeLength.dispose()
  charts.codeLength = echarts.init(codeLengthChart.value)
  
  const option = {
    tooltip: { trigger: 'axis', backgroundColor: '#1e293b', borderColor: '#334155', textStyle: { color: '#f1f5f9' } },
    xAxis: { type: 'category', data: ['<20行', '20-50行', '50-100行', '>100行'], axisLabel: { color: '#94a3b8' } },
    yAxis: { type: 'value', name: '失败率(%)', axisLabel: { color: '#94a3b8' }, splitLine: { lineStyle: { color: '#334155' } } },
    series: [{
      type: 'line',
      data: [15, 25, 40, 55],
      smooth: true,
      lineStyle: { color: '#ef4444', width: 3 },
      areaStyle: { color: 'rgba(239, 68, 68, 0.2)' },
      itemStyle: { color: '#ef4444' }
    }]
  }
  charts.codeLength.setOption(option)
}

function renderTokenChart() {
  if (!tokenChart.value) return
  if (charts.token) charts.token.dispose()
  charts.token = echarts.init(tokenChart.value)
  
  const option = {
    tooltip: { trigger: 'item', backgroundColor: '#1e293b', borderColor: '#334155', textStyle: { color: '#f1f5f9' } },
    series: [{
      type: 'pie',
      radius: '70%',
      data: [
        { value: 30, name: '<50', itemStyle: { color: '#10b981' } },
        { value: 40, name: '50-150', itemStyle: { color: '#6366f1' } },
        { value: 20, name: '150-300', itemStyle: { color: '#f59e0b' } },
        { value: 10, name: '>300', itemStyle: { color: '#ef4444' } }
      ],
      label: { color: '#f1f5f9' }
    }]
  }
  charts.token.setOption(option)
}

function renderLatencyChart() {
  if (!latencyChart.value) return
  if (charts.latency) charts.latency.dispose()
  charts.latency = echarts.init(latencyChart.value)
  
  const option = {
    tooltip: { trigger: 'axis', backgroundColor: '#1e293b', borderColor: '#334155', textStyle: { color: '#f1f5f9' } },
    xAxis: { type: 'category', data: ['<500ms', '500-1s', '1-2s', '2-5s', '>5s'], axisLabel: { color: '#94a3b8' } },
    yAxis: { type: 'value', name: '数量', axisLabel: { color: '#94a3b8' }, splitLine: { lineStyle: { color: '#334155' } } },
    series: [{
      type: 'bar',
      data: [200, 350, 250, 150, 50],
      itemStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#8b5cf6' },
          { offset: 1, color: '#ef4444' }
        ])
      }
    }]
  }
  charts.latency.setOption(option)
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
