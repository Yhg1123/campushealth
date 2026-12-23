<script setup>
// 【前端】【账号权限】提供账号安全入口与修改密码表单。
import {ref,reactive} from 'vue'
import RecordDrawer from './RecordDrawer.vue'
import UiIcon from './UiIcon.vue'
import {currentUser,roleNames,changePassword} from '../store'
const emit=defineEmits(['close'])
const values=reactive({currentPassword:'',newPassword:'',confirmation:''}),visible=ref(false),busy=ref(false),error=ref('')
// 【前端】【修改密码】校验新密码和确认密码，更新后重新登录。
async function submit(){if(busy.value)return;error.value='';if(values.newPassword!==values.confirmation){error.value='两次输入的新密码不一致。';return}busy.value=true;try{await changePassword({currentPassword:values.currentPassword,newPassword:values.newPassword});emit('close')}catch(e){error.value=e.message}finally{busy.value=false}}
</script>
<template><RecordDrawer title="修改登录密码" @close="!busy&&$emit('close')"><div class="security-account"><span class="soft-icon blue"><UiIcon name="key"/></span><div><strong>{{currentUser?.name}}</strong><p>{{roleNames[currentUser?.role]}} · {{currentUser?.username}}</p></div></div><form id="account-password-form" class="security-form" @submit.prevent="submit"><label class="field">当前密码<input v-model="values.currentPassword" type="password" autocomplete="current-password" required maxlength="128" placeholder="输入当前登录密码"/></label><label class="field">新密码<div class="security-password"><input v-model="values.newPassword" :type="visible?'text':'password'" autocomplete="new-password" required minlength="10" maxlength="72" placeholder="至少10位，包含字母和数字"/><button type="button" class="link-button" @click="visible=!visible">{{visible?'隐藏':'显示'}}</button></div></label><label class="field">再次输入新密码<input v-model="values.confirmation" :type="visible?'text':'password'" autocomplete="new-password" required minlength="10" maxlength="72" placeholder="再次输入以确认"/></label><p class="front-note">修改成功后，使用新密码重新登录。</p><p v-if="error" class="form-error" role="alert">{{error}}</p></form><template #actions><button class="btn" :disabled="busy" @click="$emit('close')">取消</button><button class="btn btn-primary" type="submit" form="account-password-form" :disabled="busy">{{busy?'正在保存…':'修改并重新登录'}}</button></template></RecordDrawer></template>
