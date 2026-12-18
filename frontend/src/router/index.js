import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getToken, getUser } from '@/utils/auth'

/**
 * 路由表：meta.roles 控制角色可访问范围，meta.title 用于菜单与面包屑
 */
export const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/',
    component: () => import('@/layout/index.vue'),
    redirect: '/home',
    children: [
      {
        path: 'home',
        name: 'Home',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '数据看板', icon: 'DataLine' }
      },

      /* ---------------- 管理员 ---------------- */
      {
        path: 'admin/banner',
        component: () => import('@/views/admin/banner.vue'),
        meta: { title: '轮播图管理', icon: 'Picture', roles: ['ADMIN'], group: '门户管理' }
      },
      {
        path: 'admin/admin-info',
        component: () => import('@/views/admin/adminInfo.vue'),
        meta: { title: '管理员信息', icon: 'Avatar', roles: ['ADMIN'], group: '系统管理' }
      },
      {
        path: 'admin/student',
        component: () => import('@/views/admin/student.vue'),
        meta: { title: '高校学生信息', icon: 'User', roles: ['ADMIN'], group: '系统管理' }
      },
      {
        path: 'admin/doctor',
        component: () => import('@/views/admin/doctor.vue'),
        meta: { title: '医生信息', icon: 'UserFilled', roles: ['ADMIN'], group: '系统管理' }
      },
      {
        path: 'admin/consultation',
        component: () => import('@/views/admin/consultation.vue'),
        meta: { title: '健康问诊', icon: 'ChatDotRound', roles: ['ADMIN'], group: '健康服务' }
      },
      {
        path: 'admin/appointment',
        component: () => import('@/views/admin/appointment.vue'),
        meta: { title: '体检预约', icon: 'Calendar', roles: ['ADMIN'], group: '健康服务' }
      },
      {
        path: 'admin/checkup-type',
        component: () => import('@/views/admin/checkupType.vue'),
        meta: { title: '体检类型', icon: 'List', roles: ['ADMIN'], group: '健康服务' }
      },
      {
        path: 'admin/hospital',
        component: () => import('@/views/admin/hospital.vue'),
        meta: { title: '医院信息', icon: 'OfficeBuilding', roles: ['ADMIN'], group: '健康服务' }
      },
      {
        path: 'admin/health-record',
        component: () => import('@/views/admin/healthRecord.vue'),
        meta: { title: '健康档案', icon: 'Document', roles: ['ADMIN'], group: '健康档案' }
      },
      {
        path: 'admin/health-rating',
        component: () => import('@/views/admin/healthRating.vue'),
        meta: { title: '健康评级', icon: 'TrendCharts', roles: ['ADMIN'], group: '健康档案' }
      },
      {
        path: 'admin/prediction',
        component: () => import('@/views/admin/prediction.vue'),
        meta: { title: '病情预测', icon: 'FirstAidKit', roles: ['ADMIN'], group: '健康档案' }
      },
      {
        path: 'admin/questionnaire',
        component: () => import('@/views/admin/questionnaire.vue'),
        meta: { title: '问卷调查', icon: 'EditPen', roles: ['ADMIN'], group: '问卷管理' }
      },
      {
        path: 'admin/survey-answer',
        component: () => import('@/views/admin/surveyAnswer.vue'),
        meta: { title: '问卷回答', icon: 'Notebook', roles: ['ADMIN'], group: '问卷管理' }
      },

      /* ---------------- 学生 ---------------- */
      {
        path: 'student/consultation',
        component: () => import('@/views/student/consultation.vue'),
        meta: { title: '健康问诊', icon: 'ChatDotRound', roles: ['STUDENT'], group: '健康服务' }
      },
      {
        path: 'student/appointment',
        component: () => import('@/views/student/appointment.vue'),
        meta: { title: '体检预约', icon: 'Calendar', roles: ['STUDENT'], group: '健康服务' }
      },
      {
        path: 'student/health-record',
        component: () => import('@/views/student/healthRecord.vue'),
        meta: { title: '健康档案', icon: 'Document', roles: ['STUDENT'], group: '健康档案' }
      },
      {
        path: 'student/prediction',
        component: () => import('@/views/student/prediction.vue'),
        meta: { title: '病情预测', icon: 'FirstAidKit', roles: ['STUDENT'], group: '健康服务' }
      },
      {
        path: 'student/survey',
        component: () => import('@/views/student/survey.vue'),
        meta: { title: '问卷调查', icon: 'EditPen', roles: ['STUDENT'], group: '健康档案' }
      },
      {
        path: 'student/my-survey',
        component: () => import('@/views/student/mySurvey.vue'),
        meta: { title: '我的问卷', icon: 'Notebook', roles: ['STUDENT'], group: '健康档案' }
      },
      {
        path: 'student/profile',
        component: () => import('@/views/student/profile.vue'),
        meta: { title: '个人资料', icon: 'Setting', roles: ['STUDENT'] }
      },

      /* ---------------- 医生 ---------------- */
      {
        path: 'doctor/consultation',
        component: () => import('@/views/doctor/consultation.vue'),
        meta: { title: '病历问诊', icon: 'ChatLineSquare', roles: ['DOCTOR'] }
      },
      {
        path: 'doctor/survey-answer',
        component: () => import('@/views/doctor/surveyAnswer.vue'),
        meta: { title: '问卷审核', icon: 'Notebook', roles: ['DOCTOR'] }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/error/NotFound.vue'),
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const token = getToken()
  if (to.path === '/login') {
    next()
    return
  }
  if (!token) {
    // 记录原始地址，登录成功后回跳，避免用户丢失上下文
    next({ path: '/login', query: to.path === '/' ? {} : { redirect: to.fullPath } })
    return
  }
  const user = getUser()
  const roles = to.meta?.roles
  if (roles && user && !roles.includes(user.role)) {
    // 越权访问：回到本角色工作台，并说明原因，避免"点了没反应"
    ElMessage.warning('当前账号无权访问该页面，已返回工作台')
    next('/home')
    return
  }
  next()
})

router.afterEach((to) => {
  // 统一页面标题，方便多标签页区分
  const title = to.meta?.title
  document.title = title ? `${title} · 学生健康管理` : '学生健康管理'
})

router.onError((error) => {
  // 版本更新后旧 chunk 失效会白屏，这里提示并自动重载一次
  const message = error?.message || ''
  if (/Failed to fetch dynamically imported module|Importing a module script failed|Loading chunk/i.test(message)) {
    ElMessage.error('页面资源已更新，正在重新加载…')
    setTimeout(() => window.location.reload(), 800)
  }
})

export default router
