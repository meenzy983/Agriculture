import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/home' },
  {
    path: '/login',
    name: 'Login',
    component: () => import('../components/Login.vue'),
    meta: { title: '身份认证' }
  },
  {
    path: '/home',
    name: 'Home',
    component: () => import('../components/Home.vue'),
    meta: { requiresAuth: true, title: '态势总览', subtitle: '全域温室集群健康评估、实时环境快照与活跃告警处置' }
  },
  {
    path: '/dashboard',
    name: 'Dashboard',
    component: () => import('../components/Dashboard.vue'),
    meta: { requiresAuth: true, title: '环境看板', subtitle: '多维传感器实时遥测、时序趋势曲线与跨时段环境比对' }
  },
  {
    path: '/overview',
    name: 'Overview',
    component: () => import('../components/Overview.vue'),
    meta: { requiresAuth: true, title: '温室矩阵', subtitle: '温室舱室生命周期管理、在线状态筛查与执行器工况一览' }
  },
  {
    path: '/device-control',
    name: 'DeviceControl',
    component: () => import('../components/DeviceControl.vue'),
    meta: { requiresAuth: true, title: '现场控制', subtitle: '补光、环流风、滴灌与遮阳四路执行回路远程指令下发' }
  },
  {
    path: '/strategy',
    name: 'Strategy',
    component: () => import('../components/Strategy.vue'),
    meta: { requiresAuth: true, title: '策略与阈值', subtitle: '环境联动自动化规则、Cron 定时任务与安全越界告警阈值' }
  },
  {
    path: '/linkage-log',
    name: 'LinkageLog',
    component: () => import('../components/LinkageLog.vue'),
    meta: { requiresAuth: true, title: '运行与告警日志', subtitle: '自动化联动触发轨迹追踪与历史阈值告警闭环处置' }
  },
  {
    path: '/device-binding',
    name: 'DeviceBinding',
    component: () => import('../components/DeviceBinding.vue'),
    meta: { requiresAuth: true, title: '设备拓扑绑定', subtitle: '物理采集网关与执行节点同温室舱室的映射管理' }
  },
  {
    path: '/camera',
    name: 'CameraMonitor',
    component: () => import('../components/CameraMonitor.vue'),
    meta: { requiresAuth: true, title: '视频巡检', subtitle: '多路温室视频流矩阵监看与全屏巡检视图' }
  },
  {
    path: '/report',
    name: 'ReportPage',
    component: () => import('../components/ReportPage.vue'),
    meta: { requiresAuth: true, title: '统计报表', subtitle: '日 / 周 / 月多周期环境指标极值、均值与中位数统计分析' }
  },
  {
    path: '/audit-log',
    name: 'AuditLog',
    component: () => import('../components/AuditLog.vue'),
    meta: { requiresAuth: true, title: '安全审计', subtitle: '用户登录、设备控制、规则变更与生物特征操作留痕' }
  },
  {
    path: '/admin/users',
    name: 'UserManage',
    component: () => import('../components/UserManage.vue'),
    meta: { requiresAuth: true, title: '成员与权限', subtitle: '系统账号角色分配、即时启停与计划任务管控' }
  },
  {
    path: '/profile',
    name: 'Profile',
    component: () => import('../components/Profile.vue'),
    meta: { requiresAuth: true, title: '账户与安防设置', subtitle: '个人资料、人脸生物特征库与多渠道告警通知订阅' }
  }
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
