<script setup>
import { ref, watch } from 'vue'
import UiIcon from './UiIcon.vue'
import { loginAccount } from '../store'
import { useCarousel } from '../use-carousel'
import RegisterForm from './RegisterForm.vue'

const role = ref('student'), username = ref(''), password = ref('')
const busy = ref(false), error = ref(''), showPassword = ref(false), help = ref(false), registering = ref(false)
const scenes = [
  { name: '健康校园', title: ['让健康，', '成为校园日常。'], description: '从一次体检、一段沟通开始，照顾好每一天的自己。', label: 'HEALTHY CAMPUS · BETTER EVERY DAY', image: '/images/campus-running.jpg', position: '44% 64%', mobilePosition: '35% center', shade: .46 },
  { name: '便捷预约', title: ['体检有安排，', '健康有回音。'], description: '选择合适的时间，在线预约，让校园健康服务触手可及。', label: 'PLAN YOUR CHECKUP · CARE FOR YOURSELF', image: '/images/campus-care.webp', position: '65% center', mobilePosition: '68% center', shade: .58 },
  { name: '全程守护', title: ['每一次记录，', '都为更好的你。'], description: '连接健康问诊、个人档案与问卷评估，陪伴你的校园时光。', label: 'YOUR HEALTH · ALWAYS CONNECTED', image: '/images/autumn-wellness.webp', position: '70% center', mobilePosition: '70% center', shade: .5 }
]
const { index: scene, paused, select: selectScene, toggle: togglePlayback } = useCarousel(() => scenes.length)
watch(role, () => { error.value = '' })
async function login() {
  if (busy.value) return
  busy.value = true; error.value = ''
  try { await loginAccount(username.value.trim(), password.value, role.value) }
  catch (failure) { error.value = failure.message }
  finally { busy.value = false }
}
</script>

<template>
  <main class="login-layout" :data-scene-index="scene">
    <img v-for="(item, index) in scenes" :key="item.image" class="login-background" :class="{ active: scene === index }" :src="item.image" :style="{'--photo-position':item.position,'--photo-mobile-position':item.mobilePosition}" alt="" :fetchpriority="index === 0 ? 'high' : 'low'" />
    <div class="login-shade" :style="{opacity:scenes[scene].shade}" aria-hidden="true"></div>
    <header class="login-header">
      <a class="login-brand" href="#/login" aria-label="校园健康平台首页">
        <span class="brand-mark"><UiIcon name="pulse" :size="27" /></span>
        <span>校园健康<small>CAMPUS HEALTH</small></span>
      </a>
    </header>

    <section class="login-story" aria-label="校园健康服务介绍">
      <span class="story-eyebrow">{{ scenes[scene].label }}</span>
      <h1><span v-for="line in scenes[scene].title" :key="line">{{ line }}</span></h1>
      <p>{{ scenes[scene].description }}</p>
      <div class="login-carousel-controls">
        <div class="story-tabs" aria-label="切换服务介绍">
          <button v-for="(item, index) in scenes" :key="item.name" type="button" :class="{ active: scene === index }" :aria-pressed="scene === index" @click="selectScene(index)">
            <span class="story-index">0{{ index + 1 }}</span><span class="story-name">{{ item.name }}</span>
          </button>
        </div>
        <button class="story-playback" type="button" :aria-label="paused ? '播放登录页轮播' : '暂停登录页轮播'" @click="togglePlayback">{{ paused ? '播放轮播' : '暂停轮播' }}</button>
      </div>
    </section>

    <section class="login-side" aria-label="账号登录">
      <RegisterForm v-if="registering" @back="registering = false" />
      <form v-else class="login-form" @submit.prevent="login">
        <div class="login-card-heading"><span class="eyebrow">WELCOME BACK</span><span class="login-secure"><UiIcon name="shield" :size="14" />安心登录</span></div>
        <h2>登录健康服务平台</h2>
        <p class="login-intro">你的校园健康服务，从这里开始。</p>
        <div class="role-options" aria-label="选择登录身份">
          <button v-for="[value, label, icon] in [['student', '高校学生', 'user'], ['doctor', '医生', 'pulse'], ['admin', '管理员', 'shield']]" :key="value" type="button" :class="{ selected: role === value }" :aria-pressed="role === value" @click="role = value"><UiIcon :name="icon" :size="17" />{{ label }}</button>
        </div>
        <label class="field" for="login-username">账号</label>
        <div class="login-input"><UiIcon name="user" :size="18" /><input id="login-username" v-model="username" name="username" autocomplete="username" placeholder="请输入账号" required maxlength="64" /></div>
        <div class="password-label"><label class="field" for="login-password">密码</label><button type="button" class="link-button" :aria-expanded="help" @click="help = !help">忘记密码？</button></div>
        <div class="login-input password-input"><UiIcon name="shield" :size="18" /><input id="login-password" v-model="password" name="password" aria-label="登录密码" :type="showPassword ? 'text' : 'password'" autocomplete="current-password" placeholder="请输入登录密码" required maxlength="128" /><button class="password-visibility" type="button" :aria-label="showPassword ? '隐藏密码' : '显示密码'" :aria-pressed="showPassword" @click="showPassword = !showPassword">{{ showPassword ? '隐藏' : '显示' }}</button></div>
        <p v-if="help" class="login-help" role="status">请联系系统管理员重置密码。重置后首次登录需要修改初始密码。</p>
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
        <button class="btn btn-primary login-submit" type="submit" :disabled="busy"><span>{{ busy ? '正在登录…' : '登录平台' }}</span><UiIcon v-if="!busy" name="arrow" :size="18" /></button>
        <p class="registration-switch">还没有账号？<button class="link-button" type="button" @click="registering = true">注册学生账号</button></p>
      </form>
      <p class="login-card-footer"><UiIcon name="heart" :size="14" />一份关心，贯穿校园生活。</p>
    </section>

    <footer class="login-footer"><span>体检预约 <i></i>健康问诊 <i></i>健康档案 <i></i>问卷评估</span></footer>
  </main>
</template>
