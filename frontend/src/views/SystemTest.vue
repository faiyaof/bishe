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

        <!-- AI响应 -->
        <div class="ai-response" v-if="aiResponse">
          <h6>AI分析结果</h6>
          <div class="response-content">
            <pre>{{ aiResponse }}</pre>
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
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import axios from 'axios'

const testing = ref(false)
const testProgress = ref([])
const testResults = ref(null)

const storageBatchSize = ref(100)
const concurrentThreads = ref(10)
const operationsPerThread = ref(100)

const aiStatus = ref(null)
const aiLoading = ref(false)
const aiResponse = ref('')
const aiQuestion = ref('')
const showAiChat = ref(false)

const optimizationReport = ref(null)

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
  const userStr = localStorage.getItem('user')
  if (userStr) {
    const user = JSON.parse(userStr)
    return { 'X-Username': user.username }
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

  try {
    // 获取日志摘要
    const logsRes = await axios.post('/api/logs/query', { page: 0, size: 100 }, { headers: getHeaders() })
    const logs = logsRes.data.content || logsRes.data
    const summary = `共${logs.length}条日志，成功${logs.filter(l => l.compile?.success).length}条`

    const res = await axios.post('/api/test/ai/analyze', { logSummary: summary }, { headers: getHeaders() })
    aiResponse.value = res.data.content || JSON.stringify(res.data.parsedContent || res.data, null, 2)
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

  try {
    const analysisData = {
      performance: testResults.value?.performance,
      accuracy: testResults.value?.accuracy
    }

    const res = await axios.post('/api/test/ai/suggestions', analysisData, { headers: getHeaders() })
    aiResponse.value = res.data.content || JSON.stringify(res.data.parsedContent || res.data, null, 2)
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

  try {
    const res = await axios.post('/api/test/ai/anomaly-patterns', { anomalies: [] }, { headers: getHeaders() })
    aiResponse.value = res.data.content || JSON.stringify(res.data.parsedContent || res.data, null, 2)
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

.page-header {
  margin-bottom: 20px;
}

.page-header h2 {
  color: #fff;
  margin-bottom: 5px;
}

.page-header p {
  color: #94a3b8;
  margin: 0;
}

.metric {
  text-align: center;
  padding: 10px;
  background: rgba(255, 255, 255, 0.05);
  border-radius: 8px;
}

.metric-value {
  font-size: 1.5rem;
  font-weight: bold;
  color: #fff;
}

.metric-label {
  font-size: 0.8rem;
  color: #94a3b8;
}

.evaluation {
  padding: 8px 12px;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.05);
  font-size: 0.9rem;
}

.progress-log {
  max-height: 200px;
  overflow-y: auto;
  background: rgba(0, 0, 0, 0.2);
  border-radius: 8px;
  padding: 10px;
}

.log-entry {
  padding: 5px 10px;
  border-radius: 4px;
  margin-bottom: 5px;
  display: flex;
  gap: 10px;
}

.log-entry.info {
  background: rgba(59, 130, 246, 0.1);
  color: #60a5fa;
}

.log-entry.success {
  background: rgba(16, 185, 129, 0.1);
  color: #34d399;
}

.log-entry.error {
  background: rgba(239, 68, 68, 0.1);
  color: #f87171;
}

.log-time {
  color: #64748b;
  font-size: 0.8rem;
}

.ai-response {
  background: rgba(0, 0, 0, 0.2);
  border-radius: 8px;
  padding: 15px;
}

.ai-response pre {
  color: #e2e8f0;
  white-space: pre-wrap;
  margin: 0;
  font-size: 0.9rem;
}

.health-score {
  font-size: 3rem;
  font-weight: bold;
  text-align: center;
  padding: 20px;
  border-radius: 50%;
  width: 120px;
  height: 120px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto;
}

.score-excellent {
  background: linear-gradient(135deg, #10b981, #059669);
  color: #fff;
}

.score-good {
  background: linear-gradient(135deg, #3b82f6, #2563eb);
  color: #fff;
}

.score-fair {
  background: linear-gradient(135deg, #f59e0b, #d97706);
  color: #fff;
}

.score-poor {
  background: linear-gradient(135deg, #ef4444, #dc2626);
  color: #fff;
}

.suggestion-list .alert {
  margin-bottom: 10px;
}
</style>
