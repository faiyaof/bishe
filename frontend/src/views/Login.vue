<template>
  <div class="login-page">
    <div class="login-container">
      <div class="login-card">
        <div class="login-header">
          <h2>日志分析系统</h2>
          <p>请登录以继续</p>
        </div>
        
        <form @submit.prevent="handleLogin">
          <div class="mb-3">
            <label class="form-label">用户名</label>
            <input 
              type="text" 
              class="form-control" 
              v-model="loginForm.username" 
              required
              placeholder="请输入用户名"
            >
          </div>
          
          <div class="mb-3">
            <label class="form-label">密码</label>
            <input 
              type="password" 
              class="form-control" 
              v-model="loginForm.password" 
              required
              placeholder="请输入密码"
            >
          </div>
          
          <div class="alert alert-danger" v-if="error">
            {{ error }}
          </div>
          
          <button 
            type="submit" 
            class="btn btn-primary w-100 mb-3"
            :disabled="loading"
          >
            <span v-if="loading">登录中...</span>
            <span v-else>登录</span>
          </button>
          
          <div class="text-center">
            <router-link to="/register">没有账号？立即注册</router-link>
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

const loginForm = ref({
  username: '',
  password: ''
})

const loading = ref(false)
const error = ref('')

async function handleLogin() {
  loading.value = true
  error.value = ''
  
  try {
    const res = await axios.post('/api/users/login', {
      username: loginForm.value.username,
      password: loginForm.value.password
    })
    
    if (res.data.success) {
      // 保存JWT token和用户信息到 localStorage
      localStorage.setItem('token', res.data.token)
      localStorage.setItem('user', JSON.stringify(res.data.user))
      localStorage.setItem('isLoggedIn', 'true')
      
      // 设置axios默认header
      axios.defaults.headers.common['Authorization'] = `Bearer ${res.data.token}`
      
      // 跳转到首页并刷新页面以更新用户信息
      window.location.href = '/'
    } else {
      error.value = res.data.message || '登录失败'
    }
  } catch (err) {
    console.error('登录错误:', err)
    error.value = err.response?.data?.message || '登录失败，请检查网络连接'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1a1a2e 0%, #16213e 100%);
}

.login-container {
  width: 100%;
  max-width: 400px;
  padding: 20px;
}

.login-card {
  background: rgba(255, 255, 255, 0.05);
  backdrop-filter: blur(10px);
  border-radius: 16px;
  padding: 40px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.3);
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.login-header {
  text-align: center;
  margin-bottom: 30px;
}

.login-header h2 {
  color: #fff;
  margin-bottom: 8px;
}

.login-header p {
  color: #94a3b8;
  margin: 0;
}

.form-control {
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.1);
  color: #fff;
}

.form-control:focus {
  background: rgba(255, 255, 255, 0.1);
  border-color: #6366f1;
  box-shadow: 0 0 0 0.25rem rgba(99, 102, 241, 0.25);
  color: #fff;
}

.form-control::placeholder {
  color: #64748b;
}

.form-label {
  color: #94a3b8;
}

.btn-primary {
  background: linear-gradient(90deg, #6366f1, #8b5cf6);
  border: none;
}

.btn-primary:hover {
  background: linear-gradient(90deg, #4f46e5, #7c3aed);
}

a {
  color: #6366f1;
  text-decoration: none;
}

a:hover {
  color: #8b5cf6;
  text-decoration: underline;
}
</style>