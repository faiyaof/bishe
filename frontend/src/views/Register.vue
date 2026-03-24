<template>
  <div class="register-page">
    <div class="register-container">
      <div class="register-card">
        <div class="register-header">
          <h2>用户注册</h2>
          <p>创建新账号</p>
        </div>
        
        <form @submit.prevent="handleRegister">
          <div class="mb-3">
            <label class="form-label">用户名</label>
            <input 
              type="text" 
              class="form-control" 
              v-model="registerForm.username" 
              required
              placeholder="请输入用户名"
            >
          </div>
          
          <div class="mb-3">
            <label class="form-label">邮箱</label>
            <input 
              type="email" 
              class="form-control" 
              v-model="registerForm.email" 
              required
              placeholder="请输入邮箱"
            >
          </div>
          
          <div class="mb-3">
            <label class="form-label">密码</label>
            <input 
              type="password" 
              class="form-control" 
              v-model="registerForm.password" 
              required
              placeholder="请输入密码（至少6位）"
            >
          </div>
          
          <div class="mb-3">
            <label class="form-label">确认密码</label>
            <input 
              type="password" 
              class="form-control" 
              v-model="registerForm.confirmPassword" 
              required
              placeholder="请再次输入密码"
            >
          </div>
          
          <div class="mb-3">
            <label class="form-label">角色</label>
            <select class="form-select" v-model="registerForm.role">
              <option value="USER">普通用户</option>
              <option value="ADMIN">管理员</option>
            </select>
          </div>
          
          <!-- 管理员邀请码 -->
          <div class="mb-3" v-if="registerForm.role === 'ADMIN'">
            <label class="form-label">管理员邀请码</label>
            <div class="input-group">
              <input 
                type="text" 
                class="form-control" 
                v-model="registerForm.invitationCode" 
                required
                placeholder="请输入管理员邀请码"
              >
              <button 
                type="button" 
                class="btn btn-outline-secondary" 
                @click="validateInvitationCode"
                :disabled="validatingCode"
              >
                {{ validatingCode ? '验证中...' : '验证' }}
              </button>
            </div>
            <small class="text-muted" v-if="codeStatus === 'valid'" style="color: #10b981 !important;">
              <i class="bi bi-check-circle"></i> 邀请码有效
            </small>
            <small class="text-muted" v-else-if="codeStatus === 'invalid'" style="color: #ef4444 !important;">
              <i class="bi bi-x-circle"></i> 邀请码无效
            </small>
          </div>
          
          <div class="alert alert-danger" v-if="error">
            {{ error }}
          </div>
          
          <div class="alert alert-success" v-if="success">
            {{ success }}
          </div>
          
          <button 
            type="submit" 
            class="btn btn-success w-100 mb-3"
            :disabled="loading || (registerForm.role === 'ADMIN' && codeStatus !== 'valid')"
          >
            <span v-if="loading">注册中...</span>
            <span v-else>注册</span>
          </button>
          
          <div class="text-center">
            <router-link to="/login">已有账号？立即登录</router-link>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import axios from 'axios'

const router = useRouter()

const registerForm = ref({
  username: '',
  email: '',
  password: '',
  confirmPassword: '',
  role: 'USER',
  invitationCode: ''
})

const loading = ref(false)
const error = ref('')
const success = ref('')
const validatingCode = ref(false)
const codeStatus = ref('')

async function validateInvitationCode() {
  if (!registerForm.value.invitationCode) {
    error.value = '请输入邀请码'
    return
  }
  
  validatingCode.value = true
  codeStatus.value = ''
  error.value = ''
  
  try {
    const res = await axios.post('/api/invitation/validate', {
      code: registerForm.value.invitationCode
    })
    
    codeStatus.value = res.data.valid ? 'valid' : 'invalid'
    if (!res.data.valid) {
      error.value = res.data.message
    }
  } catch (err) {
    codeStatus.value = 'invalid'
    error.value = '验证邀请码失败'
  } finally {
    validatingCode.value = false
  }
}

async function handleRegister() {
  error.value = ''
  success.value = ''
  
  if (registerForm.value.password !== registerForm.value.confirmPassword) {
    error.value = '两次输入的密码不一致'
    return
  }
  
  if (registerForm.value.password.length < 6) {
    error.value = '密码长度至少为6位'
    return
  }
  
  // 如果是管理员，必须验证邀请码
  if (registerForm.value.role === 'ADMIN' && codeStatus.value !== 'valid') {
    error.value = '请先验证管理员邀请码'
    return
  }
  
  loading.value = true
  
  try {
    const res = await axios.post('/api/users/register', {
      username: registerForm.value.username,
      email: registerForm.value.email,
      password: registerForm.value.password,
      role: registerForm.value.role,
      invitationCode: registerForm.value.invitationCode
    })
    
    if (res.data.success) {
      success.value = '注册成功！正在自动登录...'
      
      // 注册成功后自动登录
      try {
        const loginRes = await axios.post('/api/users/login', {
          username: registerForm.value.username,
          password: registerForm.value.password
        })
        
        if (loginRes.data.success) {
          localStorage.setItem('user', JSON.stringify(loginRes.data.user))
          localStorage.setItem('isLoggedIn', 'true')
          
          success.value = '登录成功！即将跳转...'
          setTimeout(() => {
            // 使用 location.href 强制刷新并跳转
            window.location.href = '/'
          }, 1000)
        } else {
          // 自动登录失败，跳转到登录页
          setTimeout(() => {
            router.push('/login')
          }, 2000)
        }
      } catch (loginErr) {
        // 自动登录失败，跳转到登录页
        setTimeout(() => {
          router.push('/login')
        }, 2000)
      }
    } else {
      error.value = res.data.message || '注册失败'
    }
  } catch (err) {
    console.error('注册错误:', err)
    error.value = err.response?.data?.message || '注册失败，请检查网络连接'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.register-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1a1a2e 0%, #16213e 100%);
}

.register-container {
  width: 100%;
  max-width: 400px;
  padding: 20px;
}

.register-card {
  background: rgba(255, 255, 255, 0.05);
  backdrop-filter: blur(10px);
  border-radius: 16px;
  padding: 40px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.3);
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.register-header {
  text-align: center;
  margin-bottom: 30px;
}

.register-header h2 {
  color: #fff;
  margin-bottom: 8px;
}

.register-header p {
  color: #94a3b8;
  margin: 0;
}

.form-control, .form-select {
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.1);
  color: #fff;
}

.form-control:focus, .form-select:focus {
  background: rgba(255, 255, 255, 0.1);
  border-color: #10b981;
  box-shadow: 0 0 0 0.25rem rgba(16, 185, 129, 0.25);
  color: #fff;
}

.form-control::placeholder {
  color: #64748b;
}

.form-label {
  color: #94a3b8;
}

.btn-success {
  background: linear-gradient(90deg, #10b981, #059669);
  border: none;
}

.btn-success:hover {
  background: linear-gradient(90deg, #059669, #047857);
}

.btn-success:disabled {
  background: #6b7280;
  cursor: not-allowed;
}

.btn-outline-secondary {
  color: #94a3b8;
  border-color: #4b5563;
}

.btn-outline-secondary:hover {
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
  border-color: #6b7280;
}

a {
  color: #10b981;
  text-decoration: none;
}

a:hover {
  color: #34d399;
  text-decoration: underline;
}
</style>