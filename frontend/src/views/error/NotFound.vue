<template>
  <div class="not-found">
    <div class="nf-card">
      <div class="nf-code">404</div>
      <h2 class="nf-title">页面走丢了</h2>
      <p class="nf-desc">
        你访问的地址 <code>{{ route.fullPath }}</code> 不存在，可能是链接过期或地址输入有误。
      </p>
      <div class="nf-actions">
        <el-button type="primary" :icon="HomeFilled" @click="goHome">回到工作台</el-button>
        <el-button :icon="Back" @click="goBack">返回上一页</el-button>
      </div>
      <div class="nf-tips">如果你是登录后直接粘贴地址进入，请确认菜单中是否有对应功能。</div>
    </div>
  </div>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'
import { Back, HomeFilled } from '@element-plus/icons-vue'
import { getUser } from '@/utils/auth'

const route = useRoute()
const router = useRouter()

function goHome() {
  const role = getUser()?.role
  router.push(role ? '/home' : '/login')
}

function goBack() {
  if (window.history.length > 1) router.back()
  else goHome()
}
</script>

<style scoped>
.not-found {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: var(--page-bg, #f4f7fb);
}

.nf-card {
  max-width: 520px;
  width: 100%;
  padding: 40px 36px;
  border-radius: var(--radius-lg, 18px);
  background: #fff;
  box-shadow: var(--shadow-lg, 0 18px 46px rgba(15, 40, 70, 0.12));
  text-align: center;
}

.nf-code {
  font-size: 56px;
  font-weight: 700;
  letter-spacing: 2px;
  line-height: 1;
  background: linear-gradient(120deg, #1d4e89, #3f9bf0);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.nf-title {
  margin: 14px 0 0;
  font-size: 19px;
  font-weight: 600;
  color: var(--text-1, #1c2b3a);
}

.nf-desc {
  margin: 10px 0 0;
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--text-2, #5a6b7d);
  word-break: break-all;
}

.nf-desc code {
  padding: 1px 6px;
  border-radius: 5px;
  background: #f1f5fa;
  color: #1d4e89;
}

.nf-actions {
  margin-top: 22px;
  display: flex;
  gap: 10px;
  justify-content: center;
}

.nf-tips {
  margin-top: 18px;
  font-size: 12.5px;
  color: var(--text-3, #8a99a8);
}
</style>
