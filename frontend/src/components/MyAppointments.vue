<script setup>
// 【前端】【体检预约】学生查看个人记录、办理改期或报到，并回到关联的预约。
import {computed,nextTick,ref,watch} from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import CheckupGuide from './CheckupGuide.vue'
import {state,DEMO_DAY,appointmentAction,confirmAction,navigate,routeQuery,replacePageQuery,openForm,notify,userName,rescheduleAppointment} from '../store'
import {checkupGuide} from '../checkup-guide.mjs'
import {appointmentWindow,rescheduleChoices} from '../appointment-utils.mjs'
import {dateLabel,weekday,openCampusSchedules,remaining} from '../booking-utils.mjs'

const props=defineProps({appointments:{type:Array,default:()=>[]},appointmentId:String,mobile:Boolean,bookable:{type:Array,default:()=>[]}})
const emit=defineEmits(['book','cancel'])
const search=ref(''),detailArea=ref(null),listArea=ref(null)
const entries=computed(()=>props.appointments.map(appointment=>{
 const schedule=state.schedules.find(s=>s.id===appointment.scheduleId)
 const guide=checkupGuide(state,schedule,appointment)
 return {appointment,guide,window:appointmentWindow(appointment,guide,schedule,state.serverDate||DEMO_DAY,state.serverTime||'')}
}).sort((a,b)=>{
 if(a.window.upcoming!==b.window.upcoming)return a.window.upcoming?-1:1
 const first=`${a.guide.date||''} ${a.guide.start||''}`,second=`${b.guide.date||''} ${b.guide.start||''}`
 return (a.window.upcoming?first.localeCompare(second):second.localeCompare(first))||b.appointment.id.localeCompare(a.appointment.id)
}))
const matches=(entry,key)=>key==='all'||key==='upcoming'&&entry.window.upcoming||key===entry.appointment.status
const filters=computed(()=>[
 {id:'all',label:'全部预约'}, {id:'upcoming',label:'待参加'}, {id:'待确认',label:'待确认'},
 {id:'已确认',label:'已确认'}, {id:'已完成',label:'已完成'}, {id:'已改期',label:'已改期'},
 {id:'已取消',label:'已取消'}, {id:'已拒绝',label:'已拒绝'}, {id:'未到检',label:'未到检'}, {id:'已过期',label:'已过期'}
].map(item=>({...item,count:entries.value.filter(entry=>matches(entry,item.id)).length})))
const filter=computed(()=>filters.value.some(f=>f.id===routeQuery.value.filter)?routeQuery.value.filter:'all')
const filtered=computed(()=>{
 const query=search.value.trim().toLowerCase()
 return entries.value.filter(entry=>matches(entry,filter.value)&&(!query||[entry.appointment.appointmentNumber,entry.appointment.id,entry.guide.hospitalName,entry.guide.typeName,entry.guide.team?.name,entry.guide.date,entry.guide.doctorName,entry.guide.checkinLocation].join(' ').toLowerCase().includes(query)))
})
const selected=computed(()=>props.appointmentId
 ? filtered.value.find(entry=>entry.appointment.id===props.appointmentId)
 : filtered.value[0])
const inactive=a=>['已取消','已拒绝','已过期','未到检','已改期'].includes(a?.status)
const canCheckIn=computed(()=>{
 const a=selected.value?.appointment,s=scheduleForAppointment(a)
 return a?.status==='已确认'&&!a.isSimulated&&!a.arrivedAt&&!a.checkedInAt&&s&&s.date===state.serverDate&&
   state.serverTime?.slice(0,5)>=s.start&&state.serverTime.slice(0,5)<s.end
})
function scheduleForAppointment(a){return state.schedules.find(s=>s.id===a?.scheduleId)}
// 【前端】【预约改期】从原预约进入可选时段，提交后保留新旧预约的关联。
function reschedule({appointment,guide}){
 const today=state.serverDate||DEMO_DAY
 const schedules=new Map(state.schedules.map(s=>[s.id,s]))
 const original={...appointment,slot:schedules.get(appointment.scheduleId)}
 const choices=rescheduleChoices(original,openCampusSchedules(state,today),
   props.appointments.map(a=>({...a,slot:schedules.get(a.scheduleId)})),today,state.serverTime||'')
 if(!choices.length)return notify('同科室、同项目暂时没有其他可约时段，原预约保留。')
 openForm({
   title:'预约改期',
   description:guide.hospitalName+' · '+guide.typeName+'\n原安排　'+guide.date+' '+guide.start+'–'+guide.end+
     '\n改期成功后释放原名额，新预约等待确认。若新时段不可用，原预约保留。',
   fields:[{key:'scheduleId',type:'select',label:'新体检时段',wide:true,required:true,
     options:choices.map(s=>({value:s.id,label:s.date+' '+s.start+'–'+s.end+' · '+(s.team?s.team.name+' · 组长 '+userName(s.doctorId):s.doctorId?userName(s.doctorId):'科室安排')})),
     hint:values=>{
       const s=choices.find(slot=>slot.id===values.scheduleId)
       if(!s)return '请选择同科室、同项目的其他可约时段。'
       const location=s.checkinLocation||state.hospitals.find(h=>h.id===s.hospitalId)?.address||'请联系科室确认'
       return (s.team?'体检组　':'负责医生　')+(s.team?s.team.name+' · 组长 '+userName(s.doctorId):s.doctorId?userName(s.doctorId):'科室安排')+'\n报到地点　'+location+'\n剩余名额　'+remaining(s)+' 个'
     }}],
   values:{scheduleId:''},submitText:'确认改期',
   onSubmit:async v=>{
     const result=await rescheduleAppointment(original,choices.find(s=>s.id===v.scheduleId))
     search.value=''
     navigate('appointments',{appointment:result.id})
   }
 })
}
// 【前端】【体检报到】学生提交报到后，还需由医生核验到场。
function checkIn(a){
 const copy={...a}
 confirmAction('确认到场报到','请在到达报到地点后操作，并向现场医生出示预约编号。',()=>appointmentAction(copy,'check-in'),'确认报到')
}
const rebookQuery=computed(()=>{
 const original=selected.value?.appointment
 if(!inactive(original)||original.isSimulated||original.status==='已改期')return
 const slot=state.schedules.find(s=>s.id===original.scheduleId)
 if(slot&&props.bookable.some(s=>s.hospitalId===slot.hospitalId&&s.typeId===slot.typeId)){
  return {hospital:slot.hospitalId,type:slot.typeId,available:'1'}
 }
})
const missingLink=computed(()=>props.appointmentId&&!entries.value.some(entry=>entry.appointment.id===props.appointmentId))
const phone=computed(()=>{
 const value=selected.value?.guide.phone||''
 return /^[+\d ()-]+$/.test(value)?value.replace(/[^+\d]/g,''):''
})
// 切换筛选时清除旧的详情链接，姓名、地点等搜索内容只保留在当前页面。
function chooseFilter(id){
 replacePageQuery('appointments',{view:'mine',filter:id==='all'?'':id})
}
watch(()=>props.appointmentId,id=>{
 if(id&&!filtered.value.some(e=>e.appointment.id===id))search.value=''
})
watch(()=>selected.value?.appointment.status,()=>{
 // 取消后该条目可能已不符合“待参加”筛选，仍需保留取消结果。
 if(filter.value!=='all'&&props.appointmentId&&!missingLink.value&&!selected.value){
   replacePageQuery('appointments',{appointment:props.appointmentId})
 }
})
// 手机从首页、提交成功页或外部链接进入时，直接定位到对应的到场指引。
watch(()=>props.appointmentId,async id=>{
 if(!props.mobile||!id||missingLink.value)return
 await nextTick()
 detailArea.value?.scrollIntoView({block:'start'})
},{immediate:true})
async function select(entry){
 navigate('appointments',{appointment:entry.appointment.id,filter:filter.value==='all'?'':filter.value})
 await nextTick()
 if(matchMedia('(max-width:760px)').matches)detailArea.value?.scrollIntoView({block:'start',behavior:matchMedia('(prefers-reduced-motion:reduce)').matches?'auto':'smooth'})
}
function timingLabel(entry){
 if(inactive(entry.appointment))return entry.appointment.status+'，无需按此安排到场'
 if(entry.appointment.arrivedAt&&entry.appointment.status==='已确认')return '已到场，等待检查结果'
 if(entry.appointment.checkedInAt&&entry.appointment.status==='已确认')return '已报到，等待医生核验'
 if(entry.appointment.status==='已完成')return '检查已完成，可查看归档结果'
 if(entry.window.ended)return '时段已结束'
 if(entry.appointment.status==='待确认')return '等待确认后再按安排到场'
 if(entry.guide.date===(state.serverDate||DEMO_DAY))return '今天体检，请按预约时段到场'
 return '已确认，请提前查看准备要求'
}
const dateParts=value=>value?{month:Number(value.slice(5,7)),day:Number(value.slice(8,10))}:{month:'—',day:'—'}
</script>

<template>
 <div class="my-appointments appointment-history" aria-label="我的体检安排">
  <div v-if="missingLink" class="notice">未找到该预约，请从下方选择本人的其他预约。</div>
  <div class="my-appointments-tools">
   <div class="appointment-filters" role="group" aria-label="筛选我的预约"><button v-for="item in filters" :key="item.id" type="button" :class="{active:filter===item.id}" :aria-pressed="filter===item.id" @click="chooseFilter(item.id)">{{item.label}}<span>{{item.count}}</span></button></div>
   <label class="appointment-search"><UiIcon name="search" :size="16"/><input v-model="search" @input="appointmentId&&chooseFilter(filter)" type="search" aria-label="搜索我的预约" placeholder="搜索编号、体检、日期或地点"/></label>
   <button type="button" class="btn btn-primary" @click="emit('book')"><UiIcon name="plus" :size="15"/>预约新的体检</button>
  </div>
  <div v-if="filtered.length" class="my-appointments-layout">
   <aside ref="listArea" class="appointments-sidebar" aria-label="我的预约列表">
    <div class="appointment-list-caption"><span>{{filter==='upcoming'?'按体检时间从近到远排列':'优先展示即将到来的体检'}}</span><small>{{filtered.length}} 项</small></div>
    <div class="appointment-cards">
     <button v-for="entry in filtered" :key="entry.appointment.id" type="button" class="appointment-card" :class="{selected:selected?.appointment.id===entry.appointment.id,past:entry.window.ended&&!entry.window.upcoming}" :data-appointment-id="entry.appointment.id" :aria-pressed="selected?.appointment.id===entry.appointment.id" @click="select(entry)">
      <span class="appointment-date-block"><span>{{dateParts(entry.guide.date).month}}月</span><strong>{{dateParts(entry.guide.date).day}}</strong><small>{{entry.guide.date?weekday(entry.guide.date):'待安排'}}</small></span>
      <span class="appointment-card-copy"><span class="appointment-card-top"><strong>{{entry.guide.typeName||'体检预约'}}{{entry.guide.team?' · '+entry.guide.team.name:''}}</strong><UiIcon v-if="selected?.appointment.id===entry.appointment.id" name="check" :size="15"/></span><span class="appointment-card-time">{{entry.guide.start?.slice(0,5)||'待安排'}}<template v-if="entry.guide.end">–{{entry.guide.end.slice(0,5)}}</template></span><span class="appointment-card-location"><UiIcon name="hospital" :size="12"/>{{entry.guide.checkinLocation||entry.guide.hospitalName||'地点待补充'}}</span><span class="appointment-card-foot"><StatusTag :value="entry.appointment.status"/><small>{{entry.window.ended&&entry.window.active?'时段已过 · 待核对':entry.guide.date===state.serverDate&&entry.window.active?'今天体检':entry.appointment.isSimulated?'预置记录':'查看安排'}}</small></span></span>
     </button>
    </div>
   </aside>
   <section v-if="selected" ref="detailArea" class="appointment-detail" aria-label="选中预约详情" :data-selected-appointment="selected.appointment.id">
    <div class="appointment-detail-toolbar">
     <span><UiIcon name="calendar" :size="15"/>{{selected.guide.date?dateLabel(selected.guide.date):'体检日期待安排'}}<small>{{timingLabel(selected)}}</small></span>
     <button v-if="selected.window.canReschedule" type="button" class="btn btn-soft btn-small reschedule" @click="reschedule(selected)"><UiIcon name="clock" :size="15"/>预约改期</button>
     <button type="button" class="link-button appointment-back" @click="listArea?.scrollIntoView({block:'start'})">返回预约列表</button>
    </div>
    <CheckupGuide :appointment="selected.appointment"/>
    <div class="appointment-management">
     <div class="appointment-management-main"><div v-if="selected.appointment.status==='已确认'&&(selected.appointment.arrivedAt||selected.appointment.checkedInAt||canCheckIn)"><strong>{{selected.appointment.arrivedAt?'医生已核验到场':selected.appointment.checkedInAt?'已报到，请等候医生核验':'到达报到地点后请签到'}}</strong><p>请向现场医生出示本次预约编号。</p></div><div v-else><strong>{{selected.window.cancellationClosed?'已超过自行取消和改期期限':inactive(selected.appointment)?'本次预约'+selected.appointment.status:selected.appointment.status==='已完成'?'本次体检已归档':'需要调整安排？'}}</strong><p v-if="selected.window.cancellationClosed">需要调整或核对进度，请联系服务科室或管理员。</p><p v-else-if="selected.window.canCancel">{{selected.appointment.status==='已确认'?`可在 ${selected.window.cancelDeadline.slice(0,16)} 前改期或取消。`:'可直接改期，也可取消预约并释放名额。'}}</p><p v-else-if="selected.appointment.status==='已改期'">请在预约进度中查看新安排。</p><p v-else-if="inactive(selected.appointment)">{{rebookQuery?'可重新选择本科室的同类体检时段。':'如需体检，可重新查看开放的体检安排。'}}</p><p v-else>可以在健康档案查看本次检查结果。</p></div><div class="appointment-management-actions"><button v-if="canCheckIn" class="btn btn-primary btn-small" @click="checkIn(selected.appointment)">我已到场</button><a v-if="phone" class="btn btn-small" :href="'tel:'+phone"><UiIcon name="phone" :size="14"/>联系科室</a><button v-if="rebookQuery" class="btn btn-small btn-soft" type="button" @click="navigate('appointments',rebookQuery)">重新预约同类体检</button><button v-if="selected.window.canCancel" class="btn btn-small appointment-cancel" type="button" @click="emit('cancel',selected.appointment)">取消预约</button><button v-if="selected.appointment.status==='已完成'&&state.records.some(r=>r.sourceId===selected.appointment.id)" type="button" class="btn btn-small" @click="navigate('records',{source:selected.appointment.id})">查看档案</button></div></div>
     <p v-if="selected.appointment.reason" class="appointment-reason">{{selected.appointment.status==='已取消'?'取消说明':'处理说明'}}：{{selected.appointment.reason}}</p>
     <details class="appointment-reference"><summary>预约编号与提交信息</summary><dl><div><dt>预约编号</dt><dd>{{selected.appointment.appointmentNumber}}</dd></div><div><dt>提交时间</dt><dd>{{selected.appointment.createdAt}}</dd></div></dl></details>
    </div>
   </section>
   <div v-else class="empty-state">请从列表选择预约，查看到场安排。</div>
  </div>
  <div v-else class="empty-state appointment-empty"><UiIcon name="calendar" :size="35"/><h3>{{appointments.length?'暂无符合条件的预约':'还没有体检安排'}}</h3><p>{{appointments.length?'可以清除搜索或切换筛选条件，也可以预约新的体检时段。':'选择合适的日期与时间段，提交后在这里跟进。'}}</p><div><button v-if="appointments.length" type="button" class="btn" @click="chooseFilter('all');search=''">查看全部预约</button><button type="button" class="btn btn-primary" @click="emit('book')">去选择体检时段</button></div></div>
 </div>
</template>

<style scoped>
.my-appointments{padding:20px 24px 24px;min-width:0}
.my-appointments-tools{display:flex;align-items:center;justify-content:space-between;gap:12px;margin:0 0 18px;flex-wrap:wrap}.my-appointments-tools>.btn{font-size:12px;min-height:35px;padding:8px 12px;flex:none}.appointment-filters{display:flex;gap:5px;flex-wrap:wrap}.appointment-filters button{display:flex;align-items:center;gap:6px;min-height:34px;padding:7px 10px;border:1px solid transparent;border-radius:7px;color:#7a8ca5;background:#f6f8fc;font-size:11px;cursor:pointer}.appointment-filters button.active{color:#3270d3;border-color:#cfdef8;background:#edf4ff}.appointment-filters button>span{font-size:10px;color:#99a9be}.appointment-filters button.active>span{color:#5684c8}.appointment-search{display:flex;align-items:center;gap:7px;width:230px;max-width:100%;padding:0 10px;border:1px solid #e1e8f3;border-radius:7px;color:#90a4bd}.appointment-search:focus-within{border-color:#87acec}.appointment-search input{width:100%;min-width:0;height:34px;min-height:0;padding:0;border:0;outline:0;border-radius:0;font-size:11px;color:#58708e;background:transparent}.appointment-search input:focus{box-shadow:none}
.my-appointments-layout{display:grid;grid-template-columns:minmax(275px,.8fr) minmax(0,1.45fr);align-items:start;gap:20px}.appointments-sidebar{min-width:0;position:sticky;top:83px}.appointment-list-caption{display:flex;justify-content:space-between;align-items:center;gap:10px;font-size:10px;color:#9aa8bb;padding:0 2px 10px}.appointment-list-caption small{font-size:10px;white-space:nowrap}.appointment-cards{display:grid;align-content:start;gap:10px;max-height:calc(100dvh - 290px);min-height:270px;overflow-y:auto;overscroll-behavior:contain;scrollbar-width:thin;padding:1px 3px 2px 1px}.appointment-card{display:flex;align-items:flex-start;gap:13px;width:100%;padding:17px 15px;text-align:left;border:1px solid #e1e8f3;border-radius:10px;background:#fff;cursor:pointer;min-width:0}.appointment-card:hover{border-color:#bad0f4}.appointment-card.selected{border-color:#85acec;background:#f3f7ff;box-shadow:inset 3px 0 #3e7bea}.appointment-date-block{width:49px;flex:none;padding:7px 0 6px;border:1px solid #e4ebf6;border-radius:8px;display:flex;flex-direction:column;align-items:center;line-height:1.3;background:#f7faff;color:#6c89ae}.appointment-date-block>span{font-size:10px}.appointment-date-block strong{font-size:24px;color:#3467ad;margin:2px 0;font-weight:650}.appointment-date-block small{font-size:9px}.appointment-card.past .appointment-date-block{background:#f6f7fa;border-color:#e9edf3;color:#95a0b0}.appointment-card.past .appointment-date-block strong{color:#7c8da4}.appointment-card-copy{display:flex;flex:1;min-width:0;flex-direction:column;gap:5px}.appointment-card-top{display:flex;justify-content:space-between;align-items:center;gap:8px}.appointment-card-top>strong{font-size:13px;color:#345271;font-weight:600;overflow:hidden;white-space:nowrap;text-overflow:ellipsis}.appointment-card-top>svg{flex:none;color:#437fdf}.appointment-card-time{font-size:12px;color:#5b7ca4;font-weight:550}.appointment-card-location{display:flex;align-items:center;gap:4px;color:#94a4b9;font-size:10px;overflow:hidden;white-space:nowrap;text-overflow:ellipsis}.appointment-card-location>svg{flex:none}.appointment-card-foot{display:flex;justify-content:space-between;gap:5px;align-items:center;margin-top:3px}.appointment-card-foot :deep(.status-tag){font-size:9px;padding:2px 6px}.appointment-card-foot>small{font-size:9px;color:#98a6b9}
.appointment-detail{min-width:0;scroll-margin-top:78px}.appointment-detail-toolbar{display:flex;justify-content:space-between;align-items:center;gap:10px;padding:0 2px 10px;color:#4c77ad;font-size:11px}.appointment-detail-toolbar>span{display:flex;align-items:center;flex-wrap:wrap;gap:5px 8px}.appointment-detail-toolbar small{font-size:10px;color:#9aa8ba}.appointment-back{display:none}.my-appointments :deep(.checkup-guide){border-color:#e1e9f5;border-radius:10px}.my-appointments :deep(.checkup-guide>.panel-head){padding:17px 20px}.my-appointments :deep(.guide-eyebrow),.my-appointments :deep(.checkup-guide>.panel-head p>span){display:none}.my-appointments :deep(.checkup-guide>.panel-head p){margin:4px 0 0;color:#48688e;font-size:12px;font-variant-numeric:tabular-nums}.my-appointments :deep(.checkup-guide>.panel-head h2){font-size:15px}.my-appointments :deep(.guide-status){padding:12px 19px;gap:9px}.my-appointments :deep(.guide-status strong){font-size:12px}.my-appointments :deep(.guide-status p){font-size:11px;line-height:1.7}.my-appointments :deep(.guide-layout){grid-template-columns:minmax(0,1.15fr) minmax(160px,1fr);gap:18px;padding:20px}.my-appointments :deep(.guide-layout h3){font-size:12px;margin-bottom:10px}.my-appointments :deep(.guide-hospital){font-size:17px}.my-appointments :deep(.guide-type){font-size:11px;margin:5px 0 18px}.my-appointments :deep(.guide-facts>div){grid-template-columns:78px 1fr;gap:9px;margin-bottom:16px}.my-appointments :deep(.guide-facts dt){font-size:11px;gap:5px}.my-appointments :deep(.guide-facts dt svg){width:13px;height:13px}.my-appointments :deep(.guide-facts dd){font-size:12px}.my-appointments :deep(.guide-facts dd small){font-size:10px;line-height:1.7}.my-appointments :deep(.guide-preparation){padding:13px;border-radius:9px}.my-appointments :deep(.guide-preparation p){font-size:11px;line-height:1.8}.my-appointments :deep(.guide-description){font-size:11px}.my-appointments :deep(.guide-process){padding-left:18px}.my-appointments :deep(.guide-process ol){margin:17px 0 0}.my-appointments :deep(.guide-process li){gap:9px;min-height:54px;padding-bottom:15px}.my-appointments :deep(.guide-process li p){font-size:12px;line-height:1.7}.my-appointments :deep(.guide-process li span){width:25px;height:25px;font-size:10px}.my-appointments :deep(.guide-process li:not(:last-child):before){left:12px;top:25px}.my-appointments :deep(.guide-process .front-note){font-size:10px;line-height:1.7}.my-appointments :deep(.guide-process>.btn){font-size:11px;padding:9px;min-height:34px}
.appointment-management{border:1px solid #e5ebf3;border-radius:9px;margin-top:12px;background:#fbfcfe;padding:14px 18px}.appointment-management-main{display:flex;align-items:center;justify-content:space-between;gap:14px}.appointment-management strong{font-size:11px;color:#58718e}.appointment-management p{font-size:10px;color:#98a7ba;line-height:1.8;margin:5px 0 0}.appointment-management-actions{display:flex;align-items:center;gap:7px;flex-wrap:wrap;flex:none}.appointment-management-actions .btn{font-size:10px;min-height:31px;padding:7px 10px}.appointment-management-actions .appointment-cancel{color:#8e7b7b;background:#fff;border-color:#e7dfe2}.appointment-reference{margin-top:12px;padding-top:10px;border-top:1px solid #e7edf5;color:#9aa9bc;font-size:10px}.appointment-reference summary{cursor:pointer;list-style:none}.appointment-reference summary:before{content:'+';margin-right:7px}.appointment-reference[open] summary:before{content:'−'}.appointment-reference dl{margin:10px 0 0}.appointment-reference dl>div{display:flex;gap:14px;margin:6px 0}.appointment-reference dt{flex:none}.appointment-reference dd{margin:0;overflow-wrap:anywhere}.appointment-empty{padding:55px 15px}.appointment-empty>div{display:flex;justify-content:center;gap:10px;flex-wrap:wrap}.my-appointments button:focus-visible{outline:2px solid #80a8eb;outline-offset:2px}
@media(max-width:1180px){.my-appointments{padding:19px}.my-appointments-layout{grid-template-columns:minmax(245px,.8fr) minmax(0,1.35fr);gap:16px}.appointment-card{padding:14px 11px;gap:10px}.my-appointments :deep(.guide-layout){grid-template-columns:1fr}.my-appointments :deep(.guide-process){border-left:0;border-top:1px solid #e7edf6;padding:17px 0 0}.my-appointments :deep(.guide-process ol){display:grid;grid-template-columns:1fr 1fr;gap:7px 13px}.my-appointments :deep(.guide-process li:not(:last-child):before){display:none}.appointment-management-main{align-items:flex-start;flex-direction:column;gap:8px}}
@media(max-width:760px){.my-appointments{padding:17px 14px}.my-appointments-tools{gap:10px;margin:0 0 15px}.my-appointments-tools>.btn{font-size:10px;min-height:33px;padding:7px 9px}.appointment-filters{gap:4px;flex-basis:100%}.appointment-filters button{font-size:10px;min-height:31px;padding:6px 8px;gap:4px}.appointment-filters button>span{font-size:9px}.appointment-search{flex:1;width:auto;min-width:0}.appointment-search input{font-size:11px;height:33px}.my-appointments-layout{grid-template-columns:1fr;gap:19px}.appointments-sidebar{position:static;scroll-margin-top:75px}.appointment-cards{display:flex;min-height:0;max-height:none;overflow-x:auto;overflow-y:hidden;padding-bottom:5px}.appointment-card{flex:0 0 240px;padding:12px;gap:10px}.appointment-card.selected{box-shadow:inset 0 -3px #3e7bea}.appointment-card-top>strong{font-size:12px}.appointment-date-block{width:44px}.appointment-date-block strong{font-size:22px}.appointment-card-copy{gap:4px}.appointment-list-caption{font-size:9px}.appointment-back{display:block;font-size:10px;white-space:nowrap}.appointment-detail-toolbar{align-items:flex-start}.appointment-detail-toolbar>span{max-width:230px;font-size:11px}.appointment-detail-toolbar small{font-size:9px}.my-appointments :deep(.guide-layout){padding:17px;gap:15px}.my-appointments :deep(.guide-hospital){font-size:16px}.my-appointments :deep(.checkup-guide>.panel-head){padding:15px 17px}.my-appointments :deep(.guide-status){padding:11px 16px}.my-appointments :deep(.guide-status strong){font-size:11px}.my-appointments :deep(.guide-facts dd){font-size:12px}.my-appointments :deep(.guide-process ol){grid-template-columns:1fr}.my-appointments :deep(.guide-process li){min-height:42px;padding-bottom:8px}.my-appointments :deep(.guide-process li p){font-size:11px}.appointment-management{padding:13px 15px}.appointment-management-main{gap:9px}.appointment-reference dl>div{gap:10px}.appointment-reference dd{font-size:9px}.appointment-empty{padding:35px 8px}}
.appointment-detail-toolbar{flex-wrap:wrap}.appointment-detail-toolbar .reschedule{margin-left:auto;white-space:nowrap;flex:none}
</style>
