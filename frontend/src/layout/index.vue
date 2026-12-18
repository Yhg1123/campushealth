<template>
  <div class="layout" :class="{ 'is-collapsed': collapse, 'is-mobile': isMobile }">
    <!-- 侧边导航 -->
    <aside class="aside" :class="{ 'aside-open': mobileOpen }">
      <div class="brand">
        <div class="brand-mark">
          <el-icon :size="20"><FirstAidKit /></el-icon>
        </div>
        <div v-show="!collapse" class="brand-text">
          <div class="brand-name">学生健康管理</div>
          <div class="brand-sub">CAMPUS HEALTH</div>
        </div>
      </div>

      <div v-show="!collapse" class="role-chip">
        <el-icon :size="13"><component :is="roleIcon" /></el-icon>
        <span>{{ roleText }}视角</span>
      </div>

      <el-scrollbar class="nav-scroll">
        <nav class="nav">
          <template v-for="node in menus" :key="node.key">
            <div v-if="node.kind === 'group'" class="nav-group">
              <div v-show="!collapse" class="nav-group-title">{{ node.title }}</div>
              <el-tooltip
                v-for="item in node.items"
                :key="item.path"
                :content="item.title"
                placement="right"
                :disabled="!collapse"
              >
                <a class="nav-item" :class="{ active: isActive(item.path) }" @click="go(item.path)">
                  <el-icon :size="17"><component :is="item.icon" /></el-icon>
                  <span v-show="!collapse" class="nav-text">{{ item.title }}</span>
                </a>
              </el-tooltip>
            </div>
            <el-tooltip v-else :content="node.title" placement="right" :disabled="!collapse">
              <a class="nav-item" :class="{ active: isActive(node.path) }" @click="go(node.path)">
                <el-icon :size="17"><component :is="node.icon" /></el-icon>
                <span v-show="!collapse" class="nav-text">{{ node.title }}</span>
              </a>
            </el-tooltip>
          </template>
        </nav>
      </el-scrollbar>

      <div class="aside-foot">
        <span v-show="!collapse" class="version">v1.0.0 · Spring Boot + Vue3</span>
        <span v-show="collapse" class="version-dot"></span>
      </div>

      <div v-if="isMobile" class="aside-close" @click="mobileOpen = false">
        <el-icon><Close /></el-icon>
      </div>
    </aside>

    <div v-if="isMobile && mobileOpen" class="aside-mask" @click="mobileOpen = false"></div>

    <!-- 右侧主体 -->
    <div class="body">
      <header class="header">
        <div class="header-left">
          <button class="icon-btn" @click="toggleAside">
            <el-icon :size="18">
              <Expand v-if="isCollapsedNow" />
              <Fold v-else />
            </el-icon>
          </button>
          <div class="header-divider"></div>
          <el-breadcrumb separator="/" class="crumb">
            <el-breadcrumb-item>{{ roleText }}</el-breadcrumb-item>
            <el-breadcrumb-item v-if="groupName">{{ groupName }}</el-breadcrumb-item>
            <el-breadcrumb-item>{{ route.name === 'Home' ? homeTitle : route.meta.title }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <el-tooltip content="刷新当前页" placement="bottom">
            <button class="icon-btn" @click="refreshPage">
              <el-icon :size="17"><RefreshRight /></el-icon>
            </button>
          </el-tooltip>
          <el-tooltip :content="isFullscreen ? '退出全屏' : '进入全屏'" placement="bottom">
            <button class="icon-btn" @click="toggleFullscreen">
              <el-icon :size="17"><FullScreen /></el-icon>
            </button>
          </el-tooltip>

          <span class="header-divider"></span>

          <el-dropdown trigger="click" @command="handleCommand">
            <div class="user">
              <el-avatar :size="34" :src="user?.avatar || ''" class="avatar">
                {{ (user?.name || 'U').slice(0, 1) }}
              </el-avatar>
              <div class="user-meta">
                <span class="user-name">{{ user?.name || '未登录' }}</span>
                <span class="user-role">{{ roleText }}</span>
              </div>
              <el-icon :size="12" class="caret"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-if="profilePath" command="profile" :icon="User">个人资料</el-dropdown-item>
                <el-dropdown-item command="password" :icon="Lock">修改密码</el-dropdown-item>
                <el-dropdown-item command="logout" :icon="SwitchButton" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main ref="mainRef" class="main">
        <router-view v-slot="{ Component }">
          <transition name="fade-slide" mode="out-in">
            <component :is="Component" :key="route.path + '-' + refreshTick" />
          </transition>
        </router-view>
      </main>
    </div>

    <!-- 修改密码 -->
    <el-dialog v-model="pwdVisible" title="修改密码" width="440px" align-center>
      <el-alert
        title="密码修改成功后需要重新登录"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 18px"
      />
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="86px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-20 位字符" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirm">
          <el-input v-model="pwdForm.confirm" type="password" show-password placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="submitPassword">确定修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Lock, SwitchButton, User } from '@element-plus/icons-vue'
import { changePassword, logout } from '@/api/auth'
import { getUser, ROLE_TEXT } from '@/utils/auth'
import { routes } from '@/router'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const mainRef = ref(null)

/** 切换菜单后回到内容区顶部，否则会停留在上一页的滚动位置 */
watch(
  () => route.path,
  () => {
    const main = mainRef.value
    if (main && typeof main.scrollTo === 'function') {
      main.scrollTo({ top: 0 })
    } else if (main) {
      main.scrollTop = 0
    }
  }
)
const userStore = useUserStore()

const collapse = ref(false)
const mobileOpen = ref(false)
const isMobile = ref(false)
const refreshTick = ref(0)
const isFullscreen = ref(false)

const user = computed(() => userStore.state.user || getUser())
const role = computed(() => user.value?.role)
const roleText = computed(() => ROLE_TEXT[role.value] || '用户')
const roleIcon = computed(() => ({ ADMIN: 'Setting', DOCTOR: 'FirstAidKit', STUDENT: 'User' }[role.value] || 'User'))
const isCollapsedNow = computed(() => (isMobile.value ? !mobileOpen.value : collapse.value))

const homeTitle = computed(() => {
  if (role.value === 'ADMIN') return '数据看板'
  if (role.value === 'DOCTOR') return '医生工作台'
  return '我的健康'
})

const groupName = computed(() => route.meta?.group || '')

const profilePath = computed(() => (role.value === 'STUDENT' ? '/student/profile' : ''))

/** 依据角色 + meta.group 生成导航结构 */
const menus = computed(() => {
  const children = routes.find((r) => r.path === '/')?.children || []
  const visible = children.filter((item) => {
    const roles = item.meta?.roles
    return !roles || roles.includes(role.value)
  })
  const home = visible.find((item) => item.name === 'Home')

  const head = {
    kind: 'item',
    key: 'home',
    path: '/home',
    title: homeTitle.value,
    icon: home?.meta?.icon || 'HomeFilled'
  }

  const flat = []
  const groups = new Map()
  visible
    .filter((item) => item.name !== 'Home')
    .forEach((item) => {
      const node = { kind: 'item', path: '/' + item.path, title: item.meta.title, icon: item.meta.icon }
      const group = item.meta?.group
      if (!group) {
        flat.push(node)
        return
      }
      if (!groups.has(group)) {
        const groupNode = { kind: 'group', key: 'g-' + group, title: group, items: [] }
        groups.set(group, groupNode)
      }
      groups.get(group).items.push(node)
    })

  return [head, ...groups.values(), ...flat]
})

function isActive(path) {
  if (path === '/home') return route.path === '/home' || route.path === '/'
  return route.path === path || route.path.startsWith(path + '/')
}

function go(path) {
  if (route.path !== path) router.push(path)
  if (isMobile.value) mobileOpen.value = false
}

function toggleAside() {
  if (isMobile.value) {
    mobileOpen.value = !mobileOpen.value
    return
  }
  collapse.value = !collapse.value
}

function refreshPage() {
  refreshTick.value += 1
  ElMessage({ message: '页面已刷新', type: 'success', duration: 1200 })
}

async function toggleFullscreen() {
  try {
    if (!document.fullscreenElement) {
      await document.documentElement.requestFullscreen()
      isFullscreen.value = true
    } else {
      await document.exitFullscreen()
      isFullscreen.value = false
    }
  } catch (e) {
    ElMessage.warning('当前浏览器不支持全屏')
  }
}

function onResize() {
  const mobile = window.innerWidth < 992
  if (mobile !== isMobile.value) {
    isMobile.value = mobile
    mobileOpen.value = false
  }
}

/* ---------------- 修改密码 ---------------- */
const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwdFormRef = ref()
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6-20 位', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

function handleCommand(command) {
  if (command === 'profile') {
    router.push(profilePath.value)
    return
  }
  if (command === 'password') {
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdForm.confirm = ''
    pwdVisible.value = true
    return
  }
  if (command === 'logout') {
    ElMessageBox.confirm('退出后需要重新登录，确定退出吗？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消'
    })
      .then(async () => {
        try {
          await logout()
        } catch (e) {
          // 退出接口异常不阻塞本地清理
        }
        userStore.logout()
        router.push('/login')
      })
      .catch(() => {})
  }
}

async function submitPassword() {
  await pwdFormRef.value.validate()
  pwdLoading.value = true
  try {
    await changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('密码修改成功，请重新登录')
    pwdVisible.value = false
    userStore.logout()
    router.push('/login')
  } finally {
    pwdLoading.value = false
  }
}

onMounted(() => {
  onResize()
  window.addEventListener('resize', onResize)
  document.addEventListener('fullscreenchange', () => {
    isFullscreen.value = !!document.fullscreenElement
  })
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
})
</script>

<style scoped>
.layout {
  height: 100vh;
  display: flex;
  background: var(--page-bg);
  overflow: hidden;
}

/* ---------------- 侧边栏 ---------------- */
.aside {
  width: var(--aside-w);
  flex: 0 0 var(--aside-w);
  display: flex;
  flex-direction: column;
  background: radial-gradient(120% 60% at 0% 0%, #1b4677 0%, #142c4a 46%, #101f36 100%);
  color: #dbe6f4;
  transition: width 0.24s ease, flex-basis 0.24s ease, transform 0.24s ease;
  position: relative;
  z-index: 20;
}

.layout.is-collapsed .aside {
  width: var(--aside-w-collapsed);
  flex-basis: var(--aside-w-collapsed);
}

.brand {
  height: var(--header-h);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  flex: none;
}

.brand-mark {
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: linear-gradient(135deg, #4a95f2, #2f7ae5 55%, #1d5fbe);
  box-shadow: 0 6px 14px rgba(47, 122, 229, 0.36);
}

.brand-text {
  overflow: hidden;
}

.brand-name {
  font-size: 14.5px;
  font-weight: 600;
  color: #fff;
  letter-spacing: 0.4px;
  white-space: nowrap;
}

.brand-sub {
  font-size: 9.5px;
  letter-spacing: 1.4px;
  color: rgba(219, 230, 244, 0.45);
  margin-top: 2px;
}

.role-chip {
  margin: 2px 14px 10px;
  padding: 6px 10px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.07);
  border: 1px solid rgba(255, 255, 255, 0.08);
  color: #a9c4e4;
  font-size: 12px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex: none;
}

.nav-scroll {
  flex: 1;
  min-height: 0;
}

.nav {
  padding: 6px 0 14px;
}

.nav-group + .nav-group {
  margin-top: 4px;
}

.nav-group-title {
  padding: 12px 20px 6px;
  font-size: 11px;
  letter-spacing: 0.6px;
  color: rgba(169, 196, 228, 0.55);
  white-space: nowrap;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 11px;
  height: 42px;
  margin: 2px 10px;
  padding: 0 12px;
  border-radius: 9px;
  color: #bfd2e8;
  font-size: 13.5px;
  cursor: pointer;
  white-space: nowrap;
  position: relative;
  transition: background 0.18s ease, color 0.18s ease;
}

.nav-item:hover {
  background: rgba(255, 255, 255, 0.07);
  color: #fff;
}

.nav-item.active {
  background: linear-gradient(90deg, rgba(47, 122, 229, 0.95), rgba(47, 122, 229, 0.42));
  color: #fff;
  font-weight: 500;
  box-shadow: 0 6px 16px rgba(12, 36, 68, 0.35);
}

.nav-item.active::before {
  content: '';
  position: absolute;
  left: -10px;
  top: 11px;
  bottom: 11px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: #8dc2ff;
}

.layout.is-collapsed .nav-item {
  justify-content: center;
  padding: 0;
}

.layout.is-collapsed .nav-item.active::before {
  left: -10px;
}

.nav-text {
  overflow: hidden;
  text-overflow: ellipsis;
}

.aside-foot {
  flex: none;
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
  color: rgba(169, 196, 228, 0.45);
  font-size: 11px;
}

.version-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #3fbf8f;
  box-shadow: 0 0 0 4px rgba(63, 191, 143, 0.15);
}

.aside-close {
  position: absolute;
  top: 14px;
  right: 12px;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c9d9ec;
  background: rgba(255, 255, 255, 0.08);
  cursor: pointer;
}

/* ---------------- 右侧主体 ---------------- */
.body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.header {
  height: var(--header-h);
  flex: none;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  position: relative;
  z-index: 10;
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-divider {
  width: 1px;
  height: 18px;
  background: var(--line-strong);
  margin: 0 4px;
}

.icon-btn {
  width: 34px;
  height: 34px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: #5a6c84;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background 0.18s ease, color 0.18s ease;
}

.icon-btn:hover {
  background: #eef4fd;
  color: var(--brand-600);
}

.crumb {
  font-size: 13px;
}

.user {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 5px 10px 5px 6px;
  border-radius: 24px;
  cursor: pointer;
  transition: background 0.18s ease;
  outline: none;
}

.user:hover {
  background: #eef4fd;
}

.avatar {
  background: linear-gradient(135deg, #4a95f2, #2563b0);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.user-name {
  font-size: 13.5px;
  color: var(--text-1);
  font-weight: 500;
}

.user-role {
  font-size: 11px;
  color: var(--text-3);
}

.caret {
  color: var(--text-3);
}

.main {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 18px 20px 26px;
}

/* ---------------- 移动端 ---------------- */
.layout.is-mobile .aside {
  position: fixed;
  top: 0;
  bottom: 0;
  left: 0;
  transform: translateX(-100%);
  box-shadow: 8px 0 30px rgba(9, 24, 44, 0.28);
}

.layout.is-mobile .aside.aside-open {
  transform: translateX(0);
}

.aside-mask {
  position: fixed;
  inset: 0;
  background: rgba(9, 24, 44, 0.42);
  z-index: 15;
}

.layout.is-mobile .main {
  padding: 14px 12px 22px;
}

.layout.is-mobile .header {
  padding: 0 12px;
}

.layout.is-mobile .crumb {
  display: none;
}

.layout.is-mobile .user-meta {
  display: none;
}
</style>
