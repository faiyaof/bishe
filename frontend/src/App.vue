<template>
  <div class="app-container">
    <!-- 侧边栏 -->
    <nav class="sidebar" :class="{ collapsed: sidebarCollapsed }">
      <div class="sidebar-header">
        <h4 v-if="!sidebarCollapsed">
          <i class="bi bi-graph-up-arrow"></i> 日志分析系统
        </h4>
        <button class="btn btn-link" @click="toggleSidebar">
          <i class="bi" :class="sidebarCollapsed ? 'bi-chevron-right' : 'bi-chevron-left'"></i>
        </button>
      </div>
      
      <ul class="nav flex-column">
        <li class="nav-item">
          <router-link to="/" class="nav-link">
            <i class="bi bi-speedometer2"></i>
            <span v-if="!sidebarCollapsed">仪表盘</span>
          </router-link>
        </li>
        <li class="nav-item">
          <router-link to="/logs" class="nav-link">
            <i class="bi bi-list-ul"></i>
            <span v-if="!sidebarCollapsed">日志查询</span>
          </router-link>
        </li>
        <li class="nav-item">
          <router-link to="/statistics" class="nav-link">
            <i class="bi bi-bar-chart"></i>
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
            <i class="bi bi-exclamation-triangle"></i>
            <span v-if="!sidebarCollapsed">异常检测</span>
          </router-link>
        </li>
        <!-- 管理员专属菜单 -->
        <li class="nav-item" v-if="isAdmin">
          <router-link to="/users" class="nav-link">
            <i class="bi bi-people"></i>
            <span v-if="!sidebarCollapsed">用户管理</span>
          </router-link>
        </li>
        <li class="nav-item" v-if="isAdmin">
          <router-link to="/system-test" class="nav-link">
            <i class="bi bi-speedometer"></i>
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
        <small class="text-muted">v1.0.0</small>
      </div>
    </nav>
    
    <!-- 主内容区 -->
    <main class="main-content">
      <!-- 顶部导航 -->
      <header class="top-nav">
        <div class="d-flex align-items-center">
          <h5 class="mb-0">{{ currentPageTitle }}</h5>
        </div>
        <div class="d-flex align-items-center gap-3">
          <span class="badge bg-success" v-if="systemStatus === 'healthy'">
            <i class="bi bi-circle-fill"></i> 系统正常
          </span>
          <span class="badge bg-danger" v-else>
            <i class="bi bi-circle-fill"></i> 系统异常
          </span>
          <span class="badge" :class="isAdmin ? 'bg-warning' : 'bg-info'">
            {{ isAdmin ? '管理员' : '普通用户' }}
          </span>
          <div class="dropdown">
            <button class="btn btn-outline-secondary btn-sm dropdown-toggle" data-bs-toggle="dropdown">
              <i class="bi bi-person-circle"></i> {{ currentUser }}
            </button>
            <ul class="dropdown-menu">
              <li><a class="dropdown-item" href="#" @click="logout">退出登录</a></li>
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
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const sidebarCollapsed = ref(false)
const systemStatus = ref('healthy')
const currentUser = ref('用户')
const userRole = ref('USER')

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
    '/system-test': '系统测试'
  }
  return titles[route.path] || '大模型代码生成日志分析系统'
})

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
})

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