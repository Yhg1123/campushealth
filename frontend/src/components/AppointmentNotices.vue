<script setup>
// 【前端】【体检预约】展示预约处理通知，关联相应的预约详情与已读状态。
import {computed,ref} from 'vue'
import UiIcon from './UiIcon.vue'
import {state,role,navigate,notify,appointmentAction,userName,scheduleFor,typeName} from '../store'

const expanded=ref(false)
const notices=computed(()=>state.appointments.filter(a=>a.noticeAt&&!a.isSimulated)
 .sort((a,b)=>b.noticeAt.localeCompare(a.noticeAt)||b.createdAt.localeCompare(a.createdAt)))
function title(a){
 if(a.status==='已完成')return '体检报告已发布'
 if(a.status==='待确认')return '新体检预约'
 if(a.status==='已确认'&&a.arrivedAt)return '到场已核验'
 if(a.status==='已确认'&&a.checkedInAt)return '学生已报到'
 return '预约'+a.status
}
function summary(a){
 const s=a.guide||scheduleFor(a.scheduleId)||{}
 const person=role.value==='doctor'?userName(a.studentId):s.doctorName||userName(s.doctorId)
 return [s.team?s.team.name+' · '+person:person,s.typeName||typeName(s.typeId),s.date,(s.start||'')+'–'+(s.end||'')].join(' · ')
}
async function open(a){
 const report=a.status==='已完成'&&role.value==='student'
 navigate(report?'records':'appointments',report?{source:a.id}:{appointment:a.id})
 try{await appointmentAction(a,'read')}catch(e){notify(e.message)}
}
</script>
<template>
 <section v-if="notices.length" class="panel exam-news" aria-label="体检消息">
  <header><UiIcon name="bell" :size="17"/>体检消息 <b>{{notices.length}}</b>
   <button v-if="notices.length>2" class="link-button" @click="expanded=!expanded">{{expanded?'收起':'查看全部消息'}}</button>
  </header>
  <button v-for="a in notices.slice(0,expanded?notices.length:2)" :key="a.id" class="news-item" :data-appointment-notice="a.id" @click="open(a)">
   <strong>{{title(a)}}</strong><span>{{summary(a)}}</span><UiIcon name="chevron" :size="15"/>
  </button>
 </section>
</template>
<style scoped>
.exam-news{padding:14px 20px;margin-bottom:16px;background:linear-gradient(105deg,#f2f7ff,#fff);border-color:#ccdef8}
header,.news-item{display:flex;align-items:center;gap:10px}
header{color:#164590;font-weight:700;font-size:15px;padding-bottom:5px}
header b{display:inline-grid;place-items:center;background:#2865d9;color:white;border-radius:14px;min-width:21px;font-size:12px;padding:3px 6px}
header button,.news-item svg{margin-left:auto}
.news-item{width:100%;text-align:left;min-height:44px;padding:8px 0;color:#415674;line-height:1.6;font-size:14px;overflow-wrap:anywhere}
.news-item+.news-item{border-top:1px solid #dde8f7}
.news-item:hover,.news-item strong{color:#1e57b2}
.news-item strong,.news-item svg{flex-shrink:0}
@media(max-width:720px){.exam-news{padding:13px 15px}.news-item{display:grid;grid-template-columns:minmax(0,1fr) 16px;gap:2px;font-size:13px}.news-item svg{grid-column:2;grid-row:1/3}}
</style>
