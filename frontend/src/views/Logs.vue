<template>
  <div class="logs-page">
    <!-- 筛选区域 -->
    <div class="card mb-4">
      <div class="card-header d-flex justify-content-between align-items-center">
        <h5 class="card-title">日志查询</h5>
        <div class="d-flex gap-2 align-items-center">
          <div class="dropdown">
            <button class="btn btn-outline-success btn-sm dropdown-toggle" data-bs-toggle="dropdown">
              <i class="bi bi-download"></i> 导出
            </button>
            <ul class="dropdown-menu dropdown-menu-end">
              <li><a class="dropdown-item" href="#" @click.prevent="exportData('csv')"><i class="bi bi-filetype-csv me-2"></i>导出 CSV</a></li>
              <li><a class="dropdown-item" href="#" @click.prevent="exportData('json')"><i class="bi bi-filetype-json me-2"></i>导出 JSON</a></li>
            </ul>
          </div>
          <div v-if="isAdmin && selectedIds.length > 0">
            <button class="btn btn-danger btn-sm" @click="deleteSelected">
              <i class="bi bi-trash"></i> 删除选中 ({{ selectedIds.length }})
            </button>
          </div>
        </div>
      </div>
      <div class="card-body">
        <div class="row g-3">
          <div class="col-md-3">
            <input type="text" class="form-control" v-model="filters.keyword" placeholder="关键词搜索...">
          </div>
          <div class="col-md-2">
            <select class="form-select" v-model="filters.domain">
              <option value="">所有领域</option>
              <option v-for="d in domains" :key="d" :value="d">{{ d }}</option>
            </select>
          </div>
          <div class="col-md-2">
            <select class="form-select" v-model="filters.complexity">
              <option value="">所有复杂度</option>
              <option v-for="c in 5" :key="c" :value="c">复杂度 {{ c }}</option>
            </select>
          </div>
          <div class="col-md-2">
            <select class="form-select" v-model="filters.compileSuccess">
              <option value="">所有状态</option>
              <option value="true">成功</option>
              <option value="false">失败</option>
            </select>
          </div>
          <div class="col-md-3">
            <button class="btn btn-primary me-2" @click="search">
              <i class="bi bi-search"></i> 查询
            </button>
            <button class="btn btn-outline-secondary" @click="resetFilters">
              <i class="bi bi-arrow-clockwise"></i> 重置
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- 数据表格 -->
    <div class="card">
      <div class="card-body">
        <div class="table-responsive">
          <table class="table table-hover">
            <thead>
              <tr>
                <th v-if="isAdmin" style="width: 40px;">
                  <input type="checkbox" class="form-check-input" @change="toggleAll" :checked="allSelected">
                </th>
                <th>时间</th>
                <th>指令</th>
                <th>领域</th>
                <th>复杂度</th>
                <th>清晰度</th>
                <th>代码行数</th>
                <th>状态</th>
                <th>耗时</th>
                <th>Token</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="log in logs" :key="log.id">
                <td v-if="isAdmin">
                  <input type="checkbox" class="form-check-input" :value="log.id" v-model="selectedIds">
                </td>
                <td>{{ formatDate(log.timestamp) }}</td>
                <td class="text-truncate" style="max-width: 200px;" :title="log.prompt?.text">
                  {{ log.prompt?.text }}
                </td>
                <td><span class="badge bg-info">{{ log.prompt?.domain }}</span></td>
                <td><span class="badge" :class="getComplexityClass(log.prompt?.complexity)">
                  {{ log.prompt?.complexity }}
                </span></td>
                <td>{{ (log.prompt?.clarityScore * 100).toFixed(0) }}%</td>
                <td>{{ log.generation?.codeLengthLines }}</td>
                <td>
                  <span class="badge" :class="log.compile?.success ? 'bg-success' : 'bg-danger'">
                    {{ log.compile?.success ? '成功' : '失败' }}
                  </span>
                  <span v-if="log.isSeed" class="badge bg-warning text-dark ms-1" title="种子数据">
                    <i class="bi bi-star-fill"></i> 种子
                  </span>
                </td>
                <td>{{ log.generation?.latencyMs }}ms</td>
                <td>{{ log.generation?.tokenOutput }}</td>
                <td>
                  <button class="btn btn-sm btn-outline-primary" @click="showDetail(log)" title="查看详情">
                    <i class="bi bi-eye"></i>
                  </button>
                  <button v-if="isAdmin" class="btn btn-sm btn-outline-danger ms-1" @click="deleteLog(log)" title="删除">
                    <i class="bi bi-trash"></i>
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        
        <!-- 分页 -->
        <nav class="mt-3">
          <ul class="pagination justify-content-center">
            <li class="page-item" :class="{ disabled: page === 0 }">
              <a class="page-link" href="#" @click.prevent="changePage(page - 1)">上一页</a>
            </li>
            <li class="page-item" v-for="p in displayPages" :key="p" :class="{ active: p === page + 1 }">
              <a class="page-link" href="#" @click.prevent="changePage(p - 1)">{{ p }}</a>
            </li>
            <li class="page-item" :class="{ disabled: page >= totalPages - 1 }">
              <a class="page-link" href="#" @click.prevent="changePage(page + 1)">下一页</a>
            </li>
          </ul>
        </nav>
      </div>
    </div>

    <!-- 详情弹窗 -->
    <div class="modal fade" id="logDetailModal" tabindex="-1">
      <div class="modal-dialog modal-lg">
        <div class="modal-content" v-if="selectedLog">
          <div class="modal-header">
            <h5 class="modal-title">日志详情</h5>
            <div class="ms-auto me-2">
              <button 
                class="btn btn-sm" 
                :class="selectedLog.isSeed ? 'btn-warning' : 'btn-outline-warning'"
                @click="toggleSeed(selectedLog)"
                :title="selectedLog.isSeed ? '取消种子标记' : '设为种子数据'"
              >
                <i class="bi" :class="selectedLog.isSeed ? 'bi-star-fill' : 'bi-star'"></i>
                {{ selectedLog.isSeed ? '已设为种子' : '设为种子' }}
              </button>
            </div>
            <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
          </div>
          <div class="modal-body">
            <div class="mb-3">
              <h6>指令信息</h6>
              <p class="bg-light p-3 rounded border">{{ selectedLog.prompt?.text }}</p>
              <div class="row">
                <div class="col-4"><strong>领域:</strong> {{ selectedLog.prompt?.domain }}</div>
                <div class="col-4"><strong>复杂度:</strong> {{ selectedLog.prompt?.complexity }}</div>
                <div class="col-4"><strong>清晰度:</strong> {{ (selectedLog.prompt?.clarityScore * 100).toFixed(1) }}%</div>
              </div>
              <div class="mt-3">
                <button 
                  class="btn btn-sm btn-primary" 
                  @click="optimizePrompt" 
                  :disabled="optimizing"
                >
                  <span v-if="optimizing" class="spinner-border spinner-border-sm me-1"></span>
                  <i class="bi bi-magic"></i> AI 优化提示词
                </button>
              </div>

              <!-- 优化结果展示 -->
              <div v-if="optimizationResult" class="mt-3 card border-primary bg-primary bg-opacity-10">
                <div class="card-header bg-primary text-white d-flex justify-content-between align-items-center">
                  <h6 class="mb-0 small">AI 建议优化方案</h6>
                  <button class="btn btn-xs btn-light py-0" @click="applyOptimizedPrompt">使用该方案</button>
                </div>
                <div class="card-body py-2">
                  <div class="mb-2">
                    <label class="small fw-bold text-primary">优化后的提示词：</label>
                    <div class="bg-white p-2 rounded border small">{{ optimizationResult.optimizedPrompt }}</div>
                  </div>
                  <div class="row g-2">
                    <div class="col-md-6">
                      <label class="small fw-bold">改进点：</label>
                      <ul class="small ps-3 mb-0">
                        <li v-for="imp in optimizationResult.improvements" :key="imp">{{ imp }}</li>
                      </ul>
                    </div>
                    <div class="col-md-6">
                      <label class="small fw-bold">风险点：</label>
                      <ul class="small ps-3 mb-0">
                        <li v-for="risk in optimizationResult.risks" :key="risk">{{ risk }}</li>
                      </ul>
                    </div>
                  </div>
                </div>
              </div>
            </div>
            <div class="mb-3">
              <h6>生成代码</h6>
              <pre class="bg-light p-3 rounded border" style="max-height: 300px; overflow: auto;">{{ selectedLog.generation?.code }}</pre>
            </div>
            <div class="mb-3" v-if="!selectedLog.compile?.success">
              <h6>错误信息</h6>
              <div class="alert alert-danger">
                <strong>{{ selectedLog.compile?.errorType }}</strong>
                <p class="mb-0">{{ selectedLog.compile?.errorMessage }}</p>
              </div>
            </div>
            <div class="row">
              <div class="col-3"><strong>Token输入:</strong> {{ selectedLog.generation?.tokenInput }}</div>
              <div class="col-3"><strong>Token输出:</strong> {{ selectedLog.generation?.tokenOutput }}</div>
              <div class="col-3"><strong>生成耗时:</strong> {{ selectedLog.generation?.latencyMs }}ms</div>
              <div class="col-3"><strong>代码行数:</strong> {{ selectedLog.generation?.codeLengthLines }}</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import axios from 'axios'
import { Modal } from 'bootstrap'

const logs = ref([])
const page = ref(0)
const size = ref(20)
const total = ref(0)
const selectedLog = ref(null)
const selectedIds = ref([])
const isAdmin = ref(false)
const optimizing = ref(false)
const optimizationResult = ref(null)

const filters = ref({
  keyword: '',
  domain: '',
  complexity: '',
  compileSuccess: ''
})

const domains = ['算法', 'Web', '数据处理', '系统', '科学计算', '脚本化', '数据库', '机器学习', '测试', '安全']

const totalPages = computed(() => Math.ceil(total.value / size.value))

const allSelected = computed(() => {
  return logs.value.length > 0 && selectedIds.value.length === logs.value.length
})

const displayPages = computed(() => {
  const pages = []
  const start = Math.max(1, page.value - 1)
  const end = Math.min(totalPages.value, page.value + 3)
  for (let i = start; i <= end; i++) {
    pages.push(i)
  }
  return pages
})

onMounted(() => {
  // 检查是否是管理员
  const userStr = localStorage.getItem('user')
  if (userStr) {
    try {
      const user = JSON.parse(userStr)
      isAdmin.value = user.role === 'ADMIN'
    } catch (e) {
      console.error('解析用户信息失败', e)
    }
  }
  search()
})

async function search() {
  try {
    const params = {
      page: page.value,
      size: size.value,
      ...filters.value
    }
    
    if (params.compileSuccess !== '') {
      params.compileSuccess = params.compileSuccess === 'true'
    }
    if (params.complexity !== '') {
      params.complexity = parseInt(params.complexity)
    }
    
    const res = await axios.post('/api/logs/query', params)
    logs.value = res.data.content
    total.value = res.data.totalElements
    selectedIds.value = []
  } catch (error) {
    console.error('查询失败:', error)
  }
}

function resetFilters() {
  filters.value = { keyword: '', domain: '', complexity: '', compileSuccess: '' }
  page.value = 0
  search()
}

function changePage(newPage) {
  if (newPage < 0 || newPage >= totalPages.value) return
  page.value = newPage
  search()
}

function showDetail(log) {
  selectedLog.value = log
  optimizationResult.value = null // 重置上一次的结果
  const modal = new Modal(document.getElementById('logDetailModal'))
  modal.show()
}

async function optimizePrompt() {
  if (!selectedLog.value?.prompt?.text) return
  
  optimizing.value = true
  try {
    const res = await axios.post('/api/analysis/optimize-prompt', {
      prompt: selectedLog.value.prompt.text,
      context: selectedLog.value.compile?.errorMessage || ''
    })
    if (res.data.success) {
      optimizationResult.value = res.data.parsedContent || { optimizedPrompt: res.data.content }
    } else {
      alert('优化失败: ' + res.data.error)
    }
  } catch (error) {
    console.error('优化失败:', error)
    alert('请求失败')
  } finally {
    optimizing.value = false
  }
}

function applyOptimizedPrompt() {
  if (!optimizationResult.value) return
  // 这里可以触发一个“重新生成”或“调试”任务
  alert('已复制优化后的提示词，可在调试中心尝试重新生成。')
  navigator.clipboard.writeText(optimizationResult.value.optimizedPrompt)
}

async function toggleSeed(log) {
  try {
    const newStatus = !log.isSeed
    await axios.post(`/api/logs/${log.id}/mark-seed?isSeed=${newStatus}`)
    log.isSeed = newStatus
    // 同时更新列表中的状态
    const index = logs.value.findIndex(l => l.id === log.id)
    if (index !== -1) {
      logs.value[index].isSeed = newStatus
    }
  } catch (error) {
    console.error('更新种子状态失败:', error)
    alert('操作失败')
  }
}

function formatDate(dateStr) {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}

function getComplexityClass(complexity) {
  if (complexity <= 2) return 'bg-success'
  if (complexity <= 3) return 'bg-warning'
  return 'bg-danger'
}

function toggleAll(event) {
  if (event.target.checked) {
    selectedIds.value = logs.value.map(log => log.id)
  } else {
    selectedIds.value = []
  }
}

async function deleteLog(log) {
  if (!confirm('确定要删除这条日志吗？')) return
  
  try {
    await axios.delete('/api/logs/delete', { data: [log.id] })
    alert('删除成功')
    search()
  } catch (error) {
    console.error('删除失败:', error)
    alert('删除失败：' + (error.response?.data?.message || error.message))
  }
}

async function deleteSelected() {
  if (selectedIds.value.length === 0) return
  if (!confirm(`确定要删除选中的 ${selectedIds.value.length} 条日志吗？`)) return

  try {
    await axios.delete('/api/logs/delete', { data: selectedIds.value })
    alert('删除成功')
    search()
  } catch (error) {
    console.error('删除失败:', error)
    alert('删除失败：' + (error.response?.data?.message || error.message))
  }
}

function exportData(format) {
  const url = `/api/logs/export/${format}`
  const a = document.createElement('a')
  a.href = url
  a.download = `logs.${format}`
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
}
</script>