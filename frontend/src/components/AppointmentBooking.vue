<script setup>
import { computed, ref, watch } from 'vue'
import {api} from '../api.mjs'
import CheckupGuide from './CheckupGuide.vue'
import UiIcon from './UiIcon.vue'
import DoctorVisitStatus from './DoctorVisitStatus.vue'
import { state, hospitalName, typeName, userName, routeQuery, navigate, replacePageQuery } from '../store'
import { addDays, dateLabel, weekday, remaining, slotState, overlappingAppointment, validBookingDate, schedulePeriod } from '../booking-utils.mjs'
import { buildBookingBoard } from '../booking-board.mjs'

const props = defineProps({ schedules: {type:Array,default:()=>[]}, appointments: {type:Array,default:()=>[]}, today: String, mobile: Boolean })
const emit = defineEmits(['book'])
const hospital = ref(''), examType = ref(''), selectedDate = ref(''), selectedId = ref(''), rangeStart = ref(props.today)
const requestedMissing=ref('')
const preferredView = ref(''), availableOnly = ref(false)
const view = computed(() => preferredView.value || (props.mobile ? 'cards' : 'overview'))
// 功能模块 · 体检项目与医生排班查询功能实现
const period=ref(''), doctorFilter=ref(''), datePinned=ref(false)
const requestedDoctor=computed(()=>routeQuery.value.doctor||doctorFilter.value)
const attendance=computed(()=>new Map(state.doctorAvailability.map(d=>[d.id,d])))
function dutyText(id){
  const doctor=attendance.value.get(id)
  if(!doctor)return ''
  return doctor.onDuty ? '当前在岗至 '+doctor.visit.expectedEndAt.slice(11,16) : '当前'+doctor.status
}
const doctors=computed(()=>{
  const ids=new Set(props.schedules.filter(s=>(!hospital.value||s.hospitalId===hospital.value)&&(!examType.value||s.typeId===examType.value)).map(s=>s.doctorId))
  return state.users.filter(u=>ids.has(u.id)&&u.enabled)
})
watch(doctors,list=>{if(!list.some(u=>u.id===doctorFilter.value))doctorFilter.value=''})
const project=computed(()=>state.examTypes.find(t=>t.id===examType.value))
const doctorSlots=computed(()=>props.schedules.filter(s=>!requestedDoctor.value||s.doctorId===requestedDoctor.value))
const availableTypes = computed(() => state.examTypes.filter(t=>t.enabled&&(!hospital.value||props.schedules.some(s=>s.hospitalId===hospital.value&&s.typeId===t.id))))
const filtered = computed(() => doctorSlots.value.filter(s => (!period.value||schedulePeriod(s.start)===period.value) && (!hospital.value || s.hospitalId===hospital.value) && (!examType.value || s.typeId===examType.value)))
const availability = s => slotState(s,props.appointments,props.today,state.serverTime || '')
const dateMap = computed(() => {
  const map = new Map()
  for (const slot of filtered.value) { if (!map.has(slot.date)) map.set(slot.date,[]); map.get(slot.date).push(slot) }
  return map
})
const firstDate = computed(() => filtered.value.find(s=>availability(s)==='available')?.date || '')
// 功能模块 · 医生到岗与预约可视化功能完善
const days = computed(() => Array.from({length:7},(_,i)=>{
  const date=addDays(rangeStart.value,i),slots=dateMap.value.get(date)||[],available=slots.filter(s=>availability(s)==='available').length
  const label=available?`${available}个时段`:slots.some(s=>availability(s)==='booked')?'已预约':slots.some(s=>availability(s)==='completed')?'已完成':slots.some(s=>availability(s)==='full')?'已满额':slots.some(s=>availability(s)==='conflict')?'时间冲突':slots.length?'已结束':'暂无时段'
  return {date,slots,available,label,day:Number(date.slice(8)),week:date===props.today?'今天':weekday(date),full:!available&&slots.length>0}
}))
const dailyResults=ref(null), queryError=ref(''), retry=ref(0)
const daySlots=computed(()=>dailyResults.value??filtered.value.filter(s=>s.date===selectedDate.value))
watch([selectedDate,examType,hospital,requestedDoctor,period,()=>props.schedules,retry],async([date,typeId,hospitalId,doctorId],_,onCleanup)=>{
  let current=true
  onCleanup(()=>{current=false})
  dailyResults.value=null
  queryError.value=''
  if(!date)return
  try{
    const params=new URLSearchParams({date,typeId,hospitalId,doctorId,period:period.value})
    const slots=await api('/appointments/schedules?'+params)
    if(!current)return
    dailyResults.value=slots
    if(selectedId.value&&!slots.some(s=>s.id===selectedId.value&&availability(s)==='available'))selectedId.value=''
  }catch(error){
    if(current)queryError.value='排班刷新失败，当前显示上次加载的排班。'
  }
})
const displayedSlots = computed(() => daySlots.value.filter(s=>!availableOnly.value||availability(s)==='available'))
const board = computed(() => buildBookingBoard(displayedSlots.value))
const availableCount = computed(() => daySlots.value.filter(s=>availability(s)==='available').length)
const groups = computed(() => [
  {name:'上午',icon:'clock',slots:displayedSlots.value.filter(s=>schedulePeriod(s.start)==='morning')},
  {name:'下午',icon:'clock',slots:displayedSlots.value.filter(s=>schedulePeriod(s.start)==='afternoon')},
  {name:'晚间',icon:'clock',slots:displayedSlots.value.filter(s=>schedulePeriod(s.start)==='evening')}
].filter(group=>group.slots.length))
const selected = computed(() => daySlots.value.find(s=>s.id===selectedId.value))
const canBook = computed(() => selected.value && availability(selected.value)==='available')
const lastDate = computed(() => filtered.value.at(-1)?.date || props.today)
const typeInfo = computed(() => state.examTypes.find(t=>t.id===selected.value?.typeId))
const rangeLabel = computed(() => `${dateLabel(rangeStart.value)} — ${dateLabel(addDays(rangeStart.value,6))}`)

const dayAppointments = computed(() => props.appointments.filter(a=>{
  const slot = a.slot || a.guide
  return !a.isSimulated && a.status!=='已完成' && slot?.date===selectedDate.value &&
    daySlots.value.some(s=>s.id===a.scheduleId || overlappingAppointment(s,[a]))
}))
function appointmentLabel(a){
  const slot=a.slot||a.guide
  return slot.start.slice(0,5)+'–'+slot.end.slice(0,5)+' '+(slot.typeName||typeName(slot.typeId))
}

// 只有明确操作才更新地址，避免工作台轮询覆盖选择或制造多余历史记录。
let savedQuery
function remember(){
  replacePageQuery('appointments',{
    doctor:routeQuery.value.doctor,provider:doctorFilter.value,period:period.value,hospital:hospital.value,type:examType.value,
    date:selectedDate.value,schedule:selectedId.value,layout:preferredView.value,
    available:availableOnly.value?'1':''
  })
  savedQuery=routeQuery.value
}
function selectDate(date,save=true) {
  if(!date||date<props.today)return
  requestedMissing.value=''
  selectedDate.value=date
  selectedId.value=''
  if(date<rangeStart.value||date>addDays(rangeStart.value,6))rangeStart.value=date
  if(save)remember()
}
function dateChanged(event) {
  const value=event.target.value
  if(!validBookingDate(value,props.today)){event.target.value=selectedDate.value;return}
  datePinned.value=true
  selectDate(value)
}
function nearest(){datePinned.value=false;if(firstDate.value)selectDate(firstDate.value)}
function shiftRange(delta) {
  const next=addDays(rangeStart.value,delta)
  rangeStart.value=next<props.today?props.today:next
  selectDate((days.value.find(d=>d.available)||days.value.find(d=>d.slots.length)||days.value[0]).date)
}
function changeFilter(){
  if(!availableTypes.value.some(t=>t.id===examType.value))examType.value=''
  if(doctorFilter.value&&!doctors.value.some(d=>d.id===doctorFilter.value))doctorFilter.value=''
  if(datePinned.value&&selectedDate.value){selectDate(selectedDate.value);return}
  rangeStart.value=props.today
  selectDate(firstDate.value||filtered.value[0]?.date||props.today)
}
function reset(){
  doctorFilter.value='';period.value='';datePinned.value=false
  hospital.value='';examType.value='';availableOnly.value=false;preferredView.value=''
  replacePageQuery('appointments',{})
  rangeStart.value=props.today
  selectDate(firstDate.value||filtered.value[0]?.date||props.today,false)
}
// 功能模块 · 学生在线体检预约功能开发
function choose(slot){
  if(availability(slot)!=='available')return
  selectedId.value=slot.id
  requestedMissing.value=''
  remember()
}
function book(){if(canBook.value)emit('book',selected.value)}
function statusText(slot){
  return {available:`余 ${remaining(slot)} 个名额`,booked:'已预约',completed:'已完成',conflict:'时间冲突',full:'已满额',ended:'已结束',closed:'已关闭'}[availability(slot)]
}
function unavailableMessage(slot){
  if(!slot)return '原时段已不再开放，请重新选择。'
  if(availability(slot)==='booked')return '你已预约这个时段，可直接查看预约安排。'
  return '原时段'+statusText(slot)+'，请选择其他时段。'
}
watch([filtered,()=>props.appointments,()=>state.serverTime],()=>{
  if(selectedId.value&&!canBook.value){
    requestedMissing.value=unavailableMessage(selected.value)
    selectedId.value=''
  }
})
watch([routeQuery,()=>props.today],([query,today],prior)=>{
  if(query===savedQuery&&today===prior?.[1])return
  doctorFilter.value=query.doctor?'':query.provider||''
  period.value=['morning','afternoon','evening'].includes(query.period)?query.period:''
  datePinned.value=validBookingDate(query.date,today)
  hospital.value=query.hospital||''
  examType.value=query.type||''
  preferredView.value=['overview','cards'].includes(query.layout)?query.layout:''
  availableOnly.value=query.available==='1'
  rangeStart.value=today
  const target=filtered.value.find(s=>s.id===query.schedule)
  const day=validBookingDate(query.date,today)?query.date:''
  selectDate(target?.date||day||firstDate.value||filtered.value[0]?.date||today,false)
  if(query.schedule){
    if(target&&availability(target)==='available')selectedId.value=target.id
    else requestedMissing.value=unavailableMessage(target)
  }
},{immediate:true})

</script>

<template>
  <div class="appointment-booking" :class="{'has-selection':canBook}">
    <p v-if="requestedMissing" class="notice" role="status">{{requestedMissing}}</p>
    <div v-if="routeQuery.doctor" class="booking-doctor-context" aria-label="当前医生排班筛选"><UiIcon name="user" :size="16"/><span>正在查看 {{userName(requestedDoctor)}} 的体检排班</span><DoctorVisitStatus :doctor-id="requestedDoctor"/><button class="link-button" @click="reset">查看全部医生</button></div>
    <div class="booking-service-filters">
      <label v-if="!routeQuery.doctor" class="filter-field">校内科室<select v-model="hospital" @change="changeFilter" aria-label="校内科室"><option value="">全部科室</option><option v-for="h in state.hospitals.filter(h=>h.enabled&&h.kind==='campus')" :key="h.id" :value="h.id">{{h.name}}</option></select></label>
      <label class="filter-field">体检类型<select v-model="examType" @change="changeFilter" aria-label="体检类型"><option value="">全部体检类型</option><option v-for="t in availableTypes" :key="t.id" :value="t.id">{{t.name}}</option></select></label>
      <label v-if="!routeQuery.doctor" class="filter-field">接诊医生<select v-model="doctorFilter" @change="changeFilter" aria-label="接诊医生"><option value="">全部医生</option><option v-for="d in doctors" :key="d.id" :value="d.id">{{d.name}} · {{hospitalName(d.hospitalId)}}</option></select></label>
      <label class="filter-field">预约时段<select v-model="period" @change="changeFilter" aria-label="预约时段"><option value="">全天</option><option value="morning">上午 · 12 点前</option><option value="afternoon">下午 · 12 至 18 点</option><option value="evening">晚间 · 18 点起</option></select></label>
      <button v-if="!mobile||hospital||examType||period||doctorFilter" class="btn" type="button" @click="reset">重置选择</button>
      <p class="booking-filter-hint"><UiIcon name="shield" :size="16"/>仅展示已开放的体检安排</p>
    </div>

    <section v-if="project" class="booking-project" aria-label="体检项目详情">
      <strong>{{project.name}}</strong><span>约 {{project.duration}} 分钟</span>
      <p>{{project.description}}</p>
      <p v-if="project.preparation"><b>检前准备</b> {{project.preparation}}</p>
      <details v-if="project.serviceFlow"><summary>查看体检流程</summary><p>{{project.serviceFlow}}</p></details>
    </section>
    <p v-if="queryError" role="alert">{{queryError}} <button class="link-button" @click="retry++">重新查询</button></p>
    <section class="booking-date-section" aria-labelledby="booking-date-title">
      <div class="booking-section-heading"><div class="booking-step-title"><span class="booking-step-number">1</span><div><h2 id="booking-date-title">选择日期</h2><p>先选一天，再比较不同科室、项目的空余时段。</p></div></div><label class="booking-date-input"><span>更多日期</span><input type="date" :value="selectedDate" :min="today" max="9999-12-25" aria-label="体检日期" @change="dateChanged"/></label></div>
      <div class="booking-date-toolbar"><span>{{rangeLabel}}</span><div><button type="button" class="link-button" :disabled="!firstDate" @click="nearest">最近可约</button><button type="button" class="icon-button" aria-label="前七天" :disabled="rangeStart<=today" @click="shiftRange(-7)"><UiIcon name="chevron" :size="16" style="transform:rotate(180deg)"/></button><button type="button" class="icon-button" aria-label="后七天" :disabled="addDays(rangeStart,6)>=lastDate" @click="shiftRange(7)"><UiIcon name="chevron" :size="16"/></button></div></div>
      <div class="booking-date-grid" role="group" aria-label="选择预约日期">
        <button v-for="day in days" :key="day.date" type="button" class="booking-date-card" :class="{selected:selectedDate===day.date,unavailable:day.full}" :data-date="day.date" :aria-label="`选择日期 ${day.date}，${day.label}`" :aria-pressed="selectedDate===day.date" :disabled="!day.slots.length" @click="datePinned=true;selectDate(day.date)"><span class="booking-day-week">{{day.week}}</span><strong>{{day.day}}</strong><span class="booking-day-month">{{Number(day.date.slice(5,7))}}月</span><span class="booking-day-status">{{mobile?(day.available?'可约':day.label==='已预约'?'已约':day.label==='已完成'?'已检':day.label==='已满额'?'已满':day.label==='时间冲突'?'冲突':'—'):day.label}}</span></button>
      </div>
    </section>

    <div class="booking-body">
      <section class="booking-slot-section" aria-labelledby="booking-time-title">
        <div class="booking-section-heading"><div class="booking-step-title"><span class="booking-step-number">2</span><div><h2 id="booking-time-title">选择时间段</h2><p v-if="selectedDate">{{dateLabel(selectedDate)}} · {{weekday(selectedDate)}}<span v-if="daySlots.length">，共 {{daySlots.length}} 个时段</span></p><p v-else>选择日期后，将展示当天的体检安排。</p></div></div></div>
        <section v-if="dayAppointments.length" class="existing-visits" aria-label="当天已有预约">
          <div v-for="a in dayAppointments" :key="a.id">
            <span><strong>已有预约 · {{a.status}}</strong>{{appointmentLabel(a)}}</span>
            <button type="button" class="btn btn-small" @click="navigate('appointments',{appointment:a.id})">查看安排<UiIcon name="chevron" :size="14"/></button>
          </div>
        </section>
        <div class="booking-view-toolbar">
          <div class="booking-view-switch" role="group" aria-label="时段展示方式"><button type="button" :aria-pressed="view==='overview'" :class="{active:view==='overview'}" @click="preferredView='overview';remember()"><UiIcon name="grid" :size="14"/>时段总览</button><button type="button" :aria-pressed="view==='cards'" :class="{active:view==='cards'}" @click="preferredView='cards';remember()"><UiIcon name="calendar" :size="14"/>时段卡片</button></div>
          <label class="booking-available-only"><input v-model="availableOnly" @change="remember" type="checkbox"/>只看可约<span>{{availableCount}}</span></label>
        </div>
        <div v-if="!displayedSlots.length" class="booking-no-slots"><UiIcon name="calendar" :size="34"/><h3>{{daySlots.length?'当天暂无可预约名额':filtered.length?'这一天暂无可预约时段':'暂无符合条件的体检安排'}}</h3><p>{{daySlots.length?'可以查看其他日期，或显示全部时段了解预约情况。':filtered.length?'试试上方带有时段标记的日期。':'可以更换科室或体检类型，或稍后再来查看。'}}</p><button v-if="availableOnly&&daySlots.length" class="btn btn-soft" type="button" @click="availableOnly=false;remember()">显示全部时段</button><button v-else-if="firstDate" class="btn btn-soft" type="button" @click="nearest">查看最近可约日期</button><button v-else class="btn" type="button" @click="reset">重置筛选条件</button></div>
        <template v-else-if="view==='overview'">
          <div class="booking-board-scroll" role="region" aria-label="科室与体检时段总览" tabindex="0">
            <table class="booking-board"><caption class="booking-board-caption">{{selectedDate}} {{weekday(selectedDate)}}体检时段，选择可约单元格后在右侧核对</caption><thead><tr><th scope="col">科室 / 体检项目</th><th v-for="time in board.times" :key="time" scope="col">{{time}}</th></tr></thead><tbody><tr v-for="row in board.rows" :key="row.key"><th scope="row"><strong>{{typeName(row.typeId)}}</strong><span>{{hospitalName(row.hospitalId)}}</span><small>{{row.doctorId?userName(row.doctorId):'本院医生协作接待'}}</small><small v-if="attendance.has(row.doctorId)" class="slot-duty" :class="{on:attendance.get(row.doctorId).onDuty}">{{dutyText(row.doctorId)}}</small><small v-if="row.location">{{row.location}}</small></th><td v-for="(slots,index) in row.cells" :key="board.times[index]"><span v-if="!slots.length" class="booking-unassigned">暂无排班</span><button v-for="slot in slots" :key="slot.id" type="button" class="booking-grid-slot" :class="[availability(slot),{selected:selectedId===slot.id}]" :data-schedule-id="slot.id" :aria-label="`${slot.start}–${slot.end}，${hospitalName(slot.hospitalId)}，${typeName(slot.typeId)}，${statusText(slot)}`" :aria-pressed="selectedId===slot.id" :disabled="availability(slot)!=='available'" @click="choose(slot)"><UiIcon v-if="selectedId===slot.id" name="check" :size="15"/><strong>{{selectedId===slot.id?'已选择':statusText(slot)}}</strong><small>{{selectedId===slot.id?statusText(slot):availability(slot)==='available'?'共 '+slot.capacity+' 个名额':slot.start.slice(0,5)+'–'+slot.end.slice(0,5)}}</small><meter v-if="availability(slot)==='available'" class="booking-quota" :max="slot.capacity" :value="remaining(slot)" :aria-label="'剩余名额 '+remaining(slot)+' / '+slot.capacity"></meter></button></td></tr></tbody></table>
          </div>
          <div class="booking-board-legend"><span class="available">可约</span><span class="selected">已选择</span><span class="booked">本人已预约</span><span class="unavailable">满额 / 已结束 / 时间冲突</span><small>空白时段表示暂无排班</small></div>
          <p class="booking-board-mobile-hint"><UiIcon name="arrow" :size="13"/>左右滑动查看其他时段；也可切换为时段卡片。</p>
        </template>
        <template v-else>
        <div v-for="group in groups" :key="group.name" class="booking-time-group">
          <h3><UiIcon :name="group.icon" :size="16"/>{{group.name}}<span>{{group.slots.length}} 个时段</span></h3>
          <div class="booking-slot-grid">
            <button v-for="slot in group.slots" :key="slot.id" type="button" class="booking-slot-card" :class="[availability(slot),{selected:selectedId===slot.id}]" :data-schedule-id="slot.id" :aria-label="`${slot.start}–${slot.end}，${hospitalName(slot.hospitalId)}，${typeName(slot.typeId)}，${statusText(slot)}`" :aria-pressed="selectedId===slot.id" :disabled="availability(slot)!=='available'" @click="choose(slot)">
              <div class="booking-slot-time"><strong>{{slot.start.slice(0,5)}}<span>–</span>{{slot.end.slice(0,5)}}</strong><UiIcon v-if="selectedId===slot.id" name="check" :size="19"/></div>
              <span class="booking-slot-hospital">{{hospitalName(slot.hospitalId)}}</span><span class="booking-slot-type">{{typeName(slot.typeId)}}</span>
              <span v-if="mobile && (slot.doctorId || slot.checkinLocation)" class="h5-slot-context"><span v-if="slot.doctorId">{{userName(slot.doctorId)}}</span><span v-if="slot.checkinLocation">{{slot.checkinLocation}}</span></span>
              <small v-if="!mobile" class="booking-slot-info">{{slot.doctorName||(slot.doctorId?userName(slot.doctorId):'本院医生协作接待')}} · {{slot.checkinLocation||state.hospitals.find(h=>h.id===slot.hospitalId)?.address}}</small>
              <small v-if="attendance.has(slot.doctorId)" class="slot-duty" :class="{on:attendance.get(slot.doctorId).onDuty}">{{dutyText(slot.doctorId)}}</small>
              <span class="booking-slot-status">{{statusText(slot)}}</span>
              <meter v-if="availability(slot)==='available'" class="booking-quota" :max="slot.capacity" :value="remaining(slot)" :aria-label="'剩余名额 '+remaining(slot)+' / '+slot.capacity"></meter>
            </button>
          </div>
        </div>
        </template>
      </section>

      <aside class="booking-selection" aria-label="预约确认信息">
        <div class="booking-selection-heading"><UiIcon name="calendar" :size="20"/><h2>本次预约</h2></div>
        <div v-if="canBook" class="booking-selection-details" aria-live="polite"><strong>{{hospitalName(selected.hospitalId)}}</strong><p>{{typeName(selected.typeId)}}</p><dl><dt>体检日期</dt><dd>{{selected.date}}<small>{{weekday(selected.date)}}</small></dd><dt>时间段</dt><dd class="booking-selection-time">{{selected.start.slice(0,5)}}–{{selected.end.slice(0,5)}}</dd><dt>负责医生</dt><dd>{{selected.doctorId?userName(selected.doctorId):'本院体检医生协作接待'}}</dd><dt>报到地点</dt><dd>{{selected.checkinLocation||state.hospitals.find(h=>h.id===selected.hospitalId)?.address||'请联系医院确认'}}</dd><dt>剩余名额</dt><dd>{{remaining(selected)}} 个</dd></dl><p v-if="typeInfo?.preparation" class="booking-preparation"><UiIcon name="info" :size="15"/>{{typeInfo.preparation}}</p></div>
        <div v-else class="booking-selection-empty"><UiIcon name="clock" :size="30"/><strong>请选择一个时间段</strong><p v-if="selectedDate">已选 {{dateLabel(selectedDate)}}，点击可预约时段继续。</p><p v-else>选好日期和时间段后，在这里核对预约信息。</p></div>
        <div v-if="canBook&&selected.doctorId" class="booking-selected-visit"><DoctorVisitStatus :doctor-id="selected.doctorId"/></div>
        <button class="btn btn-primary booking-confirm" type="button" :disabled="!canBook" @click="book">确认预约<UiIcon name="arrow" :size="16"/></button>
        <p class="booking-confirm-note">提交后可在“我的预约”查看确认进度。</p>
      </aside>
    </div>
    <details v-if="canBook" class="booking-guide-preview"><summary>查看完整地点、准备要求与体检流程</summary><CheckupGuide :schedule="selected" preview/></details>
    <div v-if="canBook" class="booking-mobile-confirm" aria-label="手机预约核对"><div><strong>{{dateLabel(selected.date)}} {{selected.start.slice(0,5)}}–{{selected.end.slice(0,5)}}</strong><span>{{typeName(selected.typeId)}}{{selected.doctorId?' · '+userName(selected.doctorId):''}}</span></div><button class="btn btn-primary" type="button" @click="book">核对预约<UiIcon name="arrow" :size="14"/></button></div>
  </div>
</template>

<style scoped>
.existing-visits{margin:0 0 14px;padding:0 14px;border-radius:12px;background:#eef5ff;color:#2b4f78;font-size:13px;line-height:1.6}
.existing-visits>div{display:flex;gap:12px;justify-content:space-between;align-items:center;padding:11px 0}
.existing-visits>div+div{border-top:1px solid #d9e6f5}
.existing-visits strong{display:block;color:#183b68}
.existing-visits button{flex:none;min-height:38px}
.booking-grid-slot.conflict,.booking-slot-card.conflict .booking-slot-status{background:#fff5e8;color:#945316;border-color:#efd9b9}
</style>
