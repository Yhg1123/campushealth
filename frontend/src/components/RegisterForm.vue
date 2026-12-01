<script setup>
import { reactive, ref } from 'vue'
import UiIcon from './UiIcon.vue'
import { registerAccount } from '../store'

defineEmits(['back'])
const values = reactive({ name: '', department: '', username: '', password: '', confirmPassword: '' })
const busy = ref(false), error = ref('')
async function submit() {
  if (busy.value) return
  error.value = ''
  if (values.password !== values.confirmPassword) { error.value = '两次输入的密码不一致。'; return }
  busy.value = true
  try { await registerAccount({ ...values }) }
  catch (failure) { error.value = failure.message }
  finally { busy.value = false }
}
</script>

<template>
  <form class="login-form register-form" @submit.prevent="submit" @input="error = ''">
    <div class="login-card-heading"><span class="eyebrow">JOIN CAMPUS HEALTH</span><button class="link-button" type="button" @click="$emit('back')">返回登录</button></div>
    <h2>创建学生账号</h2>
    <p class="login-intro">注册后，即可使用校园健康服务。</p>
    <div class="register-fields">
      <label class="field">姓名<input v-model="values.name" name="name" autocomplete="name" placeholder="请输入姓名" required maxlength="80" /></label>
      <label class="field">班级<input v-model="values.department" name="department" placeholder="请输入所在班级" required maxlength="160" /></label>
      <label class="field wide">注册账号<input v-model="values.username" name="username" autocomplete="username" placeholder="4–64位字母、数字或 . _ @ -" required minlength="4" maxlength="64" /></label>
      <label class="field">设置密码<input v-model="values.password" name="password" type="password" autocomplete="new-password" placeholder="请输入密码" required minlength="10" maxlength="72" /></label>
      <label class="field">确认密码<input v-model="values.confirmPassword" name="confirmPassword" type="password" autocomplete="new-password" placeholder="请再次输入密码" required minlength="10" maxlength="72" /></label>
    </div>
    <p class="register-password-note">密码需为 10–72 位，并同时包含字母和数字。</p>
    <p v-if="error" class="form-error" role="alert">{{ error }}</p>
    <button class="btn btn-primary login-submit" type="submit" :disabled="busy">{{ busy ? '正在注册…' : '注册并登录' }}<UiIcon v-if="!busy" name="arrow" :size="18" /></button>
    <p class="registration-switch">已有账号？<button class="link-button" type="button" @click="$emit('back')">去登录</button></p>
  </form>
</template>
