<script setup>
import { loginLock, waitSeconds } from '../account-security.mjs'
import { computed, ref, onMounted, onUnmounted } from 'vue'
import UiIcon from './UiIcon.vue'
import { loginAccount } from '../store'
import { useCarousel } from '../use-carousel'
import RegisterForm from './RegisterForm.vue'

const username = ref(''), password = ref('')
const busy = ref(false), error = ref(''), showPassword = ref(false), help = ref(false), registering = ref(false)
const scenes = [
  { name: '健康校园', title: ['让健康，', '成为校园日常。'], description: '从一次体检、一段沟通开始，照顾好每一天的自己。', label: '校园健康服务', image: '/images/campus-running.jpg', position: '44% 64%', mobilePosition: '35% center', shade: .46 },
  { name: '便捷预约', title: ['体检有安排，', '健康有回音。'], description: '选择合适的时间，在线预约，让校园健康服务触手可及。', label: '在线预约体检', image: '/images/campus-care.webp', position: '65% center', mobilePosition: '68% center', shade: .58 },
  { name: '全程守护', title: ['每一次记录，', '都为更好的你。'], description: '连接健康问诊、个人档案与问卷评估，陪伴你的校园时光。', label: '记录健康变化', image: '/images/autumn-wellness.webp', position: '70% center', mobilePosition: '70% center', shade: .5 }
]
const motionPreference = window.matchMedia('(prefers-reduced-motion: reduce)')
const reducedMotion = ref(motionPreference.matches)
const updateMotion = event => { reducedMotion.value = event.matches }
onMounted(() => motionPreference.addEventListener('change', updateMotion))
onUnmounted(() => motionPreference.removeEventListener('change', updateMotion))
const { index: scene } = useCarousel(() => scenes.length, { enabled: () => !reducedMotion.value })
const lock = ref(null), clock = ref(Date.now())
const remaining = computed(() => waitSeconds(lock.value, username.value, clock.value))
let timer
onUnmounted(() => clearInterval(timer))
async function login() {
  if (busy.value || remaining.value) return
  const account = username.value.trim()
  busy.value = true
  error.value = ''
  try { await loginAccount(account, password.value) }
  catch (failure) {
    const limit = loginLock(account, failure)
    if (!limit) { error.value = failure.message; return }
    lock.value = limit
    clock.value = Date.now()
    clearInterval(timer)
    timer = setInterval(() => {
      clock.value = Date.now()
      if (clock.value >= limit.until) clearInterval(timer)
    }, 1000)
  } finally { busy.value = false }
}
</script>

<template>
  <main class="login-layout" :data-scene-index="scene" :data-reduced-motion="reducedMotion">
    <img v-for="(item, index) in scenes" :key="item.image" class="login-background" :class="{ active: scene === index }" :src="item.image" :style="{'--photo-position':item.position,'--photo-mobile-position':item.mobilePosition}" alt="" :fetchpriority="index === 0 ? 'high' : 'low'" />
    <div class="login-shade" :style="{opacity:scenes[scene].shade}" aria-hidden="true"></div>
    <header class="login-header">
      <a class="login-brand" href="#/login" aria-label="校园健康平台首页">
        <span class="brand-mark"><UiIcon name="pulse" :size="27" /></span>
        <span>校园健康<small>校园健康服务平台</small></span>
      </a>
    </header>

    <section class="login-story" aria-label="校园健康服务介绍">
      <span class="story-eyebrow">{{ scenes[scene].label }}</span>
      <h1><span v-for="line in scenes[scene].title" :key="line">{{ line }}</span></h1>
      <p>{{ scenes[scene].description }}</p>
    </section>

    <section class="login-side" aria-label="账号登录">
      <RegisterForm v-if="registering" @back="registering = false" />
      <form v-else class="login-form" @submit.prevent="login" @input="error=''">
        <h2>欢迎登录</h2>
        <label class="field" for="login-username">账号</label>
        <div class="login-input"><UiIcon name="user" :size="18" /><input id="login-username" v-model="username" name="username" autocomplete="username" placeholder="请输入账号" required maxlength="64" /></div>
        <div class="password-label"><label class="field" for="login-password">密码</label><button type="button" class="link-button" :aria-expanded="help" @click="help = !help">忘记密码？</button></div>
        <div class="login-input password-input"><UiIcon name="shield" :size="18" /><input id="login-password" v-model="password" name="password" aria-label="登录密码" :type="showPassword ? 'text' : 'password'" autocomplete="current-password" placeholder="请输入登录密码" required maxlength="128" /><button class="password-visibility" type="button" :aria-label="showPassword ? '隐藏密码' : '显示密码'" :aria-pressed="showPassword" @click="showPassword = !showPassword">{{ showPassword ? '隐藏' : '显示' }}</button></div>
        <p v-if="help" class="login-help" role="status">请联系系统管理员重置密码。重置后首次登录需要修改初始密码。</p>
        <p v-if="remaining" class="form-error" role="status">此账号登录尝试过多，请稍后再试。</p>
        <p v-else-if="error" class="form-error" role="alert">{{ error }}</p>
        <button class="btn btn-primary login-submit" type="submit" :disabled="busy || remaining > 0"><span>{{ remaining ? remaining+' 秒后可重试' : busy ? '正在登录…' : '登录平台' }}</span><UiIcon v-if="!busy && !remaining" name="arrow" :size="18" /></button>
        <p class="registration-switch">还没有账号？<button class="link-button" type="button" @click="registering = true">注册账号</button></p>
      </form>
    </section>

  </main>
</template>
