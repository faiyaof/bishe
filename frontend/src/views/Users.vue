<template>
  <div class="users-page">
    <!-- 用户列表 -->
    <div class="card mb-4">
      <div class="card-header d-flex justify-content-between align-items-center">
        <h5 class="card-title">用户列表</h5>
        <button class="btn btn-primary btn-sm" @click="loadUsers">
          <i class="bi bi-arrow-clockwise"></i> 刷新
        </button>
      </div>
      <div class="card-body">
        <div class="table-responsive">
          <table class="table table-hover">
            <thead>
              <tr>
                <th>用户名</th>
                <th>邮箱</th>
                <th>角色</th>
                <th>状态</th>
                <th>注册时间</th>
                <th>最后登录</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="user in users" :key="user.id">
                <td>{{ user.username }}</td>
                <td>{{ user.email }}</td>
                <td>
                  <span class="badge" :class="user.role === 'ADMIN' ? 'bg-warning' : 'bg-info'">
                    {{ user.role === 'ADMIN' ? '管理员' : '普通用户' }}
                  </span>
                </td>
                <td>
                  <span class="badge" :class="user.enabled ? 'bg-success' : 'bg-danger'">
                    {{ user.enabled ? '启用' : '禁用' }}
                  </span>
                </td>
                <td>{{ formatDate(user.createdAt) }}</td>
                <td>{{ formatDate(user.lastLogin) }}</td>
                <td>
                  <button 
                    class="btn btn-sm btn-outline-primary me-1" 
                    @click="toggleRole(user)"
                    :disabled="user.username === currentUser"
                  >
                    {{ user.role === 'ADMIN' ? '设为用户' : '设为管理员' }}
                  </button>
                  <button 
                    class="btn btn-sm btn-outline-danger" 
                    @click="deleteUser(user)"
                    :disabled="user.username === currentUser"
                  >
                    删除
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        
        <div class="text-center text-muted py-4" v-if="users.length === 0">
          <i class="bi bi-people display-4"></i>
          <p class="mt-2">暂无用户数据</p>
        </div>
      </div>
    </div>
    
    <!-- 邀请码管理 -->
    <div class="card">
      <div class="card-header d-flex justify-content-between align-items-center">
        <h5 class="card-title">邀请码管理</h5>
        <button class="btn btn-success btn-sm" data-bs-toggle="modal" data-bs-target="#generateCodeModal">
          <i class="bi bi-plus"></i> 生成邀请码
        </button>
      </div>
      <div class="card-body">
        <div class="table-responsive">
          <table class="table table-hover">
            <thead>
              <tr>
                <th>邀请码</th>
                <th>创建者</th>
                <th>使用次数</th>
                <th>最大使用次数</th>
                <th>状态</th>
                <th>创建时间</th>
                <th>过期时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="code in invitationCodes" :key="code.id">
                <td><code>{{ code.code }}</code></td>
                <td>{{ code.createdBy }}</td>
                <td>{{ code.usedCount }}</td>
                <td>{{ code.maxUses }}</td>
                <td>
                  <span class="badge" :class="isCodeValid(code) ? 'bg-success' : 'bg-danger'">
                    {{ isCodeValid(code) ? '有效' : '无效' }}
                  </span>
                </td>
                <td>{{ formatDate(code.createdAt) }}</td>
                <td>{{ code.expiresAt ? formatDate(code.expiresAt) : '永不过期' }}</td>
                <td>
                  <button 
                    v-if="code.enabled"
                    class="btn btn-sm btn-outline-warning me-1" 
                    @click="disableCode(code)"
                  >
                    禁用
                  </button>
                  <button 
                    v-else
                    class="btn btn-sm btn-outline-success me-1" 
                    @click="enableCode(code)"
                  >
                    启用
                  </button>
                  <button 
                    class="btn btn-sm btn-outline-danger" 
                    @click="deleteCode(code)"
                  >
                    删除
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        
        <div class="text-center text-muted py-4" v-if="invitationCodes.length === 0">
          <i class="bi bi-ticket-perforated display-4"></i>
          <p class="mt-2">暂无邀请码</p>
        </div>
      </div>
    </div>
    
    <!-- 生成邀请码弹窗 -->
    <div class="modal fade" id="generateCodeModal" tabindex="-1">
      <div class="modal-dialog">
        <div class="modal-content">
          <div class="modal-header">
            <h5 class="modal-title">生成邀请码</h5>
            <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
          </div>
          <div class="modal-body">
            <div class="mb-3">
              <label class="form-label">最大使用次数</label>
              <input type="number" class="form-control" v-model.number="newCode.maxUses" min="1" max="100">
            </div>
            <div class="mb-3">
              <label class="form-label">有效期（天）</label>
              <input type="number" class="form-control" v-model.number="newCode.expireDays" min="1" max="365">
            </div>
          </div>
          <div class="modal-footer">
            <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">取消</button>
            <button type="button" class="btn btn-primary" @click="generateCode">生成</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import axios from 'axios'
import { Modal } from 'bootstrap'

const users = ref([])
const invitationCodes = ref([])
const currentUser = ref('')

const newCode = ref({
  maxUses: 1,
  expireDays: 30
})

onMounted(() => {
  // 获取当前登录用户名
  const userStr = localStorage.getItem('user')
  if (userStr) {
    try {
      const user = JSON.parse(userStr)
      currentUser.value = user.username
    } catch (e) {
      console.error('解析用户信息失败', e)
    }
  }
  loadUsers()
  loadInvitationCodes()
})

async function loadUsers() {
  try {
    const userStr = localStorage.getItem('user')
    if (!userStr) {
      alert('请先登录')
      return
    }
    const user = JSON.parse(userStr)
    const res = await axios.get('/api/users/list', {
      headers: { 'X-Username': user.username }
    })
    users.value = res.data
  } catch (error) {
    console.error('加载用户列表失败:', error)
    alert('加载用户列表失败，请检查权限')
  }
}

async function loadInvitationCodes() {
  try {
    const userStr = localStorage.getItem('user')
    if (!userStr) {
      return
    }
    const user = JSON.parse(userStr)
    const res = await axios.get('/api/invitation/list', {
      headers: { 'X-Username': user.username }
    })
    invitationCodes.value = res.data
  } catch (error) {
    console.error('加载邀请码列表失败:', error)
  }
}

async function toggleRole(user) {
  const newRole = user.role === 'ADMIN' ? 'USER' : 'ADMIN'
  try {
    const userStr = localStorage.getItem('user')
    const currentUserObj = JSON.parse(userStr)
    await axios.put(`/api/users/${user.id}/role`, { role: newRole }, {
      headers: { 'X-Username': currentUserObj.username }
    })
    user.role = newRole
    alert('角色更新成功')
  } catch (error) {
    console.error('更新角色失败:', error)
    alert('更新角色失败')
  }
}

async function deleteUser(user) {
  if (!confirm(`确定要删除用户 ${user.username} 吗？此操作不可恢复！`)) {
    return
  }
  
  try {
    const userStr = localStorage.getItem('user')
    const currentUserObj = JSON.parse(userStr)
    await axios.delete(`/api/users/${user.id}`, {
      headers: { 'X-Username': currentUserObj.username }
    })
    users.value = users.value.filter(u => u.id !== user.id)
    alert('用户删除成功')
  } catch (error) {
    console.error('删除用户失败:', error)
    alert('删除用户失败')
  }
}

async function generateCode() {
  try {
    const userStr = localStorage.getItem('user')
    const user = JSON.parse(userStr)
    
    const res = await axios.post('/api/invitation/generate', {
      createdBy: user.username,
      maxUses: newCode.value.maxUses,
      expireDays: newCode.value.expireDays
    }, {
      headers: { 'X-Username': user.username }
    })
    
    if (res.data.success) {
      alert(`邀请码生成成功: ${res.data.code}`)
      loadInvitationCodes()
      Modal.getInstance(document.getElementById('generateCodeModal')).hide()
    } else {
      alert(res.data.message || '生成失败')
    }
  } catch (error) {
    console.error('生成邀请码失败:', error)
    alert('生成邀请码失败')
  }
}

async function disableCode(code) {
  if (!confirm('确定要禁用此邀请码吗？')) return
  
  try {
    const userStr = localStorage.getItem('user')
    const user = JSON.parse(userStr)
    await axios.put(`/api/invitation/${code.id}/disable`, {}, {
      headers: { 'X-Username': user.username }
    })
    code.enabled = false
    alert('邀请码已禁用')
  } catch (error) {
    console.error('禁用邀请码失败:', error)
    alert('禁用邀请码失败')
  }
}

async function enableCode(code) {
  try {
    const userStr = localStorage.getItem('user')
    const user = JSON.parse(userStr)
    await axios.put(`/api/invitation/${code.id}/enable`, {}, {
      headers: { 'X-Username': user.username }
    })
    code.enabled = true
    alert('邀请码已启用')
  } catch (error) {
    console.error('启用邀请码失败:', error)
    alert('启用邀请码失败')
  }
}

async function deleteCode(code) {
  if (!confirm('确定要删除此邀请码吗？')) return
  
  try {
    const userStr = localStorage.getItem('user')
    const user = JSON.parse(userStr)
    await axios.delete(`/api/invitation/${code.id}`, {
      headers: { 'X-Username': user.username }
    })
    invitationCodes.value = invitationCodes.value.filter(c => c.id !== code.id)
    alert('邀请码已删除')
  } catch (error) {
    console.error('删除邀请码失败:', error)
    alert('删除邀请码失败')
  }
}

function isCodeValid(code) {
  if (!code.enabled) return false
  if (code.usedCount >= code.maxUses) return false
  if (code.expiresAt && new Date(code.expiresAt) < new Date()) return false
  return true
}

function formatDate(dateStr) {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}
</script>

<style scoped>
.users-page {
  padding: 0;
}

code {
  background: rgba(99, 102, 241, 0.2);
  padding: 2px 8px;
  border-radius: 4px;
  color: #a5b4fc;
}
</style>