<template>
  <div class="app-container">
    <!-- 登录注册页面 - 全屏显示，不显示侧边栏 -->
    <div v-if="$route.meta?.requiresAuth === false" class="auth-page">
      <router-view />
    </div>
    
    <!-- 需要认证的页面 - 显示侧边栏和顶部导航 -->
    <div v-else class="main-layout">
      <!-- 侧边栏 -->
      <nav class="sidebar" :class="{ collapsed: sidebarCollapsed }">
        <div class="sidebar-header">
          <h4 v-if="!sidebarCollapsed">
            <i class="bi bi-graph-up-arrow"></i> LogAnalyzer
          </h4>
          <button class="btn btn-link" @click="toggleSidebar">
            <i class="bi" :class="sidebarCollapsed ? 'bi-chevron-right' : 'bi-chevron-left'"></i>
          </button>
        </div>
        
        <ul class="nav flex-column">
          <!-- 数据概览 -->
          <li class="nav-item">
            <router-link to="/" class="nav-link">
              <i class="bi bi-grid-1x2-fill"></i>
              <span v-if="!sidebarCollapsed">仪表盘</span>
            </router-link>
          </li>
          
          <!-- 数据管理分组 -->
          <li class="nav-item" v-if="!sidebarCollapsed">
            <div class="nav-section-title">数据管理</div>
          </li>
          <li class="nav-item">
            <router-link to="/logs" class="nav-link">
              <i class="bi bi-file-text"></i>
              <span v-if="!sidebarCollapsed">日志查询</span>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/collection" class="nav-link">
              <i class="bi bi-cloud-download"></i>
              <span v-if="!sidebarCollapsed">数据采集</span>
            </router-link>
          </li>
          
          <!-- 分析工具分组 -->
          <li class="nav-item" v-if="!sidebarCollapsed">
            <div class="nav-section-title">分析工具</div>
          </li>
          <li class="nav-item">
            <router-link to="/statistics" class="nav-link">
              <i class="bi bi-bar-chart-line"></i>
              <span v-if="!sidebarCollapsed">统计分析</span>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/analysis" class="nav-link">
              <i class="bi bi-cpu"></i>
              <span v-if="!sidebarCollapsed">智能分析</span>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/anomalies" class="nav-link">
              <i class="bi bi-exclamation-diamond"></i>
              <span v-if="!sidebarCollapsed">异常检测</span>
            </router-link>
          </li>
          
          <!-- 系统管理分组 -->
          <li class="nav-item" v-if="!sidebarCollapsed && isAdmin">
            <div class="nav-section-title">系统管理</div>
          </li>
          <li class="nav-item" v-if="isAdmin">
            <router-link to="/users" class="nav-link">
              <i class="bi bi-people"></i>
              <span v-if="!sidebarCollapsed">用户管理</span>
            </router-link>
          </li>
          <li class="nav-item" v-if="isAdmin">
            <router-link to="/system-test" class="nav-link">
              <i class="bi bi-speedometer2"></i>
              <span v-if="!sidebarCollapsed">系统测试</span>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/settings" class="nav-link">
              <i class="bi bi-gear"></i>
              <span v-if="!sidebarCollapsed">系统设置</span>
            </router-link>
          </li>
        </ul>
        
        <div class="sidebar-footer" v-if="!sidebarCollapsed">
          <div class="version-badge">
            <span class="version-dot"></span>
            <span>v1.0.0</span>
          </div>
        </div>
      </nav>
      
      <!-- 主内容区 -->
      <main class="main-content">
        <!-- 顶部导航 -->
        <header class="top-nav">
          <div class="d-flex align-items-center gap-3">
            <h5 class="mb-0">{{ currentPageTitle }}</h5>
            <span class="header-divider"></span>
            <span class="header-time">{{ currentTime }}</span>
          </div>
          <div class="d-flex align-items-center gap-3">
            <div class="status-indicator" :class="systemStatus">
              <span class="status-dot"></span>
              <span>{{ systemStatus === 'healthy' ? '系统正常' : '系统异常' }}</span>
            </div>
            <span class="role-badge" :class="isAdmin ? 'admin' : 'user'">
              <i class="bi" :class="isAdmin ? 'bi-shield-check' : 'bi-person'"></i>
              {{ isAdmin ? '管理员' : '普通用户' }}
            </span>
            <div class="dropdown">
              <button class="user-menu-btn" data-bs-toggle="dropdown">
                <div class="user-avatar">{{ currentUser.charAt(0).toUpperCase() }}</div>
                <span class="user-name">{{ currentUser }}</span>
                <i class="bi bi-chevron-down"></i>
              </button>
              <ul class="dropdown-menu dropdown-menu-end">
                <li><a class="dropdown-item" href="#" @click="logout">
                  <i class="bi bi-box-arrow-right"></i> 退出登录
                </a></li>
              </ul>
            </div>
          </div>
        </header>
        
        <!-- 页面内容 -->
        <div class="content-wrapper">
          <router-view />
        </div>
      </main>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const sidebarCollapsed = ref(false)
const systemStatus = ref('healthy')
const currentUser = ref('用户')
const userRole = ref('USER')
const currentTime = ref('')

const isAdmin = computed(() => userRole.value === 'ADMIN')

const currentPageTitle = computed(() => {
  const titles = {
    '/': '仪表盘概览',
    '/logs': '日志查询',
    '/statistics': '统计分析',
    '/analysis': '智能分析',
    '/anomalies': '异常检测',
    '/users': '用户管理',
    '/settings': '系统设置',
    '/system-test': '系统测试',
    '/collection': '模拟生成'
  }
  return titles[route.path] || '大模型代码生成日志分析系统'
})

let timeInterval = null

onMounted(() => {
  // 从 localStorage 获取用户信息
  const userStr = localStorage.getItem('user')
  if (userStr) {
    try {
      const user = JSON.parse(userStr)
      currentUser.value = user.username || '用户'
      userRole.value = user.role || 'USER'
    } catch (e) {
      console.error('解析用户信息失败', e)
    }
  }
  
  // 更新时间
  updateTime()
  timeInterval = setInterval(updateTime, 1000)
})

onUnmounted(() => {
  if (timeInterval) {
    clearInterval(timeInterval)
  }
})

function updateTime() {
  const now = new Date()
  currentTime.value = now.toLocaleString('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit'
  })
}

function toggleSidebar() {
  sidebarCollapsed.value = !sidebarCollapsed.value
}

function logout() {
  // 清除登录状态和token
  localStorage.removeItem('isLoggedIn')
  localStorage.removeItem('user')
  localStorage.removeItem('token')
  // 跳转到登录页
  router.push('/login')
}
</script>
