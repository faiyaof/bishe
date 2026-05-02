<template>
  <div class="login-container">
    <!-- 左上角系统标志 -->
    <div class="system-logo">
      <div class="la-badge">LA</div>
      <div class="la-text">Log<span>Analyzer</span></div>
    </div>

    <!-- 主题切换按钮 -->
    <button class="theme-toggle-btn" @click="toggleTheme" :title="isNight ? '切换到日间模式' : '切换到夜间模式'">
      <i :class="isNight ? 'bi bi-sun-fill' : 'bi bi-moon-stars-fill'"></i>
    </button>

    <!-- 左侧：登录表单 -->
    <div class="login-left">
      <div class="login-card">
        <div class="brand">
          <h2>日志分析系统</h2>
          <p>请登录以继续</p>
        </div>

        <form @submit.prevent="handleLogin">
          <div class="input-group-auth">
            <span class="input-icon-auth">
              <i class="bi bi-person"></i>
            </span>
            <input
              type="text"
              class="input-auth"
              v-model="loginForm.username"
              required
              placeholder="请输入用户名"
            >
          </div>

          <div class="input-group-auth">
            <span class="input-icon-auth">
              <i class="bi bi-lock"></i>
            </span>
            <input
              type="password"
              class="input-auth"
              v-model="loginForm.password"
              required
              placeholder="请输入密码"
            >
          </div>

          <div v-if="error" class="alert-login">
            <i class="bi bi-exclamation-triangle-fill"></i>
            {{ error }}
          </div>

          <div class="form-extras">
            <label class="remember-label">
              <input type="checkbox" v-model="rememberMe">
              记住我
            </label>
            <a href="#" class="forgot-link">忘记密码?</a>
          </div>

          <button
            type="submit"
            class="btn-login"
            :disabled="loading"
          >
            <span v-if="loading" class="loading-spinner">
              <span class="spinner-small"></span>
              登录中...
            </span>
            <span v-else>登 录</span>
          </button>
        </form>

        <div class="register-link">
          没有账号？<router-link to="/register">立即注册</router-link>
        </div>
      </div>
    </div>

    <!-- 右侧：品牌展示区 -->
    <div class="login-right">
      <!-- 日间：日出场景 -->
      <div class="sunrise-container">
        <div class="sun-disc"></div>
        <div class="sun-rays"></div>
        <div class="cloud cloud-1"></div>
        <div class="cloud cloud-2"></div>
        <div class="cloud cloud-3"></div>
        <span class="bird bird-1">︿</span>
        <span class="bird bird-2">︿</span>
        <span class="bird bird-3">︿</span>
        <span class="bird bird-4">︿</span>
      </div>

      <!-- 夜间：科技网格 + 光晕 -->
      <div class="grid-bg"></div>
      <div class="glow glow-1"></div>
      <div class="glow glow-2"></div>
      <div class="particles" ref="particlesRef"></div>

      <!-- 品牌内容 -->
      <div class="brand-content">
        <div class="typewriter-wrapper">
          <span class="typewriter">{{ displayedText }}<span class="cursor">|</span></span>
        </div>
        <div class="subtitle">大模型代码生成 · 日志分析平台</div>
        <div class="divider"></div>
        <div class="features">
          <div class="feature-item">
            <i class="bi bi-graph-up feature-icon"></i>
            <div class="feature-label">智能分析</div>
          </div>
          <div class="feature-item">
            <i class="bi bi-lightning-charge feature-icon"></i>
            <div class="feature-label">实时监控</div>
          </div>
          <div class="feature-item">
            <i class="bi bi-search feature-icon"></i>
            <div class="feature-label">深度洞察</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import axios from 'axios'

const router = useRouter()

const loginForm = ref({
  username: '',
  password: ''
})

const loading = ref(false)
const error = ref('')
const rememberMe = ref(true)
const isNight = ref(false)

const displayedText = ref('')
const particlesRef = ref(null)

const fullText = '欢迎来到代码日志分析平台'
let typewriterTimer = null
let charIndex = 0
let isDeleting = false

const TYPE_SPEED = 100
const DELETE_SPEED = 50
const PAUSE_AFTER_TYPE = 2000
const PAUSE_AFTER_DELETE = 800

function typeLoop() {
  if (!isDeleting) {
    if (charIndex < fullText.length) {
      displayedText.value = fullText.substring(0, charIndex + 1)
      charIndex++
      typewriterTimer = setTimeout(typeLoop, TYPE_SPEED + Math.random() * 40)
    } else {
      isDeleting = true
      typewriterTimer = setTimeout(typeLoop, PAUSE_AFTER_TYPE)
    }
  } else {
    if (charIndex > 0) {
      charIndex--
      displayedText.value = fullText.substring(0, charIndex)
      typewriterTimer = setTimeout(typeLoop, DELETE_SPEED)
    } else {
      isDeleting = false
      typewriterTimer = setTimeout(typeLoop, PAUSE_AFTER_DELETE)
    }
  }
}

function toggleTheme() {
  isNight.value = !isNight.value
  const mode = isNight.value ? 'night' : 'day'
  document.documentElement.classList.toggle('theme-night', isNight.value)
  document.documentElement.classList.toggle('theme-day', !isNight.value)
  localStorage.setItem('theme', mode)
}

function applyTheme(theme) {
  isNight.value = theme === 'night'
  document.documentElement.classList.toggle('theme-night', theme === 'night')
  document.documentElement.classList.toggle('theme-day', theme !== 'night')
}

function createParticles() {
  if (!particlesRef.value) return
  const container = particlesRef.value
  container.innerHTML = ''
  for (let i = 0; i < 50; i++) {
    const particle = document.createElement('div')
    particle.className = 'particle'
    particle.style.left = Math.random() * 100 + '%'
    particle.style.top = Math.random() * 100 + '%'
    particle.style.animationDelay = Math.random() * 3 + 's'
    particle.style.animationDuration = (2 + Math.random() * 4) + 's'
    container.appendChild(particle)
  }
}

onMounted(() => {
  const saved = localStorage.getItem('theme') || 'day'
  applyTheme(saved)
  typeLoop()
  createParticles()
})

onUnmounted(() => {
  if (typewriterTimer) clearTimeout(typewriterTimer)
})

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
