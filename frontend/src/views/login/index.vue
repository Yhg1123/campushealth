<template>
  <div class="login-page">
    <div class="login-left">
      <div class="brand">
        <el-icon :size="34"><FirstAidKit /></el-icon>
        <span>高校学生健康管理系统</span>
      </div>
      <h1>让每一位同学的健康<br />都被看见、被守护</h1>
      <p class="sub">健康档案 · 体检预约 · 在线问诊 · 健康评级 · 病情预测 · 问卷调查</p>
      <div class="feature-list">
        <div class="feature-item">
          <el-icon :size="20"><DataAnalysis /></el-icon>
          <div>
            <div class="feature-title">健康数据实时监测</div>
            <div class="feature-desc">体检数据自动汇总，BMI、血压、血糖一目了然</div>
          </div>
        </div>
        <div class="feature-item">
          <el-icon :size="20"><ChatDotRound /></el-icon>
          <div>
            <div class="feature-title">在线问诊与病历留痕</div>
            <div class="feature-desc">学生描述症状，医生接诊回复，全过程可追溯</div>
          </div>
        </div>
        <div class="feature-item">
          <el-icon :size="20"><TrendCharts /></el-icon>
          <div>
            <div class="feature-title">智能评级与预警</div>
            <div class="feature-desc">五项指标量化评分，高风险学生自动预警</div>
          </div>
        </div>
      </div>
      <div class="footer-note">© 2026 高校学生健康管理系统 · 毕业设计作品</div>
    </div>

    <div class="login-right">
      <div class="login-card">
        <h2>欢迎登录</h2>
        <p class="login-tip">请选择身份后使用账号密码登录</p>

        <el-radio-group v-model="form.role" class="role-group">
          <el-radio-button value="ADMIN">管理员</el-radio-button>
          <el-radio-button value="STUDENT">高校学生</el-radio-button>
          <el-radio-button value="DOCTOR">医生</el-radio-button>
        </el-radio-group>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="submit">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入账号 / 学号" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              show-password
            />
          </el-form-item>
          <el-button type="primary" class="login-btn" :loading="loading" @click="submit">
            登 录
          </el-button>
        </el-form>

        <div class="demo-accounts">
          <span>演示账号：</span>
          <el-tag
            v-for="item in demos"
            :key="item.username"
            class="demo-tag"
            effect="plain"
            @click="fill(item)"
          >
            {{ item.label }} {{ item.username }}
          </el-tag>
          <div class="demo-pwd">统一初始密码：123456</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import { login } from '@/api/auth'
import { setToken } from '@/utils/auth'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const formRef = ref()
const loading = ref(false)
const form = reactive({ role: 'ADMIN', username: 'admin', password: '123456' })

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const demos = [
  { label: '管理员', username: 'admin', role: 'ADMIN' },
  { label: '学生', username: '2021001', role: 'STUDENT' },
  { label: '医生', username: 'doctor01', role: 'DOCTOR' }
]

function fill(item) {
  form.role = item.role
  form.username = item.username
  form.password = '123456'
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    const res = await login({ ...form })
    setToken(res.data.token)
    userStore.setUser({
      id: res.data.id,
      username: res.data.username,
      name: res.data.name,
      role: res.data.role,
      avatar: res.data.avatar
    })
    ElMessage.success('登录成功')
    // 登录失效跳转时带过来的回跳地址，登录成功后回到原页面
    const redirect = route.query.redirect
    const target = typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/home'
    router.push(target)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  display: flex;
  min-height: 100vh;
  background: #f4f7fb;
}

.login-left {
  flex: 1.15;
  background: linear-gradient(150deg, #16324f 0%, #1d4e89 55%, #2f7fd1 100%);
  color: #fff;
  padding: 56px 64px;
  display: flex;
  flex-direction: column;
  position: relative;
  overflow: hidden;
}

.login-left::after {
  content: '';
  position: absolute;
  width: 520px;
  height: 520px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.06);
  right: -180px;
  bottom: -200px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 1px;
}

.login-left h1 {
  font-size: 34px;
  line-height: 1.45;
  margin: 46px 0 14px;
  font-weight: 700;
}

.sub {
  color: rgba(255, 255, 255, 0.75);
  font-size: 14px;
  letter-spacing: 0.5px;
}

.feature-list {
  margin-top: 48px;
  display: flex;
  flex-direction: column;
  gap: 22px;
  max-width: 460px;
}

.feature-item {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 12px;
  padding: 14px 16px;
  backdrop-filter: blur(4px);
}

.feature-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 4px;
}

.feature-desc {
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.72);
  line-height: 1.6;
}

.footer-note {
  margin-top: auto;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.5);
}

.login-right {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.login-card {
  width: 400px;
  background: #fff;
  border-radius: 16px;
  padding: 38px 36px 30px;
  box-shadow: 0 18px 50px rgba(22, 50, 79, 0.12);
}

.login-card h2 {
  margin: 0;
  font-size: 24px;
  color: #16324f;
}

.login-tip {
  color: #909399;
  font-size: 13px;
  margin: 8px 0 24px;
}

.role-group {
  width: 100%;
  margin-bottom: 22px;
}

.role-group :deep(.el-radio-button) {
  flex: 1;
}

.role-group :deep(.el-radio-button__inner) {
  width: 100%;
}

.login-btn {
  width: 100%;
  margin-top: 6px;
  height: 44px;
  font-size: 16px;
  letter-spacing: 4px;
}

.demo-accounts {
  margin-top: 22px;
  font-size: 12.5px;
  color: #909399;
  line-height: 1.9;
}

.demo-tag {
  margin-right: 6px;
  cursor: pointer;
}

.demo-pwd {
  margin-top: 4px;
  color: #b0b3b8;
}

@media (max-width: 1100px) {
  .login-left {
    display: none;
  }
}
</style>
