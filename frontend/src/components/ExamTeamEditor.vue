<script setup>
// 【前端】【体检分工】为体检排班指定组长、参与医生和每人负责的检查项目。
import {computed,watch} from 'vue'
import {state,userName,hospitalName} from '../store'

const props=defineProps({form:Object,disabled:Boolean})
const team=defineModel()
const locked=computed(()=>props.disabled||!!props.form.id&&state.appointments.some(a=>a.scheduleId===props.form.id))
const doctors=computed(()=>state.users.filter(u=>u.enabled&&u.role==='医生'))
const items=computed(()=>state.examItems||[])
const categories=computed(()=>[...new Set(items.value.map(i=>i.group))])
const member=doctorId=>({doctorId,items:[]})
const templates=computed(()=>{
  const options=new Map()
  for(const s of state.schedules){
    if(s.team&&s.hospitalId===props.form.hospitalId&&s.typeId===props.form.typeId&&s.id!==props.form.id&&
       s.team.members.every(m=>doctors.value.some(d=>d.id===m.doctorId)))options.set(s.team.name,s)
  }
  return [...options.values()]
})
// 【前端】 【体检分工】从排班表单创建分组，再指定组长和各分项人员。
function createGroup(){
  if(!team.value)team.value={name:'',members:[member(props.form.doctorId),member('')]}
}
function reuse(event){
  const s=templates.value.find(s=>s.id===event.target.value)
  if(!s)return
  props.form.doctorId=s.doctorId
  team.value={name:s.team.name,members:s.team.members.map(m=>({doctorId:m.doctorId,items:[...m.items]}))}
  event.target.value=''
}
watch(()=>props.form.doctorId,(doctor,previous)=>{
  if(!team.value||locked.value||team.value.members.some(m=>m.doctorId===doctor&&doctor))return
  const lead=previous?team.value.members.find(m=>m.doctorId===previous):team.value.members[0]
  if(lead)lead.doctorId=doctor
})
function owner(key){return team.value.members.find(m=>m.items.includes(key))}
function toggle(row,key){
  const keys=['systolic','diastolic'].includes(key)?['systolic','diastolic']:[key]
  row.items=row.items.includes(key)?row.items.filter(k=>!keys.includes(k)):[...row.items,...keys]
}
</script>

<template>
  <fieldset class="team-editor" :disabled="locked">
    <legend>预约方式</legend>
    <div class="modes">
      <button type="button" :aria-pressed="!team" @click="team=null">按负责医生</button>
      <button type="button" :aria-pressed="!!team" @click="createGroup">按体检组</button>
    </div>
    <template v-if="team">
      <p>负责医生担任组长，核验到场并审核报告。每人至少选一项，血压两项一起分配。所有已选项目都需要提交。</p>
      <div class="line">
        <label>体检组名称<input v-model.trim="team.name" required maxlength="60" placeholder="例如 入学体检一组"/></label>
        <label v-if="templates.length">沿用同类排班<select @change="reuse">
          <option value="">选择已有分工</option>
          <option v-for="s in templates" :key="s.id" :value="s.id">{{s.team.name}} · {{s.date}}</option>
        </select></label>
      </div>
      <article v-for="(m,index) in team.members" :key="index">
        <div class="line">
          <strong v-if="!form.doctorId&&index===0">组长 · 请在上方选择负责医生</strong>
          <strong v-else-if="m.doctorId&&m.doctorId===form.doctorId">组长 · {{userName(m.doctorId)}}</strong>
          <select v-else v-model="m.doctorId" aria-label="组员医生" required>
            <option value="" disabled>选择组员医生</option>
            <option v-for="d in doctors" :key="d.id" :value="d.id"
              :disabled="team.members.some(other=>other!==m&&other.doctorId===d.id)">
              {{d.name}} · {{hospitalName(d.hospitalId)}}
            </option>
          </select>
          <span>已选 {{m.items.length}} 项</span>
          <button type="button" v-if="team.members.length>2&&m.doctorId!==form.doctorId" class="link-button" @click="team.members.splice(index,1)">移除</button>
        </div>
        <div v-for="group in categories" :key="group" class="choices">
          <span>{{group}}</span>
          <div>
            <button type="button" v-for="item in items.filter(i=>i.group===group)" :key="item.key"
              :disabled="!!owner(item.key)&&owner(item.key)!==m" :aria-pressed="m.items.includes(item.key)"
              @click="toggle(m,item.key)">{{item.label}}</button>
          </div>
        </div>
      </article>
      <p v-if="doctors.length<2">至少需要两位已启用的医生，请先到“医生管理”添加医生。</p>
      <button v-if="!locked" type="button" class="btn btn-soft btn-small" :disabled="team.members.length>=Math.min(doctors.length,items.length)" @click="team.members.push(member(''))">＋ 添加组员</button>
    </template>
    <p v-if="locked">已有预约，分工已锁定。</p>
  </fieldset>
</template>

<style scoped>
.team-editor{grid-column:1/-1;border:0;padding:0;margin:0;min-width:0;font-size:14px}
legend{padding:0 0 8px}
.modes,.line,.choices,.choices div{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.modes button,.choices button{padding:7px 12px;background:white;border:1px solid #d9e3f1;border-radius:7px;color:#465d7d;font:inherit;cursor:pointer}
.modes button[aria-pressed=true],.choices button[aria-pressed=true]{background:#eaf2ff;border-color:#3571ee;color:#164fc5;font-weight:600}
.choices button:disabled[aria-pressed=false]{opacity:.45;cursor:default}
.team-editor p{margin:9px 0;color:#62738b;line-height:1.6}
.line label,.line select,.choices div{flex:1;min-width:0}
.line input,.line select{box-sizing:border-box;display:block;width:100%;margin-top:4px;border:1px solid #d9e3f1;padding:8px;border-radius:7px;background:white;font:inherit;color:#233955}
article{margin:12px 0;padding:14px;border:1px solid #d9e3f1;border-radius:10px}
.line span,.choices span{font-size:13px;color:#526681}
.choices{margin-top:10px}
.choices span{width:78px}
.choices button{font-size:13px;padding:5px 9px}
@media(max-width:600px){.choices span{width:100%}.choices div{flex-basis:100%}.line label{flex-basis:100%}}
</style>
