<script setup>
import { ref, watch } from 'vue'
import UiIcon from './UiIcon.vue'
import { loginAccount } from '../store'

const role = ref('student'), username = ref('DEMO-S001'), password = ref('Campus@2026')
const busy = ref(false), error = ref(''), showPassword = ref(false), scene = ref(0), help = ref(false)
const accounts = { student: 'DEMO-S001', doctor: 'DEMO-D001', admin: 'DEMO-A001' }
const scenes = [
  { name: '健康校园', title: ['让健康，', '成为校园日常。'], description: '从一次体检、一段沟通开始，照顾好每一天的自己。', label: 'HEALTHY CAMPUS · BETTER EVERY DAY' },
  { name: '便捷预约', title: ['体检有安排，', '健康有回音。'], description: '选择合适的时间，在线预约，让校园健康服务触手可及。', label: 'PLAN YOUR CHECKUP · CARE FOR YOURSELF' },
  { name: '全程守护', title: ['每一次记录，', '都为更好的你。'], description: '连接健康问诊、个人档案与问卷评估，陪伴你的校园时光。', label: 'YOUR HEALTH · ALWAYS CONNECTED' }
]
watch(role, value => { username.value = accounts[value]; password.value = 'Campus@2026'; error.value = '' })
async function login() {
  if (busy.value) return
  busy.value = true; error.value = ''
  try { await loginAccount(username.value.trim(), password.value, role.value) }
  catch (failure) { error.value = failure.message }
  finally { busy.value = false }
}
</script>

<template>
  <main class="login-layout">
    <img class="login-background" src="/images/campus-running.jpg" alt="" fetchpriority="high" />
    <div class="login-shade" aria-hidden="true"></div>
    <header class="login-header">
      <a class="login-brand" href="#/login" aria-label="校园健康平台首页">
        <span class="brand-mark"><UiIcon name="pulse" :size="27" /></span>
        <span>校园健康<small>CAMPUS HEALTH</small></span>
      </a>
      <span class="login-school">西安欧亚学院 · 信息工程学院</span>
    </header>

    <section class="login-story" aria-label="校园健康服务介绍">
      <span class="story-eyebrow">{{ scenes[scene].label }}</span>
      <h1><span v-for="line in scenes[scene].title" :key="line">{{ line }}</span></h1>
      <p>{{ scenes[scene].description }}</p>
      <div class="story-tabs" aria-label="切换服务介绍">
        <button v-for="(item, index) in scenes" :key="item.name" type="button" :class="{ active: scene === index }" :aria-pressed="scene === index" @click="scene = index">
          <span class="story-index">0{{ index + 1 }}</span>{{ item.name }}
        </button>
      </div>
    </section>

    <section class="login-side" aria-label="账号登录">
      <form class="login-form" @submit.prevent="login">
        <div class="login-card-heading"><span class="eyebrow">WELCOME BACK</span><span class="login-secure"><UiIcon name="shield" :size="14" />安心登录</span></div>
        <h2>登录健康服务平台</h2>
        <p class="login-intro">你的校园健康服务，从这里开始。</p>
        <div class="role-options" aria-label="选择登录身份">
          <button v-for="[value, label, icon] in [['student', '高校学生', 'user'], ['doctor', '医生', 'pulse'], ['admin', '管理员', 'shield']]" :key="value" type="button" :class="{ selected: role === value }" :aria-pressed="role === value" @click="role = value"><UiIcon :name="icon" :size="17" />{{ label }}</button>
        </div>
        <label class="field" for="login-username">账号</label>
        <div class="login-input"><UiIcon name="user" :size="18" /><input id="login-username" v-model="username" name="username" autocomplete="username" placeholder="请输入学号或工号" required maxlength="64" /></div>
        <div class="password-label"><label class="field" for="login-password">密码</label><button type="button" class="link-button" :aria-expanded="help" @click="help = !help">忘记密码？</button></div>
        <div class="login-input password-input"><UiIcon name="shield" :size="18" /><input id="login-password" v-model="password" name="password" aria-label="登录密码" :type="showPassword ? 'text' : 'password'" autocomplete="current-password" placeholder="请输入登录密码" required maxlength="128" /><button class="password-visibility" type="button" :aria-label="showPassword ? '隐藏密码' : '显示密码'" :aria-pressed="showPassword" @click="showPassword = !showPassword">{{ showPassword ? '隐藏' : '显示' }}</button></div>
        <p v-if="help" class="login-help" role="status">请联系系统管理员重置密码。重置后首次登录需要修改初始密码。</p>
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
        <button class="btn btn-primary login-submit" type="submit" :disabled="busy"><span>{{ busy ? '正在登录…' : '登录平台' }}</span><UiIcon v-if="!busy" name="arrow" :size="18" /></button>
        <div class="demo-credentials"><UiIcon name="info" :size="16" /><div><strong>课程测试账号已填写</strong><p>{{ accounts[role] }} <span>初始密码：Campus@2026</span></p></div></div>
        <p class="login-data-note">初始资料使用六位组员信息，健康记录均为课程测试数据。</p>
      </form>
      <p class="login-card-footer"><UiIcon name="heart" :size="14" />一份关心，贯穿校园生活。</p>
    </section>

    <footer class="login-footer"><span>高校学生健康管理系统 · 第七组课程项目</span><span>体检预约 <i></i>健康问诊 <i></i>健康档案 <i></i>问卷评估</span></footer>
  </main>
</template>
