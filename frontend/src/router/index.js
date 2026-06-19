import { createRouter, createWebHistory } from 'vue-router'
import Home from '../components/Home.vue'
import Overview from '../components/Overview.vue'
import Dashboard from '../components/Dashboard.vue'
import DeviceControl from '../components/DeviceControl.vue'
import DeviceBinding from '../components/DeviceBinding.vue'
import Strategy from '../components/Strategy.vue'
import LinkageLog from '../components/LinkageLog.vue'
import Login from '../components/Login.vue'
import Profile from '../components/Profile.vue'
import AuditLog from '../components/AuditLog.vue'
import UserManage from '../components/UserManage.vue'
import CameraMonitor from '../components/CameraMonitor.vue'
import ReportPage from '../components/ReportPage.vue'

const routes = [
  { path: '/', redirect: '/home' },
  { path: '/home', name: 'Home', component: Home, meta: { requiresAuth: true } },
  { path: '/login', name: 'Login', component: Login },
  { path: '/overview', name: 'Overview', component: Overview, meta: { requiresAuth: true } },
  { path: '/dashboard', name: 'Dashboard', component: Dashboard, meta: { requiresAuth: true } },
  { path: '/device-control', name: 'DeviceControl', component: DeviceControl, meta: { requiresAuth: true } },
  { path: '/device-binding', name: 'DeviceBinding', component: DeviceBinding, meta: { requiresAuth: true } },
  { path: '/strategy', name: 'Strategy', component: Strategy, meta: { requiresAuth: true } },
  { path: '/linkage-log', name: 'LinkageLog', component: LinkageLog, meta: { requiresAuth: true } },
  { path: '/profile', name: 'Profile', component: Profile, meta: { requiresAuth: true } },
  { path: '/audit-log', name: 'AuditLog', component: AuditLog, meta: { requiresAuth: true } },
  { path: '/admin/users', name: 'UserManage', component: UserManage, meta: { requiresAuth: true } },
  { path: '/camera', name: 'CameraMonitor', component: CameraMonitor, meta: { requiresAuth: true } },
  { path: '/report', name: 'ReportPage', component: ReportPage, meta: { requiresAuth: true } }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token')
  if (to.meta.requiresAuth && !token) {
    next({ name: 'Login', query: { redirect: to.fullPath } })
  } else {
    next()
  }
})

export default router
