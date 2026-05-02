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

    <!-- 左侧：注册表单 -->
    <div class="login-left">
      <div class="login-card register-form-card">
        <div class="brand">
          <h2>创建账号</h2>
          <p>注册新账号以开始使用</p>
        </div>

        <form @submit.prevent="handleRegister">
          <div class="input-group-auth">
            <span class="input-icon-auth">
              <i class="bi bi-person"></i>
            </span>
            <input
              type="text"
              class="input-auth"
              v-model="registerForm.username"
              required
              placeholder="请输入用户名"
            >
          </div>

          <div class="input-group-auth">
            <span class="input-icon-auth">
              <i class="bi bi-envelope"></i>
            </span>
            <input
              type="email"
              class="input-auth"
              v-model="registerForm.email"
              required
              placeholder="请输入邮箱"
            >
          </div>

          <div class="input-group-auth">
            <span class="input-icon-auth">
              <i class="bi bi-lock"></i>
            </span>
            <input
              type="password"
              class="input-auth"
              v-model="registerForm.password"
              required
              placeholder="请输入密码（至少6位）"
            >
          </div>

          <div class="input-group-auth">
            <span class="input-icon-auth">
              <i class="bi bi-lock-fill"></i>
            </span>
            <input
              type="password"
              class="input-auth"
              v-model="registerForm.confirmPassword"
              required
              placeholder="请再次输入密码"
            >
          </div>

          <div class="input-group-auth">
            <span class="input-icon-auth">
              <i class="bi bi-person-badge"></i>
            </span>
            <select class="input-auth input-select" v-model="registerForm.role">
              <option value="USER">普通用户</option>
              <option value="ADMIN">管理员</option>
            </select>
          </div>

          <!-- 管理员邀请码 -->
          <div class="input-group-auth invite-code-group" v-if="registerForm.role === 'ADMIN'">
            <span class="input-icon-auth">
              <i class="bi bi-key"></i>
            </span>
            <input
              type="text"
              class="input-auth"
              v-model="registerForm.invitationCode"
              required
              placeholder="请输入管理员邀请码"
            >
            <button
              type="button"
              class="verify-code-btn"
              @click="validateInvitationCode"
              :disabled="validatingCode"
            >
              <span v-if="validatingCode">验证中</span>
              <span v-else>验证</span>
            </button>
            <div class="code-status" :class="codeStatus" v-if="codeStatus">
              <i :class="codeStatus === 'valid' ? 'bi bi-check-circle-fill' : 'bi bi-x-circle-fill'"></i>
              {{ codeStatus === 'valid' ? '邀请码有效' : '邀请码无效' }}
            </div>
          </div>

          <div v-if="error" class="alert-login">
            <i class="bi bi-exclamation-triangle-fill"></i>
            {{ error }}
          </div>

          <div v-if="success" class="alert-login" style="background: rgba(34,197,94,0.1); border-color: rgba(34,197,94,0.3); color: #16a34a;">
            <i class="bi bi-check-circle-fill"></i>
            {{ success }}
          </div>

          <button
            type="submit"
            class="btn-login btn-register"
            :disabled="loading || (registerForm.role === 'ADMIN' && codeStatus !== 'valid')"
          >
            <span v-if="loading" class="loading-spinner">
              <span class="spinner-small"></span>
              注册中...
            </span>
            <span v-else>注 册</span>
          </button>
        </form>

        <div class="register-link">
          已有账号？<router-link to="/login">立即登录</router-link>
        </div>
      </div>
    </div>

    <!-- 右侧：品牌展示区 -->
    <div class="login-right">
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

      <div class="grid-bg"></div>
      <div class="glow glow-1"></div>
      <div class="glow glow-2"></div>
      <div class="particles" ref="particlesRef"></div>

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
            window.location.href = '/'
          }, 1000)
        } else {
          setTimeout(() => {
            router.push('/login')
          }, 2000)
        }
      } catch (loginErr) {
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
