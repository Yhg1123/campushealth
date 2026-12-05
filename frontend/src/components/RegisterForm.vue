<script setup>
import {reactive,ref,onMounted,watch} from 'vue'
import UiIcon from './UiIcon.vue'
import {registerAccount} from '../store'
import {api} from '../api.mjs'
defineEmits(['back'])
const values=reactive({role:'student',name:'',phone:'',department:'',hospitalId:'',username:'',password:'',confirmPassword:''})
const busy=ref(false),error=ref(''),pending=ref(null),departments=ref([])
onMounted(async()=>{try{departments.value=(await api('/auth/registration-options')).departments;values.hospitalId=departments.value[0]?.id||''}catch(e){error.value=e.message}})
watch(()=>values.role,()=>{error.value='';values.department=''})
async function submit(){
 if(busy.value)return;error.value='';if(values.password!==values.confirmPassword){error.value='两次输入的密码不一致。';return}
 busy.value=true
 try{const department=values.role==='doctor'?departments.value.find(d=>d.id===values.hospitalId)?.name:values.department||'未填写';const result=await registerAccount({...values,department});if(result.pendingApproval)pending.value=result}
 catch(e){error.value=e.message}finally{busy.value=false}
}
</script>
<template>
 <section v-if="pending" class="login-form registration-pending" aria-label="注册申请已提交"><span class="soft-icon blue"><UiIcon name="check" :size="26"/></span><h2>申请已提交</h2><p>{{pending.message}}</p><div class="registration-summary"><span>申请账号</span><strong>{{pending.username}}</strong><span>申请身份</span><strong>{{pending.role==='doctor'?'医生':'管理员'}}</strong></div><button class="btn btn-primary" @click="$emit('back')">返回登录</button></section>
 <form v-else class="login-form register-form" @submit.prevent="submit" @input="error=''">
  <div class="login-card-heading"><span class="eyebrow">CREATE ACCOUNT</span><button class="link-button" type="button" @click="$emit('back')">返回登录</button></div><h2>创建账号</h2>
  <div class="register-fields"><label class="field wide">注册身份<select v-model="values.role" aria-label="注册身份"><option value="student">学生</option><option value="doctor">医生</option><option value="admin">管理员</option></select></label>
   <label class="field">姓名<input v-model="values.name" name="name" autocomplete="name" placeholder="请输入姓名" required maxlength="80"/></label>
   <label class="field">联系电话<input v-model="values.phone" name="phone" type="tel" inputmode="tel" autocomplete="tel" placeholder="用于接收预约与服务通知" required minlength="7" maxlength="20" pattern="[0-9+* -]{7,20}"/></label>
   <label v-if="values.role==='student'" class="field">班级<input v-model="values.department" name="department" placeholder="请输入所在班级" required maxlength="160"/></label>
   <label v-else-if="values.role==='doctor'" class="field">所属科室<select v-model="values.hospitalId" aria-label="所属科室" required><option value="" disabled>请选择科室</option><option v-for="d in departments" :key="d.id" :value="d.id">{{d.name}}</option></select></label>
   <label v-else class="field">所属单位<input v-model="values.department" placeholder="选填" maxlength="160"/></label>
   <label class="field wide">注册账号<input v-model="values.username" name="username" autocomplete="username" placeholder="4–64位字母、数字或 . _ @ -" required minlength="4" maxlength="64"/></label>
   <label class="field">设置密码<input v-model="values.password" name="password" type="password" autocomplete="new-password" placeholder="请输入密码" required minlength="10" maxlength="72"/></label>
   <label class="field">确认密码<input v-model="values.confirmPassword" name="confirmPassword" type="password" autocomplete="new-password" placeholder="请再次输入密码" required minlength="10" maxlength="72"/></label>
  </div>
  <p class="register-password-note">联系电话仅用于校园健康服务联系。{{values.role==='student'?'注册后直接进入学生工作台。':'申请通过管理员审核后，即可登录对应工作台。'}}密码至少10位，包含字母和数字。</p>
  <p v-if="error" class="form-error" role="alert">{{error}}</p><button class="btn btn-primary login-submit" type="submit" :disabled="busy">{{busy?'正在提交…':values.role==='student'?'注册并登录':'提交注册申请'}}<UiIcon v-if="!busy" name="arrow" :size="18"/></button>
  <p class="registration-switch">已有账号？<button class="link-button" type="button" @click="$emit('back')">去登录</button></p>
 </form>
</template>
