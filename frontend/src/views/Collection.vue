<template>
  <div class="collection-page">
    <h2 class="mb-4">数据采集中心</h2>

    <!-- Tab 导航 -->
    <ul class="nav nav-tabs mb-4" id="collectionTab">
      <li class="nav-item">
        <button class="nav-link" :class="{ active: activeTab === 'simulate' }" @click="activeTab = 'simulate'">
          <i class="bi bi-dice-5"></i> 模拟生成
        </button>
      </li>
      <li class="nav-item">
        <button class="nav-link" :class="{ active: activeTab === 'huggingface' }" @click="activeTab = 'huggingface'">
          <i class="bi bi-cloud-download"></i> HuggingFace 导入
        </button>
      </li>
      <li class="nav-item">
        <button class="nav-link" :class="{ active: activeTab === 'upload' }" @click="activeTab = 'upload'">
          <i class="bi bi-upload"></i> 文件上传
        </button>
      </li>
    </ul>

    <!-- ========== Tab 1: 模拟生成 ========== -->
    <div v-show="activeTab === 'simulate'">
      <div class="row">
        <div class="col-md-8">
          <div class="card">
            <div class="card-header">
              <h5 class="mb-0"><i class="bi bi-dice-5 me-2"></i>生成模拟日志</h5>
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
                :disabled="simLoading || !logCount || logCount < 1"
              >
                <span v-if="simLoading" class="spinner-border spinner-border-sm me-2"></span>
                {{ simLoading ? '生成中...' : '生成模拟日志' }}
              </button>

              <!-- 生成进度 -->
              <div v-if="simLoading || simProgress.message" class="mt-4">
                <div class="card border-primary">
                  <div class="card-body">
                    <h6 class="mb-2">
                      <i class="bi" :class="simLoading ? 'bi-arrow-repeat spin' : (simProgress.success ? 'bi-check-circle-fill text-success' : 'bi-x-circle-fill text-danger')"></i>
                      生成状态
                    </h6>
                    <p class="mb-2 text-muted small">{{ simProgress.message }}</p>
                    <div v-if="simLoading && simProgress.total > 0" class="progress mb-2" style="height:18px;">
                      <div
                        class="progress-bar progress-bar-striped progress-bar-animated bg-primary"
                        :style="{ width: simProgressPercent + '%' }"
                      >{{ simProgressPercent }}%</div>
                    </div>
                    <small class="text-muted" v-if="simProgress.done > 0">
                      已生成: {{ simProgress.done }} / {{ simProgress.total }} 条
                      <span v-if="simProgress.elapsedMs"> · 已用时 {{ (simProgress.elapsedMs / 1000).toFixed(1) }}s</span>
                    </small>
                  </div>
                </div>
              </div>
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
                <li class="mt-2 p-2 bg-light rounded border border-success">
                  <i class="bi bi-info-circle text-success me-1"></i>
                  <strong>当前种子库:</strong> {{ overallStats.seedCount || 0 }} 条真实日志
                  <div class="small text-muted mt-1">模拟引擎将基于这些真实日志进行高保真抽样</div>
                </li>
              </ul>
            </div>
          </div>

          <div class="card" v-if="lastSimResult">
            <div class="card-header bg-success text-white">
              <h6 class="mb-0">上次生成结果</h6>
            </div>
            <div class="card-body">
              <p><strong>生成数量:</strong> {{ lastSimResult.generatedCount }} 条</p>
              <p><strong>耗时:</strong> {{ lastSimResult.timeMs }} ms</p>
              <p class="mb-0 text-muted">{{ formatDate(lastSimResult.timestamp) }}</p>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- ========== Tab 2: HuggingFace 导入 ========== -->
    <div v-show="activeTab === 'huggingface'">
      <div class="row">
        <div class="col-md-8">
          <div class="card">
            <div class="card-header">
              <h5 class="mb-0"><i class="bi bi-cloud-download me-2"></i>导入 HuggingFace 数据集</h5>
            </div>
            <div class="card-body">
              <p class="text-muted mb-4">
                从 HuggingFace 平台导入真实的代码指令微调数据集，替代模拟数据以获得更真实的分析结果。
              </p>

              <!-- 预置数据集快速选择 -->
              <div class="mb-4">
                <label class="form-label fw-bold">快速选择推荐数据集</label>
                <div class="row g-2">
                  <div class="col-md-4" v-for="preset in presetDatasets" :key="preset.name">
                    <div 
                      class="preset-card p-3 border rounded cursor-pointer"
                      :class="{ 'border-primary bg-primary bg-opacity-10': hfForm.datasetName === preset.name }"
                      @click="applyPreset(preset)"
                    >
                      <div class="fw-bold text-truncate" :title="preset.name">{{ preset.label }}</div>
                      <small class="text-muted">{{ preset.desc }}</small>
                      <div class="mt-1">
                        <span class="badge bg-secondary">{{ preset.size }}</span>
                      </div>
                    </div>
                  </div>
                </div>
              </div>

              <!-- 自定义输入 -->
              <div class="row g-3 mb-3">
                <div class="col-md-12">
                  <label class="form-label">数据集名称 <span class="text-danger">*</span></label>
                  <input type="text" class="form-control" v-model="hfForm.datasetName" 
                    placeholder="例如: iamtarun/python_code_instructions_18k_alpaca">
                  <div class="form-text">HuggingFace 数据集的完整路径（用户名/数据集名）</div>
                </div>
              </div>

              <div class="row g-3 mb-3">
                <div class="col-md-4">
                  <label class="form-label">指令字段名</label>
                  <input type="text" class="form-control" v-model="hfForm.inputField" placeholder="instruction">
                </div>
                <div class="col-md-4">
                  <label class="form-label">输出字段名</label>
                  <input type="text" class="form-control" v-model="hfForm.outputField" placeholder="output">
                </div>
                <div class="col-md-4">
                  <label class="form-label">模型名称</label>
                  <input type="text" class="form-control" v-model="hfForm.modelName" placeholder="HuggingFace-Model">
                </div>
              </div>

              <div class="row g-3 mb-3">
                <div class="col-md-4">
                  <label class="form-label">导入数量上限</label>
                  <input type="number" class="form-control" v-model.number="hfForm.limit" min="1" max="200000">
                  <div class="form-text">建议先少量测试</div>
                </div>
                <div class="col-md-4">
                  <label class="form-label">领域 (可选)</label>
                  <input type="text" class="form-control" v-model="hfForm.domain" placeholder="如: Web开发">
                  <div class="form-text">留空将自动推断</div>
                </div>
                <div class="col-md-4 d-flex align-items-end">
                  <div class="d-flex flex-column gap-2 pb-1">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" v-model="hfForm.isSeed" id="seedCheck">
                      <label class="form-check-label fw-bold text-primary" for="seedCheck">
                        <i class="bi bi-star-fill me-1"></i> 标记为种子数据
                      </label>
                    </div>
                    <div class="form-check">
                      <input class="form-check-input" type="checkbox" v-model="hfForm.clearOld" id="clearOldCheck">
                      <label class="form-check-label" for="clearOldCheck">
                        导入前清空旧数据
                      </label>
                    </div>
                  </div>
                </div>
              </div>

              <div class="d-flex gap-2 mb-3">
                <button class="btn btn-outline-secondary" @click="hfForm.limit = 100">100条</button>
                <button class="btn btn-outline-secondary" @click="hfForm.limit = 1000">1000条</button>
                <button class="btn btn-outline-secondary" @click="hfForm.limit = 5000">5000条</button>
                <button class="btn btn-outline-secondary" @click="hfForm.limit = 20000">20000条</button>
              </div>

              <button 
                class="btn btn-primary btn-lg" 
                @click="importHfDataset" 
                :disabled="hfLoading || !hfForm.datasetName"
              >
                <span v-if="hfLoading" class="spinner-border spinner-border-sm me-2"></span>
                {{ hfLoading ? '提交中...' : '开始导入' }}
              </button>

              <!-- 导入进度条 -->
              <div v-if="importProgress.running || importProgress.message" class="mt-4">
                <div class="card border-info">
                  <div class="card-body">
                    <h6 class="mb-2">
                      <i class="bi" :class="importProgress.running ? 'bi-arrow-repeat spin' : (importProgress.success ? 'bi-check-circle-fill text-success' : 'bi-x-circle-fill text-danger')"></i>
                      导入状态
                    </h6>
                    <p class="mb-2">{{ importProgress.message }}</p>
                    <div v-if="importProgress.running && importProgress.total > 0" class="progress mb-2">
                      <div class="progress-bar progress-bar-striped progress-bar-animated" 
                        :style="{ width: progressPercent + '%' }">
                        {{ progressPercent }}%
                      </div>
                    </div>
                    <small class="text-muted" v-if="importProgress.imported_count > 0">
                      已导入: {{ importProgress.imported_count }} 条
                    </small>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div class="col-md-4">
          <div class="card mb-3">
            <div class="card-header bg-warning text-dark">
              <h6 class="mb-0"><i class="bi bi-lightbulb me-1"></i>使用指南</h6>
            </div>
            <div class="card-body">
              <ol class="mb-0 ps-3">
                <li class="mb-2">在 <a href="https://huggingface.co/datasets" target="_blank">HuggingFace Datasets</a> 搜索代码相关数据集</li>
                <li class="mb-2">查看数据集的字段名（如 <code>instruction</code>、<code>output</code>）</li>
                <li class="mb-2">填入数据集名称和对应的字段映射</li>
                <li class="mb-2">建议先用 <strong>100 条</strong>测试，确认无误后再导入全量</li>
                <li>导入完成后可在「日志查询」和「统计分析」页面查看数据</li>
              </ol>
            </div>
          </div>

          <div class="card mb-3">
            <div class="card-header bg-primary text-white">
              <h6 class="mb-0"><i class="bi bi-star me-1"></i>推荐数据集</h6>
            </div>
            <div class="card-body small">
              <div class="mb-3">
                <strong>iamtarun/python_code_instructions_18k_alpaca</strong>
                <br><span class="text-muted">18K Python 代码指令数据</span>
                <br><code>instruction</code> → <code>output</code>
              </div>
              <div class="mb-3">
                <strong>sahil2801/CodeAlpaca-20k</strong>
                <br><span class="text-muted">20K 通用代码指令数据</span>
                <br><code>instruction</code> → <code>output</code>
              </div>
              <div>
                <strong>TokenBender/code_instructions_122k_alpaca_style</strong>
                <br><span class="text-muted">122K 大规模代码指令数据</span>
                <br><code>instruction</code> → <code>output</code>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- ========== Tab 3: 文件上传 ========== -->
    <div v-show="activeTab === 'upload'">
      <div class="row">
        <div class="col-md-8">
          <div class="card">
            <div class="card-header">
              <h5 class="mb-0"><i class="bi bi-upload me-2"></i>上传本地数据文件</h5>
            </div>
            <div class="card-body">
              <p class="text-muted mb-4">
                上传本地的 JSON/JSONL 文件，系统将自动解析并导入到数据库中。
              </p>

              <!-- 文件拖拽区 -->
              <div 
                class="upload-zone mb-4"
                :class="{ 'drag-over': isDragOver }"
                @dragover.prevent="isDragOver = true"
                @dragleave="isDragOver = false"
                @drop.prevent="handleDrop"
                @click="$refs.fileInput.click()"
              >
                <input type="file" ref="fileInput" style="display:none" accept=".json,.jsonl" @change="handleFileSelect">
                <i class="bi bi-cloud-arrow-up display-4 text-muted"></i>
                <p class="mt-2 mb-1">点击或拖拽文件到此处</p>
                <small class="text-muted">支持 .json / .jsonl 格式</small>
                <div v-if="uploadForm.file" class="mt-2">
                  <span class="badge bg-success">
                    <i class="bi bi-file-earmark-check me-1"></i>{{ uploadForm.file.name }}
                    ({{ formatFileSize(uploadForm.file.size) }})
                  </span>
                </div>
              </div>

              <div class="row g-3 mb-3">
                <div class="col-md-4">
                  <label class="form-label">指令字段名</label>
                  <input type="text" class="form-control" v-model="uploadForm.inputField" placeholder="instruction">
                </div>
                <div class="col-md-4">
                  <label class="form-label">输出字段名</label>
                  <input type="text" class="form-control" v-model="uploadForm.outputField" placeholder="output">
                </div>
                <div class="col-md-4">
                  <label class="form-label">模型名称</label>
                  <input type="text" class="form-control" v-model="uploadForm.modelName" placeholder="Uploaded-Model">
                </div>
              </div>

              <div class="row g-3 mb-3">
                <div class="col-md-6">
                  <label class="form-label">导入数量上限</label>
                  <input type="number" class="form-control" v-model.number="uploadForm.limit" min="1" max="200000">
                </div>
                <div class="col-md-6 d-flex align-items-end">
                  <div class="form-check">
                    <input class="form-check-input" type="checkbox" v-model="uploadForm.clearOld" id="clearOldUpload">
                    <label class="form-check-label" for="clearOldUpload">
                      导入前清空旧数据
                    </label>
                  </div>
                </div>
              </div>

              <button 
                class="btn btn-primary btn-lg" 
                @click="uploadFile" 
                :disabled="uploadLoading || !uploadForm.file"
              >
                <span v-if="uploadLoading" class="spinner-border spinner-border-sm me-2"></span>
                {{ uploadLoading ? '上传导入中...' : '上传并导入' }}
              </button>
            </div>
          </div>
        </div>

        <div class="col-md-4">
          <div class="card">
            <div class="card-header bg-info text-white">
              <h6 class="mb-0">文件格式要求</h6>
            </div>
            <div class="card-body small">
              <p class="fw-bold mb-2">JSON 数组格式：</p>
              <pre class="bg-light p-2 rounded"><code>[
  {
    "instruction": "写一个排序函数",
    "output": "def sort(arr):..."
  },
  ...
]</code></pre>
              <p class="fw-bold mb-2 mt-3">JSONL 格式（每行一个JSON）：</p>
              <pre class="bg-light p-2 rounded"><code>{"instruction":"任务1","output":"代码1"}
{"instruction":"任务2","output":"代码2"}</code></pre>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Toast 通知 -->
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
import { ref, computed, onMounted, onUnmounted } from 'vue'
import axios from 'axios'

// ========== 公共状态 ==========
const activeTab = ref('huggingface')
const toast = ref({ show: false, message: '', type: 'success' })

const showToast = (message, type = 'success') => {
  toast.value = { show: true, message, type }
  setTimeout(() => { toast.value.show = false }, 4000)
}

const formatDate = (date) => {
  if (!date) return ''
  return new Date(date).toLocaleString('zh-CN')
}

const formatFileSize = (bytes) => {
  if (!bytes) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let i = 0
  while (bytes >= 1024 && i < units.length - 1) { bytes /= 1024; i++ }
  return bytes.toFixed(1) + ' ' + units[i]
}

// ========== Tab 1: 模拟生成 ==========
const simLoading = ref(false)
const logCount = ref(100)
const lastSimResult = ref(null)
const overallStats = ref({})
const simProgress = ref({ running: false, total: 0, done: 0, success: false, message: '', elapsedMs: 0 })

const simProgressPercent = computed(() => {
  if (!simProgress.value.total) return 0
  return Math.min(100, Math.round((simProgress.value.done / simProgress.value.total) * 100))
})

let simPollTimer = null

const startSimPolling = () => {
  stopSimPolling()
  simPollTimer = setInterval(async () => {
    try {
      const res = await axios.get('/api/test/generate-status')
      simProgress.value = res.data
      if (!res.data.running) {
        stopSimPolling()
        simLoading.value = false
        if (res.data.success) {
          lastSimResult.value = { generatedCount: res.data.total, timeMs: res.data.elapsedMs || 0, timestamp: new Date() }
          showToast(res.data.message, 'success')
          loadOverallStats()
        } else {
          showToast(res.data.message || '生成失败', 'danger')
        }
      }
    } catch (e) { /* 静默 */ }
  }, 1000)
}

const stopSimPolling = () => {
  if (simPollTimer) { clearInterval(simPollTimer); simPollTimer = null }
}

const loadOverallStats = async () => {
  try {
    const res = await axios.get('/api/logs/statistics/overall')
    overallStats.value = res.data
  } catch (e) {
    console.error('加载总体统计失败', e)
  }
}

const generateLogs = async () => {
  if (!logCount.value || logCount.value < 1) {
    showToast('请输入有效的日志数量', 'warning')
    return
  }
  simLoading.value = true
  simProgress.value = { running: true, total: logCount.value, done: 0, success: false, message: '正在启动生成任务...', elapsedMs: 0 }
  try {
    const res = await axios.post('/api/test/generate-logs', { count: logCount.value })
    if (res.data.success) {
      startSimPolling()
    } else {
      simLoading.value = false
      simProgress.value.running = false
      simProgress.value.message = res.data.message || '启动失败'
      showToast(res.data.message || '生成失败', 'danger')
    }
  } catch (error) {
    simLoading.value = false
    simProgress.value.running = false
    simProgress.value.message = '请求失败: ' + (error.response?.data?.message || error.message)
    showToast('生成失败: ' + (error.response?.data?.message || error.message), 'danger')
  }
}

// ========== Tab 2: HuggingFace 导入 ==========
const hfLoading = ref(false)
const hfForm = ref({
  datasetName: '',
  inputField: 'instruction',
  outputField: 'output',
  modelName: 'HuggingFace-Model',
  limit: 1000,
  skip: 0,
  clearOld: false,
  isSeed: true, // 默认开启标记为种子
  domain: ''    // 允许手动覆盖领域
})

const presetDatasets = [
  {
    name: 'ise-uiuc/Magicoder-OSS-Instruct-75K',
    label: 'Magicoder-OSS (75K)',
    desc: '基于真实开源项目的指令数据，极其多样化',
    size: '75K 条',
    inputField: 'problem',
    outputField: 'solution',
    modelName: 'Magicoder-OSS',
    isSeed: true,
    domain: '系统工程'
  },
  {
    name: 'm-a-p/Code-Feedback',
    label: 'Code-Feedback (修复对话)',
    desc: '包含真实的生成报错与修复反馈过程',
    size: '150K 条',
    inputField: 'messages',
    outputField: 'messages',
    modelName: 'Feedback-Agent',
    isSeed: true,
    domain: 'Web开发'
  },
  {
    name: 'evalplus/humanevalplus',
    label: 'HumanEvalPlus (高难算法)',
    desc: 'EvalPlus 官方出品，极高难度的算法任务',
    size: '164 条',
    inputField: 'prompt',
    outputField: 'canonical_solution',
    modelName: 'EvalPlus-Gold',
    isSeed: true,
    domain: '算法'
  },
  {
    name: 'sahil2801/CodeAlpaca-20k',
    label: 'CodeAlpaca (通用指令)',
    desc: '经典的通用代码指令微调数据集',
    size: '20K 条',
    inputField: 'instruction',
    outputField: 'output',
    modelName: 'CodeAlpaca-20K',
    isSeed: false,
    domain: '通用'
  }
]

const applyPreset = (preset) => {
  hfForm.value.datasetName = preset.name
  hfForm.value.inputField = preset.inputField
  hfForm.value.outputField = preset.outputField
  hfForm.value.modelName = preset.modelName
  hfForm.value.isSeed = preset.isSeed || false
  hfForm.value.domain = preset.domain || ''
}

const importProgress = ref({
  running: false,
  progress: 0,
  total: 0,
  message: '',
  success: false,
  imported_count: 0
})

const progressPercent = computed(() => {
  if (!importProgress.value.total || importProgress.value.total === 0) return 0
  return Math.min(100, Math.round((importProgress.value.progress / importProgress.value.total) * 100))
})

let pollTimer = null

const startPolling = () => {
  stopPolling()
  pollTimer = setInterval(async () => {
    try {
      const res = await axios.get('/api/logs/import-status')
      importProgress.value = res.data
      if (!res.data.running) {
        stopPolling()
        if (res.data.success) {
          showToast(res.data.message, 'success')
        } else if (res.data.message && res.data.message.includes('失败')) {
          showToast(res.data.message, 'danger')
        }
      }
    } catch (e) {
      // 静默失败
    }
  }, 2000)
}

const stopPolling = () => {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

onUnmounted(() => {
  stopPolling()
  stopSimPolling()
})

const importHfDataset = async () => {
  if (!hfForm.value.datasetName) {
    showToast('请输入数据集名称', 'warning')
    return
  }

  hfLoading.value = true
  try {
    const res = await axios.post('/api/logs/import-hf', {
      datasetName: hfForm.value.datasetName,
      inputField: hfForm.value.inputField,
      outputField: hfForm.value.outputField,
      limit: hfForm.value.limit,
      skip: hfForm.value.skip,
      modelName: hfForm.value.modelName,
      clearOld: hfForm.value.clearOld,
      isSeed: hfForm.value.isSeed,
      domain: hfForm.value.domain
    })
    
    if (res.data.success) {
      showToast(res.data.message, 'success')
      importProgress.value = { running: true, progress: 0, total: hfForm.value.limit, message: '导入任务已启动...', success: false, imported_count: 0 }
      startPolling()
    } else {
      showToast(res.data.message || '导入请求失败', 'danger')
    }
  } catch (error) {
    showToast('导入请求失败: ' + (error.response?.data?.message || error.message), 'danger')
  } finally {
    hfLoading.value = false
  }
}

onMounted(async () => {
  loadOverallStats()
  // 检查是否有正在运行的生成任务
  try {
    const res = await axios.get('/api/test/generate-status')
    if (res.data.running) {
      simLoading.value = true
      simProgress.value = res.data
      startSimPolling()
    }
  } catch (e) { /* 静默 */ }
  // 检查是否有正在运行的导入任务
  try {
    const res = await axios.get('/api/logs/import-status')
    if (res.data.running) {
      importProgress.value = res.data
      startPolling()
    }
  } catch (e) {
    // Flask 服务可能未启动
  }
})

// ========== Tab 3: 文件上传 ==========
const uploadLoading = ref(false)
const isDragOver = ref(false)
const uploadForm = ref({
  file: null,
  inputField: 'instruction',
  outputField: 'output',
  modelName: 'Uploaded-Model',
  limit: 10000,
  clearOld: false
})

const handleFileSelect = (event) => {
  const files = event.target.files
  if (files.length > 0) {
    uploadForm.value.file = files[0]
  }
}

const handleDrop = (event) => {
  isDragOver.value = false
  const files = event.dataTransfer.files
  if (files.length > 0) {
    const file = files[0]
    if (file.name.endsWith('.json') || file.name.endsWith('.jsonl')) {
      uploadForm.value.file = file
    } else {
      showToast('仅支持 .json / .jsonl 文件', 'warning')
    }
  }
}

const uploadFile = async () => {
  if (!uploadForm.value.file) {
    showToast('请选择文件', 'warning')
    return
  }

  uploadLoading.value = true
  try {
    const formData = new FormData()
    formData.append('file', uploadForm.value.file)
    formData.append('modelName', uploadForm.value.modelName)
    formData.append('clearOld', uploadForm.value.clearOld ? 'true' : 'false')
    formData.append('limit', uploadForm.value.limit.toString())
    formData.append('inputField', uploadForm.value.inputField)
    formData.append('outputField', uploadForm.value.outputField)

    const res = await axios.post('/api/logs/import-file', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })

    if (res.data.success) {
      showToast(res.data.message, 'success')
      uploadForm.value.file = null
    } else {
      showToast(res.data.message || '导入失败', 'danger')
    }
  } catch (error) {
    showToast('上传失败: ' + (error.response?.data?.message || error.message), 'danger')
  } finally {
    uploadLoading.value = false
  }
}
</script>

<style scoped>
.collection-page {
  padding: 20px;
}

.nav-tabs .nav-link {
  color: #6c757d;
  font-weight: 500;
  border: none;
  padding: 10px 20px;
  transition: all 0.2s;
}

.nav-tabs .nav-link.active {
  color: #0d6efd;
  border-bottom: 3px solid #0d6efd;
  background: transparent;
}

.nav-tabs .nav-link:hover:not(.active) {
  color: #0d6efd;
  border-bottom: 3px solid #dee2e6;
}

.nav-tabs .nav-link i {
  margin-right: 6px;
}

.preset-card {
  cursor: pointer;
  transition: all 0.2s;
  min-height: 90px;
}

.preset-card:hover {
  border-color: #0d6efd !important;
  box-shadow: 0 2px 8px rgba(13, 110, 253, 0.15);
}

.upload-zone {
  border: 2px dashed #dee2e6;
  border-radius: 12px;
  padding: 40px;
  text-align: center;
  cursor: pointer;
  transition: all 0.2s;
  background: #fafbfc;
}

.upload-zone:hover {
  border-color: #0d6efd;
  background: #f0f6ff;
}

.upload-zone.drag-over {
  border-color: #0d6efd;
  background: #e8f0fe;
}

.cursor-pointer {
  cursor: pointer;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.spin {
  display: inline-block;
  animation: spin 1s linear infinite;
}

pre {
  font-size: 12px;
  margin-bottom: 0;
}
</style>