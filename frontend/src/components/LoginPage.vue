<script setup>
// 【前端】【账号权限】登录与学生注册入口，承载登录轮播和表单提示。
import { api } from '../api.mjs'
import { loginScene } from '../login-media'
import { ref, computed, onMounted, onUnmounted } from 'vue'
import UiIcon from './UiIcon.vue'
import { loginAccount } from '../store'
import { useCarousel } from '../use-carousel'
import RegisterForm from './RegisterForm.vue'

// 【前端】功能模块 · 系统登录页面与公共布局开发
const username = ref(''), password = ref('')
const busy = ref(false), error = ref(''), showPassword = ref(false), help = ref(false), registering = ref(false)
// 登录页海报独立于学生工作台。停用全部海报或加载失败时仍可直接登录。
const fallback = { id: 'default', label: '', title: '校园健康', secondLine: '服务平台', subtitle: '', shade: .46, lineLength: 7 }
const scenes = ref([fallback])
async function loadPosters() {
  try {
    const { banners } = await api('/login-banners', { timeout: 5000 })
    scenes.value = banners.length ? banners.map(loginScene) : [fallback]
  } catch {
    scenes.value = [fallback]
  }
}
onMounted(loadPosters)
const motionPreference = window.matchMedia('(prefers-reduced-motion: reduce)')
const reducedMotion = ref(motionPreference.matches)
const updateMotion = event => { reducedMotion.value = event.matches }
onMounted(() => motionPreference.addEventListener('change', updateMotion))
onUnmounted(() => motionPreference.removeEventListener('change', updateMotion))
const { index: scene } = useCarousel(() => scenes.value.length, { enabled: () => !reducedMotion.value })
const current = computed(() => scenes.value[scene.value] || fallback)
// 保留上一张做淡出，预载下一张，避免首次进入就下载全部海报。
const visibleSlides = computed(() => {
  const count = scenes.value.length
  const indices = new Set([scene.value, (scene.value + 1) % count, (scene.value + count - 1) % count])
  return scenes.value.filter((item, index) => item.src && indices.has(index))
})
// 【前端】【登录】提交账号和密码，成功后根据服务端返回的角色进入对应工作台。
async function login() {
  if (busy.value) return
  busy.value = true; error.value = ''
  try { await loginAccount(username.value.trim(), password.value) }
  catch (failure) { error.value = failure.message }
  finally { busy.value = false }
}
</script>

<template>
  <main class="login-layout" :data-scene-index="scene" :data-reduced-motion="reducedMotion">
    <img v-for="item in visibleSlides" :key="item.id" class="login-background"
      :class="{ active: current.id === item.id }" :src="item.src"
      :style="{'--photo-position':item.position,'--photo-mobile-position':item.mobilePosition}"
      alt="" :fetchpriority="current.id === item.id ? 'high' : 'low'" @error="item.src = ''" />
    <div class="login-shade" :style="{opacity:current.shade}" aria-hidden="true"></div>
    <header class="login-header">
      <a class="login-brand" href="#/login" aria-label="校园健康平台首页">
        <span class="brand-mark"><UiIcon name="pulse" :size="27" /></span>
        <span>校园健康<small>校园健康服务平台</small></span>
      </a>
    </header>

    <section class="login-story" aria-label="校园健康服务介绍">
      <span class="story-eyebrow">{{ current.label }}</span>
      <h1 :style="{ '--line-length': current.lineLength }"><span>{{ current.title }}</span><span v-if="current.secondLine">{{ current.secondLine }}</span></h1>
      <p v-if="current.subtitle">{{ current.subtitle }}</p>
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
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
        <button class="btn btn-primary login-submit" type="submit" :disabled="busy"><span>{{ busy ? '正在登录…' : '登录平台' }}</span><UiIcon v-if="!busy" name="arrow" :size="18" /></button>
        <p class="registration-switch">还没有账号？<button class="link-button" type="button" @click="registering = true">学生注册</button></p>
      </form>
    </section>

  </main>
</template>

<style scoped>
.login-story { container-type: inline-size; min-width: 0; overflow-wrap: anywhere; }
.login-story h1 span { font-size: min(1em, calc(96cqw / var(--line-length) - 1px)); }
@media (max-width: 760px) {
  /* 切换一行、两行标题时保持下方表单位置不变。 */
  .story-eyebrow { line-height: 1.5; min-height: 1.5em; }
  .login-story h1 { display: flex; flex-direction: column; justify-content: center; min-height: 2.8em; }
}
</style>
