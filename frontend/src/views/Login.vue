<template>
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
      localStorage.setItem('token', res.data.token)
      localStorage.setItem('user', JSON.stringify(res.data.user))
      localStorage.setItem('isLoggedIn', 'true')

      axios.defaults.headers.common['Authorization'] = `Bearer ${res.data.token}`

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
