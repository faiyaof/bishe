<template>
  <div class="system-test-page">
    <div class="page-header">
      <h2>系统测试</h2>
      <p>测试系统性能、分析准确性及AI功能</p>
    </div>

    <!-- 测试控制面板 -->
    <div class="card mb-4">
      <div class="card-header">
        <h5 class="card-title">测试控制</h5>
      </div>
      <div class="card-body">
        <div class="row">
          <div class="col-md-3 mb-2">
            <button class="btn btn-primary w-100" @click="runFullTest" :disabled="testing">
              <i class="bi bi-play-circle"></i> 
              {{ testing ? '测试中...' : '运行完整测试' }}
            </button>
          </div>
          <div class="col-md-3 mb-2">
            <button class="btn btn-outline-primary w-100" @click="runPerformanceTest" :disabled="testing">
              <i class="bi bi-speedometer2"></i> 性能测试
            </button>
          </div>
          <div class="col-md-3 mb-2">
            <button class="btn btn-outline-success w-100" @click="runAccuracyTest" :disabled="testing">
              <i class="bi bi-bullseye"></i> 准确性验证
            </button>
          </div>
          <div class="col-md-3 mb-2">
            <button class="btn btn-outline-info w-100" @click="checkAiStatus" :disabled="testing">
              <i class="bi bi-robot"></i> AI状态检查
            </button>
          </div>
        </div>

        <!-- 存储测试参数 -->
        <div class="row mt-3">
          <div class="col-md-4">
            <label class="form-label">存储测试批次大小</label>
            <input type="number" class="form-control" v-model.number="storageBatchSize" min="10" max="1000">
          </div>
          <div class="col-md-4">
            <label class="form-label">并发线程数</label>
            <input type="number" class="form-control" v-model.number="concurrentThreads" min="1" max="50">
          </div>
          <div class="col-md-4">
            <label class="form-label">每线程操作数</label>
            <input type="number" class="form-control" v-model.number="operationsPerThread" min="10" max="500">
          </div>
        </div>
      </div>
    </div>

    <!-- 管理员：真实日志数据生成器 (API 模式) -->
    <div class="card mb-4 border-primary" v-if="isAdmin">
      <div class="card-header bg-primary text-white d-flex justify-content-between align-items-center">
        <h5 class="card-title mb-0"><i class="bi bi-cloud-download"></i> 真实日志数据生成器 (API 模式)</h5>
        <span class="badge bg-light text-primary">ADMIN ONLY</span>
      </div>
      <div class="card-body">
        <div class="row g-3 mb-3">
          <div class="col-md-4">
            <label class="form-label">API Key</label>
            <input type="password" class="form-control" v-model="generatorStore.config.apiKey" placeholder="sk-..." :disabled="generatorStore.isGenerating">
          </div>
          <div class="col-md-4">
            <label class="form-label">Base URL (Endpoint)</label>
            <input type="text" class="form-control" v-model="generatorStore.config.baseUrl" placeholder="https://api.deepseek.com" :disabled="generatorStore.isGenerating">
          </div>
          <div class="col-md-2">
            <label class="form-label">模型名称</label>
            <input type="text" class="form-control" v-model="generatorStore.config.model" placeholder="deepseek-coder" :disabled="generatorStore.isGenerating">
          </div>
          <div class="col-md-2">
            <label class="form-label">生成总量</label>
            <input type="number" class="form-control" v-model.number="generatorStore.config.totalTarget" min="10" step="50" :disabled="generatorStore.isGenerating">
          </div>
        </div>
        
        <div class="d-flex align-items-center gap-3">
          <button class="btn btn-primary px-4" @click="generatorStore.startGeneration()" v-if="!generatorStore.isGenerating">
            <i class="bi bi-play-fill"></i> 开始生成
          </button>
          <button class="btn btn-danger px-4" @click="generatorStore.stopGeneration()" v-else>
            <i class="bi bi-stop-fill"></i> 停止生成
          </button>
          
          <div class="flex-grow-1" v-if="generatorStore.isGenerating || generatorStore.generatedLogs > 0 || generatorStore.statusMessage">
            <div class="d-flex justify-content-between small text-muted mb-1" v-if="generatorStore.totalLogs > 0">
              <span>进度: {{ generatorStore.generatedLogs }} / {{ generatorStore.totalLogs }}</span>
              <span>{{ generatorStore.progress }}%</span>
            </div>
            <div class="progress mb-2" style="height: 10px;" v-if="generatorStore.totalLogs > 0">
              <div class="progress-bar progress-bar-striped progress-bar-animated" 
                   :style="{width: generatorStore.progress + '%'}"></div>
            </div>
            <div class="alert alert-sm mb-0 py-1 px-2 d-flex justify-content-between align-items-center" 
                 :class="{'alert-info': generatorStore.statusType === 'info', 'alert-success': generatorStore.statusType === 'success', 'alert-warning': generatorStore.statusType === 'warning', 'alert-danger': generatorStore.statusType === 'error'}"
                 v-if="generatorStore.statusMessage">
              <span><i class="bi" :class="{'bi-info-circle': generatorStore.statusType === 'info', 'bi-check-circle': generatorStore.statusType === 'success', 'bi-exclamation-triangle': generatorStore.statusType === 'warning' || generatorStore.statusType === 'error'}"></i> {{ generatorStore.statusMessage }}</span>
              <button type="button" class="btn-close" style="font-size: 0.6rem;" @click="generatorStore.resetStatus()" v-if="generatorStore.isFinished"></button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 测试进度 -->
    <div class="card mb-4" v-if="testProgress.length > 0">
      <div class="card-header">
        <h5 class="card-title">测试进度</h5>
      </div>
      <div class="card-body">
        <div class="progress-log">
          <div v-for="(log, index) in testProgress" :key="index" class="log-entry" :class="log.type">
            <span class="log-time">{{ log.time }}</span>
            <span class="log-message">{{ log.message }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- 测试结果 -->
    <div class="row" v-if="testResults">
      <!-- 性能测试结果 -->
      <div class="col-md-6 mb-4" v-if="testResults.performance">
        <div class="card h-100">
          <div class="card-header bg-primary text-white">
            <h5 class="card-title mb-0">
              <i class="bi bi-speedometer2"></i> 性能测试结果
            </h5>
          </div>
          <div class="card-body">
            <!-- 存储效率 -->
            <div class="mb-4" v-if="testResults.performance.storage">
              <h6 class="text-muted">日志存储效率</h6>
              <div class="row">
                <div class="col-6">
                  <div class="metric">
                    <div class="metric-value">{{ testResults.performance.storage.throughputPerSecond || 0 }}</div>
                    <div class="metric-label">条/秒</div>
                  </div>
                </div>
                <div class="col-6">
                  <div class="metric">
                    <div class="metric-value">{{ testResults.performance.storage.avgInsertTimeMs || 0 }}ms</div>
                    <div class="metric-label">平均插入时间</div>
                  </div>
                </div>
              </div>
              <div class="evaluation mt-2" :class="getEvaluationClass(testResults.performance.storage.evaluation)">
                {{ testResults.performance.storage.evaluation }}
              </div>
            </div>

            <!-- 查询性能 -->
            <div v-if="testResults.performance.query">
              <h6 class="text-muted">查询响应速度</h6>
              <table class="table table-sm">
                <thead>
                  <tr>
                    <th>查询类型</th>
                    <th>平均时间</th>
                    <th>最长时间</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="(test, key) in testResults.performance.query.queryTests" :key="key">
                    <td>{{ test.name }}</td>
                    <td>{{ test.avgTimeMs }}ms</td>
                    <td>{{ test.maxTimeMs }}ms</td>
                  </tr>
                </tbody>
              </table>
              <div class="evaluation mt-2" :class="getEvaluationClass(testResults.performance.query.evaluation)">
                {{ testResults.performance.query.evaluation }}
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 准确性验证结果 -->
      <div class="col-md-6 mb-4" v-if="testResults.accuracy">
        <div class="card h-100">
          <div class="card-header bg-success text-white">
            <h5 class="card-title mb-0">
              <i class="bi bi-bullseye"></i> 准确性验证结果
            </h5>
          </div>
          <div class="card-body">
            <!-- 预测准确性 -->
            <div class="mb-4" v-if="testResults.accuracy.prediction">
              <h6 class="text-muted">预测准确性</h6>
              <div class="row">
                <div class="col-4">
                  <div class="metric">
                    <div class="metric-value text-primary">{{ testResults.accuracy.prediction.accuracy || 0 }}%</div>
                    <div class="metric-label">准确率</div>
                  </div>
                </div>
                <div class="col-4">
                  <div class="metric">
                    <div class="metric-value text-success">{{ testResults.accuracy.prediction.metrics?.precision || 0 }}%</div>
                    <div class="metric-label">精确率</div>
                  </div>
                </div>
                <div class="col-4">
                  <div class="metric">
                    <div class="metric-value text-info">{{ testResults.accuracy.prediction.metrics?.f1Score || 0 }}%</div>
                    <div class="metric-label">F1分数</div>
                  </div>
                </div>
              </div>
              <div class="evaluation mt-2" :class="getEvaluationClass(testResults.accuracy.prediction.evaluation)">
                {{ testResults.accuracy.prediction.evaluation }}
              </div>
            </div>

            <!-- 特征重要性验证 -->
            <div class="mb-4" v-if="testResults.accuracy.features">
              <h6 class="text-muted">特征重要性验证</h6>
              <div class="progress" style="height: 25px;">
                <div class="progress-bar bg-success" 
                     :style="{width: (testResults.accuracy.features.validFeaturesCount / testResults.accuracy.features.totalFeaturesCount * 100) + '%'}">
                  {{ testResults.accuracy.features.validFeaturesCount }}/{{ testResults.accuracy.features.totalFeaturesCount }} 有效
                </div>
              </div>
            </div>

            <!-- 异常检测验证 -->
            <div v-if="testResults.accuracy.anomaly">
              <h6 class="text-muted">异常检测验证</h6>
              <div class="row">
                <div class="col-6">
                  <small>异常中失败率</small>
                  <div class="fw-bold text-danger">{{ testResults.accuracy.anomaly.anomalyFailureRate || 0 }}%</div>
                </div>
                <div class="col-6">
                  <small>总体失败率</small>
                  <div class="fw-bold text-secondary">{{ testResults.accuracy.anomaly.overallFailureRate || 0 }}%</div>
                </div>
              </div>
              <div class="evaluation mt-2" :class="getEvaluationClass(testResults.accuracy.anomaly.evaluation)">
                {{ testResults.accuracy.anomaly.evaluation }}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- AI分析面板 -->
    <div class="card mb-4">
      <div class="card-header bg-info text-white">
        <h5 class="card-title mb-0">
          <i class="bi bi-robot"></i> AI智能分析 (DeepSeek)
        </h5>
      </div>
      <div class="card-body">
        <!-- AI状态 -->
        <div class="mb-3" v-if="aiStatus">
          <span class="badge" :class="aiStatus.connected ? 'bg-success' : 'bg-danger'">
            {{ aiStatus.connected ? '已连接' : '未连接' }}
          </span>
          <small class="text-muted ms-2">{{ aiStatus.message }}</small>
        </div>

        <!-- AI操作按钮 -->
        <div class="row mb-3">
          <div class="col-md-3">
            <button class="btn btn-outline-info w-100" @click="aiAnalyzeLogs" :disabled="aiLoading">
              <i class="bi bi-graph-up"></i> 分析日志
            </button>
          </div>
          <div class="col-md-3">
            <button class="btn btn-outline-success w-100" @click="aiGenerateSuggestions" :disabled="aiLoading">
              <i class="bi bi-lightbulb"></i> 优化建议
            </button>
          </div>
          <div class="col-md-3">
            <button class="btn btn-outline-warning w-100" @click="aiAnalyzeAnomalies" :disabled="aiLoading">
              <i class="bi bi-exclamation-triangle"></i> 异常分析
            </button>
          </div>
          <div class="col-md-3">
            <button class="btn btn-outline-primary w-100" @click="showAiChat = !showAiChat">
              <i class="bi bi-chat-dots"></i> AI问答
            </button>
          </div>
        </div>

        <!-- AI问答 -->
        <div class="mb-3" v-if="showAiChat">
          <div class="input-group">
            <input type="text" class="form-control" v-model="aiQuestion" placeholder="输入您的问题..." @keyup.enter="askAi">
            <button class="btn btn-primary" @click="askAi" :disabled="aiLoading || !aiQuestion">
              {{ aiLoading ? '思考中...' : '提问' }}
            </button>
          </div>
        </div>

        <!-- AI分析结果看板 (Premium 视觉重构版) -->
        <div class="ai-analysis-dashboard" v-if="aiResponse || hasParsedData">
          <div class="dashboard-header d-flex justify-content-between align-items-center">
            <span><i class="bi bi-stars text-warning me-2"></i>AI 智能洞察报告</span>
            <span class="badge bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25">DeepSeek-V3</span>
          </div>
          
          <div class="dashboard-content">
            <!-- 核心摘要卡片 -->
            <div class="insight-card summary-card" v-if="aiParsedResults.summary">
              <div class="card-tag">核心摘要</div>
              <p class="mb-0 text-white-50">{{ aiParsedResults.summary }}</p>
            </div>

            <div class="row">
              <!-- 关键趋势 -->
              <div class="col-md-6 mb-3" v-if="aiParsedResults.trends && Object.keys(aiParsedResults.trends).length > 0">
                <div class="insight-card h-100">
                  <div class="insight-title"><i class="bi bi-graph-up-arrow me-2 text-info"></i>运行趋势</div>
                  <ul class="insight-list">
                    <li v-for="(v, k) in aiParsedResults.trends" :key="k">
                      <span class="label">{{ formatKey(k) }}:</span> {{ v }}
                    </li>
                  </ul>
                </div>
              </div>

              <!-- 影响因素 -->
              <div class="col-md-6 mb-3" v-if="aiParsedResults.factors">
                <div class="insight-card h-100">
                  <div class="insight-title"><i class="bi bi-diagram-3 me-2 text-primary"></i>关键因素分析</div>
                  <div class="factor-group" v-for="(list, type) in aiParsedResults.factors" :key="type">
                    <span class="badge rounded-pill mb-2" :class="type.includes('primary') ? 'bg-danger bg-opacity-25 text-danger border border-danger border-opacity-25' : 'bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25'">{{ type.includes('primary') ? '主要因素' : '次要因素' }}</span>
                    <ul class="insight-list mt-1">
                       <li v-for="item in (Array.isArray(list) ? list : [list])" :key="item">{{ item }}</li>
                    </ul>
                  </div>
                </div>
              </div>
            </div>

            <!-- 改进建议与瓶颈 -->
            <div class="insight-card suggestion-card" v-if="(aiParsedResults.suggestions && aiParsedResults.suggestions.length > 0) || (aiParsedResults.bottlenecks && aiParsedResults.bottlenecks.length > 0)">
              <div class="insight-title"><i class="bi bi-lightbulb-fill me-2 text-warning"></i>优化路线图</div>
              
              <div v-if="aiParsedResults.bottlenecks && aiParsedResults.bottlenecks.length > 0" class="mb-3">
                <div class="small-label text-danger mb-2">识别到的系统瓶颈：</div>
                <div class="bottleneck-list">
                  <div class="bottleneck-item" v-for="b in aiParsedResults.bottlenecks" :key="b">
                    <i class="bi bi-exclamation-octagon-fill text-danger me-2"></i>{{ b }}
                  </div>
                </div>
              </div>

              <div class="suggestion-tags" v-if="aiParsedResults.suggestions && aiParsedResults.suggestions.length > 0">
                <div class="s-tag" v-for="s in aiParsedResults.suggestions" :key="s">
                  <i class="bi bi-check2-circle me-1"></i>{{ s }}
                </div>
              </div>
            </div>

            <!-- 后退兜底: 如果不是JSON格式则直接显示纯文本 (如问答模式) -->
            <div class="insight-card" v-if="!hasParsedData && aiResponse">
              <div class="insight-title">AI 回复</div>
              <p class="raw-text">{{ aiResponse }}</p>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 优化效果评估报告 -->
    <div class="card" v-if="optimizationReport">
      <div class="card-header bg-warning">
        <h5 class="card-title mb-0">
          <i class="bi bi-file-earmark-text"></i> 优化效果评估报告
        </h5>
      </div>
      <div class="card-body">
        <div class="row">
          <div class="col-md-6">
            <h6>系统健康度评分</h6>
            <div class="health-score" :class="getHealthScoreClass(healthScore)">
              {{ healthScore }}分
            </div>
          </div>
          <div class="col-md-6">
            <h6>关键指标</h6>
            <ul class="list-group">
              <li class="list-group-item d-flex justify-content-between">
                <span>存储效率</span>
                <span :class="getMetricClass(optimizationReport.storageScore)">
                  {{ optimizationReport.storageScore || 'N/A' }}
                </span>
              </li>
              <li class="list-group-item d-flex justify-content-between">
                <span>查询性能</span>
                <span :class="getMetricClass(optimizationReport.queryScore)">
                  {{ optimizationReport.queryScore || 'N/A' }}
                </span>
              </li>
              <li class="list-group-item d-flex justify-content-between">
                <span>分析准确性</span>
                <span :class="getMetricClass(optimizationReport.accuracyScore)">
                  {{ optimizationReport.accuracyScore || 'N/A' }}
                </span>
              </li>
            </ul>
          </div>
        </div>

        <div class="mt-4" v-if="optimizationReport.suggestions">
          <h6>改进建议</h6>
          <div class="suggestion-list">
            <div class="alert alert-info" v-for="(suggestion, index) in optimizationReport.suggestions" :key="index">
              {{ suggestion }}
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 保存当前结果 -->
    <div class="card mt-4" v-if="testResults">
      <div class="card-body d-flex align-items-center gap-3">
        <input type="text" class="form-control" style="max-width:300px" v-model="saveName" placeholder="为本次测试命名（可选）" />
        <button class="btn btn-success" @click="saveCurrentResult" :disabled="saving">
          <span v-if="saving" class="spinner-border spinner-border-sm me-1"></span>
          <i v-else class="bi bi-cloud-arrow-up me-1"></i>
          {{ saving ? '保存中...' : '保存本次测试结果' }}
        </button>
        <span v-if="saveMsg" :class="saveMsgClass">{{ saveMsg }}</span>
      </div>
    </div>

    <!-- 历史测试记录 -->
    <div class="card mt-4">
      <div class="card-header d-flex justify-content-between align-items-center">
        <h5 class="card-title mb-0"><i class="bi bi-clock-history me-2"></i>历史测试记录</h5>
        <button class="btn btn-outline-secondary btn-sm" @click="loadHistory">
          <i class="bi bi-arrow-clockwise"></i> 刷新
        </button>
      </div>
      <div class="card-body">
        <div v-if="historyList.length === 0" class="text-center text-muted py-3">暂无记录</div>
        <div class="table-responsive" v-else>
          <table class="table table-hover table-sm">
            <thead>
              <tr>
                <th>测试名称</th>
                <th>时间</th>
                <th>存储吞吐(条/s)</th>
                <th>平均查询(ms)</th>
                <th>预测准确率</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="rec in historyList" :key="rec.id">
                <td>{{ rec.testName }}</td>
                <td>{{ formatDate(rec.createdAt) }}</td>
                <td>{{ rec.result?.performance?.storage?.throughputPerSecond ?? '—' }}</td>
                <td>{{ rec.result?.performance?.query?.avgTimeMs ?? '—' }}</td>
                <td>{{ rec.result?.accuracy?.prediction?.accuracy != null ? rec.result.accuracy.prediction.accuracy + '%' : '—' }}</td>
                <td>
                  <button class="btn btn-outline-danger btn-sm" @click="deleteRecord(rec.id)">
                    <i class="bi bi-trash"></i>
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import axios from 'axios'
import { useGeneratorStore } from '../stores/generatorStore'

const userStr = localStorage.getItem('user')
const isAdmin = ref(userStr ? JSON.parse(userStr).role === 'ADMIN' : false)

const generatorStore = useGeneratorStore()

// ---- 历史记录 ----
const historyList = ref([])
const saveName = ref('')
const saving = ref(false)
const saveMsg = ref('')
const saveMsgClass = ref('text-success')

async function loadHistory() {
  try {
    const res = await axios.get('/api/test/records')
    historyList.value = res.data
  } catch (e) {
    console.error('加载历史记录失败', e)
  }
}

async function saveCurrentResult() {
  if (!testResults.value) return
  saving.value = true
  saveMsg.value = ''
  try {
    const name = saveName.value.trim() || `测试记录 ${new Date().toLocaleString('zh-CN')}`
    await axios.post('/api/test/records/save', { testName: name, result: testResults.value })
    saveMsg.value = '保存成功'
    saveMsgClass.value = 'text-success small'
    saveName.value = ''
    loadHistory()
  } catch (e) {
    saveMsg.value = '保存失败: ' + (e.response?.data?.message || e.message)
    saveMsgClass.value = 'text-danger small'
  } finally {
    saving.value = false
  }
}

async function deleteRecord(id) {
  if (!confirm('确认删除此记录？')) return
  try {
    await axios.delete(`/api/test/records/${id}`)
    historyList.value = historyList.value.filter(r => r.id !== id)
  } catch (e) {
    alert('删除失败')
  }
}

function formatDate(dt) {
  if (!dt) return ''
  return new Date(dt).toLocaleString('zh-CN')
}

onMounted(() => {
  loadHistory()
})

const testing = ref(false)
const testProgress = ref([])
const testResults = ref(null)

const storageBatchSize = ref(100)
const concurrentThreads = ref(10)
const operationsPerThread = ref(100)

const aiStatus = ref(null)
const aiLoading = ref(false)
const aiResponse = ref('')
const aiRawData = ref(null) // 记录完整原始响应以便解析
const aiQuestion = ref('')
const showAiChat = ref(false)

const optimizationReport = ref(null)

// 智能解构 AI 返回的业务数据
const aiParsedResults = computed(() => {
  if (!aiRawData.value) return {}
  const data = aiRawData.value.parsedContent || aiRawData.value
  
  // 兼容不同接口返回的字段名
  return {
    summary: data.summary || data.probability_analysis || data.answer || data.content,
    trends: data.trends || {},
    factors: data.factors || data.rootCauses || data.primary_factors,
    suggestions: data.suggestions || data.preventions || data.improvement_suggestions || data.secondary_factors,
    bottlenecks: data.bottlenecks || data.risks || data.patterns
  }
})

const hasParsedData = computed(() => {
  const p = aiParsedResults.value
  // 只要有一个核心业务字段有数，就认为是结构化数据
  return !!(p.summary && (p.trends || p.factors || p.suggestions || p.bottlenecks))
})

const formatKey = (key) => {
  const map = {
    'success_rate_trend': '成功率趋势',
    'failure_concentration': '失败分布',
    'performance_trend': '性能瓶颈',
    'stability': '系统稳定性'
  }
  return map[key] || key
}

// 计算健康分数
const healthScore = computed(() => {
  if (!testResults.value) return 0
  let score = 0
  let count = 0

  if (testResults.value.performance?.storage?.throughputPerSecond) {
    const throughput = testResults.value.performance.storage.throughputPerSecond
    score += Math.min(100, throughput / 10)
    count++
  }

  if (testResults.value.accuracy?.prediction?.accuracy) {
    score += testResults.value.accuracy.prediction.accuracy
    count++
  }

  return count > 0 ? Math.round(score / count) : 0
})

// 添加进度日志
function addProgressLog(message, type = 'info') {
  const time = new Date().toLocaleTimeString()
  testProgress.value.push({ time, message, type })
}

// 获取请求头
function getHeaders() {
  const token = localStorage.getItem('token')
  if (token) {
    return { Authorization: `Bearer ${token}` }
  }
  return {}
}

// 运行完整测试
async function runFullTest() {
  testing.value = true
  testProgress.value = []
  testResults.value = null
  optimizationReport.value = null

  addProgressLog('开始运行完整系统测试套件...', 'info')

  try {
    addProgressLog('1/3 执行性能测试...', 'info')
    const performanceRes = await axios.get('/api/test/performance/full', { headers: getHeaders() })

    addProgressLog('2/3 执行准确性验证...', 'info')
    const accuracyRes = await axios.get('/api/test/accuracy/full', { headers: getHeaders() })

    addProgressLog('3/3 检查AI服务状态...', 'info')
    const aiStatusRes = await axios.get('/api/test/ai/status', { headers: getHeaders() })

    testResults.value = {
      performance: performanceRes.data,
      accuracy: accuracyRes.data
    }
    aiStatus.value = aiStatusRes.data

    addProgressLog('生成优化评估报告...', 'info')
    generateOptimizationReport()

    addProgressLog('完整测试套件执行完成！', 'success')
  } catch (error) {
    console.error('测试失败:', error)
    addProgressLog('测试失败: ' + (error.response?.data?.message || error.message), 'error')
  } finally {
    testing.value = false
  }
}

// 运行性能测试
async function runPerformanceTest() {
  testing.value = true
  testProgress.value = []
  addProgressLog('开始性能测试...', 'info')

  try {
    const res = await axios.get('/api/test/performance/full', { headers: getHeaders() })
    if (!testResults.value) testResults.value = {}
    testResults.value.performance = res.data
    addProgressLog('性能测试完成', 'success')
  } catch (error) {
    addProgressLog('性能测试失败: ' + error.message, 'error')
  } finally {
    testing.value = false
  }
}

// 运行准确性测试
async function runAccuracyTest() {
  testing.value = true
  testProgress.value = []
  addProgressLog('开始准确性验证...', 'info')

  try {
    const res = await axios.get('/api/test/accuracy/full', { headers: getHeaders() })
    if (!testResults.value) testResults.value = {}
    testResults.value.accuracy = res.data
    addProgressLog('准确性验证完成', 'success')
  } catch (error) {
    addProgressLog('准确性验证失败: ' + error.message, 'error')
  } finally {
    testing.value = false
  }
}

// 检查AI状态
async function checkAiStatus() {
  try {
    const res = await axios.get('/api/test/ai/status', { headers: getHeaders() })
    aiStatus.value = res.data
  } catch (error) {
    aiStatus.value = { connected: false, message: '检查失败: ' + error.message }
  }
}

// AI分析日志
async function aiAnalyzeLogs() {
  aiLoading.value = true
  aiResponse.value = ''
  aiRawData.value = null

  try {
    // 获取日志摘要
    const logsRes = await axios.post('/api/logs/query', { page: 0, size: 100 }, { headers: getHeaders() })
    const logs = logsRes.data.content || logsRes.data
    const summary = `共${logs.length}条日志，成功${logs.filter(l => l.compile?.success).length}条`

    const res = await axios.post('/api/test/ai/analyze', { logSummary: summary }, { headers: getHeaders() })
    aiRawData.value = res.data
    aiResponse.value = res.data.content
  } catch (error) {
    aiResponse.value = '分析失败: ' + error.message
  } finally {
    aiLoading.value = false
  }
}

// AI生成优化建议
async function aiGenerateSuggestions() {
  aiLoading.value = true
  aiResponse.value = ''
  aiRawData.value = null

  try {
    const analysisData = {
      performance: testResults.value?.performance,
      accuracy: testResults.value?.accuracy
    }

    const res = await axios.post('/api/test/ai/suggestions', analysisData, { headers: getHeaders() })
    aiRawData.value = res.data
    aiResponse.value = res.data.content
  } catch (error) {
    aiResponse.value = '生成建议失败: ' + error.message
  } finally {
    aiLoading.value = false
  }
}

// AI分析异常
async function aiAnalyzeAnomalies() {
  aiLoading.value = true
  aiResponse.value = ''
  aiRawData.value = null

  try {
    const res = await axios.post('/api/test/ai/anomaly-patterns', { anomalies: [] }, { headers: getHeaders() })
    aiRawData.value = res.data
    aiResponse.value = res.data.content
  } catch (error) {
    aiResponse.value = '异常分析失败: ' + error.message
  } finally {
    aiLoading.value = false
  }
}

// AI问答
async function askAi() {
  if (!aiQuestion.value) return

  aiLoading.value = true
  const question = aiQuestion.value
  aiQuestion.value = ''

  try {
    const context = testResults.value ? JSON.stringify(testResults.value) : ''
    const res = await axios.post('/api/test/ai/ask', { question, context }, { headers: getHeaders() })
    aiResponse.value = res.data.answer || '无法回答该问题'
  } catch (error) {
    aiResponse.value = '问答失败: ' + error.message
  } finally {
    aiLoading.value = false
  }
}

// 生成优化报告
function generateOptimizationReport() {
  const report = {
    storageScore: testResults.value?.performance?.storage?.throughputPerSecond > 500 ? '优秀' : '良好',
    queryScore: testResults.value?.performance?.query?.evaluation?.includes('优秀') ? '优秀' : '良好',
    accuracyScore: testResults.value?.accuracy?.prediction?.accuracy > 70 ? '优秀' : '良好',
    suggestions: []
  }

  // 根据测试结果生成建议
  if (testResults.value?.performance?.storage?.throughputPerSecond < 100) {
    report.suggestions.push('存储性能较低，建议优化MongoDB索引或增加批量插入大小')
  }

  if (testResults.value?.accuracy?.prediction?.accuracy < 70) {
    report.suggestions.push('预测准确率偏低，建议增加训练数据或优化特征工程')
  }

  if (testResults.value?.accuracy?.anomaly?.enrichmentRatio < 1.5) {
    report.suggestions.push('异常检测效果一般，建议调整异常检测阈值')
  }

  if (report.suggestions.length === 0) {
    report.suggestions.push('系统运行状态良好，继续保持当前配置')
  }

  optimizationReport.value = report
}

// 获取评估样式类
function getEvaluationClass(evaluation) {
  if (!evaluation) return ''
  if (evaluation.includes('优秀')) return 'text-success'
  if (evaluation.includes('良好')) return 'text-info'
  if (evaluation.includes('一般')) return 'text-warning'
  return 'text-danger'
}

// 获取健康分数样式类
function getHealthScoreClass(score) {
  if (score >= 80) return 'score-excellent'
  if (score >= 60) return 'score-good'
  if (score >= 40) return 'score-fair'
  return 'score-poor'
}

// 获取指标样式类
function getMetricClass(value) {
  if (value === '优秀') return 'text-success fw-bold'
  if (value === '良好') return 'text-info fw-bold'
  if (value === '一般') return 'text-warning fw-bold'
  return 'text-danger fw-bold'
}

// 初始化检查AI状态
checkAiStatus()
</script>

<style scoped>
.system-test-page {
  padding: 0;
}

.page-header h2 {
  color: #334155;
  font-weight: 700;
  margin-bottom: 5px;
}

.page-header p {
  color: #64748b;
  margin: 0;
}

/* 恢复上方通用卡片的标准样式 (取消强制变黑) */
.card {
  margin-bottom: 1.5rem;
  border: 1px solid rgba(0, 0, 0, 0.125);
}

.card-header {
  font-weight: 600;
}

/* --- 仅针对 AI 智能分析看板的 Premium UI --- */
.ai-analysis-dashboard {
  background: linear-gradient(165deg, #0f172a 0%, #1e293b 100%);
  border-radius: 16px;
  border: 1px solid #3b82f666;
  padding: 24px;
  margin-top: 10px;
  box-shadow: 0 10px 25px rgba(0, 0, 0, 0.3);
  color: #f8fafc;
}

.dashboard-header {
  font-size: 1.15rem;
  font-weight: 700;
  margin-bottom: 20px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
  display: flex;
  align-items: center;
}

.insight-card {
  background: rgba(255, 255, 255, 0.05);
  border-radius: 12px;
  padding: 16px;
  border: 1px solid rgba(255, 255, 255, 0.08);
  margin-bottom: 16px;
}

.summary-card {
  border-left: 4px solid #3b82f6;
  background: linear-gradient(90deg, rgba(59, 130, 246, 0.15) 0%, rgba(255, 255, 255, 0.02) 100%);
}

.card-tag {
  font-size: 0.7rem;
  text-transform: uppercase;
  color: #60a5fa;
  font-weight: 800;
  margin-bottom: 6px;
}

.insight-title {
  font-weight: 700;
  margin-bottom: 12px;
  color: #cbd5e1;
  font-size: 0.95rem;
}

.insight-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.insight-list li {
  font-size: 0.9rem;
  margin-bottom: 8px;
  color: #94a3b8;
}

.label {
  color: #3b82f6;
  font-weight: 600;
  margin-right: 6px;
}

.s-tag {
  background: rgba(16, 185, 129, 0.1);
  color: #34d399;
  border: 1px solid rgba(16, 185, 129, 0.2);
  padding: 6px 12px;
  border-radius: 10px;
  font-size: 0.85rem;
  display: inline-block;
  margin-right: 8px;
  margin-bottom: 5px;
}

.bottleneck-item {
  color: #f87171;
  background: rgba(239, 68, 68, 0.1);
  padding: 6px 12px;
  border-radius: 8px;
  font-size: 0.85rem;
  margin-bottom: 6px;
}

.raw-text {
  white-space: pre-wrap;
  color: #cbd5e1;
  line-height: 1.6;
}

/* --- 恢复数值指标的清晰展示 --- */
.metric {
  text-align: center;
  padding: 10px;
  background: #f8fafc;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
}

.metric-value {
  font-size: 1.5rem;
  font-weight: 700;
  color: #1e293b;
}

.metric-label {
  font-size: 0.75rem;
  color: #64748b;
}

.progress-log {
  max-height: 200px;
  overflow-y: auto;
  background: #0f172a;
  color: #34d399;
  border-radius: 8px;
  padding: 12px;
  font-family: monospace;
  font-size: 0.85rem;
}

.health-score {
  font-size: 2.5rem;
  font-weight: bold;
  text-align: center;
  padding: 15px;
  border-radius: 50%;
  width: 100px;
  height: 100px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto;
  color: #fff;
}
</style>
