import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue'),
    meta: { requiresAuth: false }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('../views/Register.vue'),
    meta: { requiresAuth: false }
  },
  {
    path: '/',
    name: 'Dashboard',
    component: () => import('../views/Dashboard.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/logs',
    name: 'Logs',
    component: () => import('../views/Logs.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/statistics',
    name: 'Statistics',
    component: () => import('../views/Statistics.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/analysis',
    name: 'Analysis',
    component: () => import('../views/Analysis.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/anomalies',
    name: 'Anomalies',
    component: () => import('../views/Anomalies.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/users',
    name: 'Users',
    component: () => import('../views/Users.vue'),
    meta: { requiresAuth: true, requiresAdmin: true }
  },
  {
    path: '/settings',
    name: 'Settings',
    component: () => import('../views/Settings.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/system-test',
    name: 'SystemTest',
    component: () => import('../views/SystemTest.vue'),
    meta: { requiresAuth: true, requiresAdmin: true }
  },
  {
    path: '/collection',
    name: 'Collection',
    component: () => import('../views/Collection.vue'),
    meta: { requiresAuth: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由鉴权守卫
router.beforeEach((to, from, next) => {
  const isLoggedIn = localStorage.getItem('isLoggedIn') === 'true'
  const userStr = localStorage.getItem('user')
  let userRole = 'USER'
  
  if (userStr) {
    try {
      const user = JSON.parse(userStr)
      userRole = user.role || 'USER'
    } catch (e) {
      console.error('解析用户信息失败', e)
    }
  }
  
  // 如果页面需要认证
  if (to.meta.requiresAuth !== false) {
    if (!isLoggedIn) {
      next('/login')
      return
    }
    
    // 如果页面需要管理员权限
    if (to.meta.requiresAdmin && userRole !== 'ADMIN') {
      alert('您没有权限访问此页面')
      next('/')
      return
    }
  }
  
  // 如果已登录且访问登录页或注册页，跳转到首页
  if ((to.path === '/login' || to.path === '/register') && isLoggedIn) {
    next('/')
    return
  }
  
  next()
})

export default router