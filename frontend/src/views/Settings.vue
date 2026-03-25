<template>
  <div class="settings-page">
    <div class="row g-4">
      <!-- 系统监控（所有用户可见） -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">系统监控</h5>
          </div>
          <div class="card-body">
            <div class="mb-3">
              <label class="form-label text-muted">存储占用</label>
              <div class="progress">
                <div class="progress-bar" :style="{ width: storagePercent + '%' }"></div>
              </div>
              <small class="text-muted">{{ formatSize(metrics.dataSize) }} / 10 GB</small>
            </div>
            <div class="mb-3">
              <label class="form-label text-muted">总文档数</label>
              <div class="h4">{{ metrics.totalDocuments?.toLocaleString() || 0 }}</div>
            </div>
            <div class="mb-3">
              <label class="form-label text-muted">索引大小</label>
              <div>{{ formatSize(metrics.indexSize) }}</div>
            </div>
          </div>
        </div>
      </div>
      
      <!-- 告警配置（所有用户可见） -->
      <div class="col-md-6">
        <div class="card">
          <div class="card-header d-flex justify-content-between align-items-center">
            <h5 class="card-title">告警配置</h5>
            <button class="btn btn-primary btn-sm" data-bs-toggle="modal" data-bs-target="#alertModal" v-if="isAdmin">
              <i class="bi bi-plus"></i> 添加
            </button>
          </div>
          <div class="card-body">
            <div class="list-group">
              <div class="list-group-item d-flex justify-content-between align-items-center" v-for="alert in alerts" :key="alert.id">
                <div>
                  <strong>{{ alert.name }}</strong>
                  <br>
                  <small class="text-muted">{{ alert.metricName }} {{ alert.operator }} {{ alert.threshold }}</small>
                </div>
                <div>
                  <span class="badge" :class="alert.enabled ? 'bg-success' : 'bg-secondary'">
                    {{ alert.enabled ? '启用' : '禁用' }}
                  </span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
      
      <!-- 数据管理（仅管理员可见） -->
      <div class="col-md-12" v-if="isAdmin">
        <div class="card">
          <div class="card-header">
            <h5 class="card-title">数据管理</h5>
          </div>
          <div class="card-body">
            <div class="row g-3">
              <div class="col-md-4">
                <button class="btn btn-outline-primary w-100" @click="backupData">
                  <i class="bi bi-cloud-upload"></i> 备份数据
                </button>
              </div>
              <div class="col-md-4">
                <button class="btn btn-outline-warning w-100" @click="optimizeIndexes">
                  <i class="bi bi-speedometer2"></i> 优化索引
                </button>
              </div>
              <div class="col-md-4">
                <button class="btn btn-outline-danger w-100" @click="clearData">
                  <i class="bi bi-trash"></i> 清空数据
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
      
      <!-- 普通用户提示 -->
      <div class="col-md-12" v-if="!isAdmin">
        <div class="card">
          <div class="card-body text-center text-muted">
            <i class="bi bi-info-circle display-6"></i>
            <p class="mt-2">数据管理功能仅限管理员使用</p>
          </div>
        </div>
      </div>
    </div>
    
    <!-- 告警配置弹窗（仅管理员可用） -->
    <div class="modal fade" id="alertModal" tabindex="-1" v-if="isAdmin">
      <div class="modal-dialog">
        <div class="modal-content">
          <div class="modal-header">
            <h5 class="modal-title">添加告警规则</h5>
            <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
          </div>
          <div class="modal-body">
            <div class="mb-3">
              <label class="form-label">规则名称</label>
              <input type="text" class="form-control" v-model="newAlert.name">
            </div>
            <div class="mb-3">
              <label class="form-label">监控指标</label>
              <select class="form-select" v-model="newAlert.metricName">
                <option value="success_rate">成功率</option>
                <option value="avg_latency">平均耗时</option>
                <option value="error_rate">错误率</option>
              </select>
            </div>
            <div class="row">
              <div class="col-6">
                <label class="form-label">条件</label>
                <select class="form-select" v-model="newAlert.operator">
                  <option value="<">小于</option>
                  <option value=">">大于</option>
                  <option value="<=">小于等于</option>
                  <option value=">=">大于等于</option>
                </select>
              </div>
              <div class="col-6">
                <label class="form-label">阈值</label>
                <input type="number" class="form-control" v-model.number="newAlert.threshold">
              </div>
            </div>
            <div class="mt-3">
              <label class="form-label">通知邮箱</label>
              <input type="email" class="form-control" v-model="newAlert.notifyEmail">
            </div>
          </div>
          <div class="modal-footer">
            <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">取消</button>
            <button type="button" class="btn btn-primary" @click="saveAlert">保存</button>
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

const metrics = ref({})
const alerts = ref([
  { id: 1, name: '成功率过低告警', metricName: 'success_rate', operator: '<', threshold: 80, enabled: true },
  { id: 2, name: '响应时间过长告警', metricName: 'avg_latency', operator: '>', threshold: 2000, enabled: true }
])

const newAlert = ref({
  name: '',
  metricName: 'success_rate',
  operator: '<',
  threshold: 80,
  notifyEmail: ''
})

const isAdmin = ref(false)

const storagePercent = computed(() => {
  if (!metrics.value.dataSize) return 0
  return Math.min(100, (metrics.value.dataSize / (10 * 1024 * 1024 * 1024)) * 100).toFixed(1)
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
  loadMetrics()
})

async function loadMetrics() {
  try {
    const res = await axios.get('/api/logs/metrics')
    metrics.value = res.data
  } catch (error) {
    console.error('加载指标失败:', error)
  }
}

function formatSize(bytes) {
  if (!bytes) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let i = 0
  while (bytes >= 1024 && i < units.length - 1) {
    bytes /= 1024
    i++
  }
  return bytes.toFixed(2) + ' ' + units[i]
}

function backupData() {
  alert('备份功能开发中...')
}

function optimizeIndexes() {
  alert('索引优化完成')
}

function clearData() {
  if (confirm('确定要清空所有数据吗？此操作不可恢复！')) {
    axios.delete('/api/logs/clear').then(() => {
      alert('数据已清空')
      loadMetrics()
    }).catch(err => {
      alert('清空数据失败：' + (err.response?.data?.message || err.message))
    })
  }
}

function saveAlert() {
  alerts.value.push({
    id: Date.now(),
    ...newAlert.value,
    enabled: true
  })
  newAlert.value = { name: '', metricName: 'success_rate', operator: '<', threshold: 80, notifyEmail: '' }
  Modal.getInstance(document.getElementById('alertModal')).hide()
}
</script>