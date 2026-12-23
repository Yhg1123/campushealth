<script setup>
// 【前端】【体检预约】学生按科室、医生及日期选择时段，核对余号后提交预约。
import { computed, ref, watch } from 'vue'
import CheckupGuide from './CheckupGuide.vue'
import UiIcon from './UiIcon.vue'
import DoctorVisitStatus from './DoctorVisitStatus.vue'
import { state, hospitalName, typeName, userName, routeQuery, navigate, replacePageQuery } from '../store'
import { addDays, dateLabel, weekday, remaining, schedulePeriod, slotState, overlappingAppointment, validBookingDate } from '../booking-utils.mjs'
import { buildBookingBoard } from '../booking-board.mjs'

const props = defineProps({ schedules: {type:Array,default:()=>[]}, appointments: {type:Array,default:()=>[]}, today: String, mobile: Boolean })
const emit = defineEmits(['book'])
const period = ref(''), hospital = ref(''), examType = ref(''), selectedDate = ref(''), selectedId = ref(''), rangeStart = ref(props.today)
const requestedMissing=ref('')
const preferredView = ref(''), availableOnly = ref(false)
const view = computed(() => preferredView.value || (props.mobile ? 'cards' : 'overview'))
// 【前端】功能模块 · 体检项目与医生排班查询功能实现
const requestedDoctor=ref(''), mode=ref(''), teamName=ref('')
const teamOptions=computed(()=>[...new Set(props.schedules.filter(s=>s.team&&(!hospital.value||hospital.value===s.hospitalId)).map(s=>s.team.name))])
const byMode=computed(()=>props.schedules.filter(s=>mode.value==='team'?s.team&&(!teamName.value||s.team.name===teamName.value):mode.value==='doctor'?!s.team:true))
function changeMode(next){
  mode.value=next
  teamName.value=''
  requestedDoctor.value=''
  changeFilter()
}
const doctors=computed(()=>{
  const assigned=new Set(byMode.value.map(s=>s.doctorId))
  return state.users.filter(u=>u.role==='医生'&&u.enabled&&(!hospital.value||hospital.value===u.hospitalId)
    &&(assigned.has(u.id)||u.id===requestedDoctor.value))
})
const doctorSlots=computed(()=>byMode.value.filter(s=>!requestedDoctor.value||s.doctorId===requestedDoctor.value))
// 【前端】【体检项目】按医生和时段筛出当前可以选择的体检类型。
const availableTypes = computed(() => state.examTypes.filter(t=>t.enabled&&(!hospital.value||doctorSlots.value.some(s=>s.hospitalId===hospital.value&&s.typeId===t.id))))
const filtered = computed(() => doctorSlots.value.filter(s => (!period.value||schedulePeriod(s.start)===period.value) && (!hospital.value || s.hospitalId===hospital.value) && (!examType.value || s.typeId===examType.value)))
const availability = s => slotState(s,props.appointments,props.today,state.serverTime || '')
const dateMap = computed(() => {
  const map = new Map()
  for (const slot of filtered.value) { if (!map.has(slot.date)) map.set(slot.date,[]); map.get(slot.date).push(slot) }
  return map
})
const firstDate = computed(() => filtered.value.find(s=>availability(s)==='available')?.date || '')
// 【前端】功能模块 · 医生到岗与预约可视化功能完善
const days = computed(() => Array.from({length:7},(_,i)=>{
  const date=addDays(rangeStart.value,i),slots=dateMap.value.get(date)||[],available=slots.filter(s=>availability(s)==='available').length
  const label=available?`${available}个时段`:slots.some(s=>availability(s)==='booked')?'已预约':slots.some(s=>availability(s)==='completed')?'已完成':slots.some(s=>availability(s)==='full')?'已满额':slots.some(s=>availability(s)==='conflict')?'时间冲突':slots.length?'已结束':'暂无时段'
  return {date,slots,available,label,day:Number(date.slice(8)),week:date===props.today?'今天':weekday(date),full:!available&&slots.length>0}
}))
const daySlots = computed(() => filtered.value.filter(s=>s.date===selectedDate.value))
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
  return !a.isSimulated && slot?.date===selectedDate.value &&
    daySlots.value.some(s=>s.id===a.scheduleId || overlappingAppointment(s,[a]))
}))
function appointmentLabel(a){
  const slot=a.slot||a.guide
  return slot.start.slice(0,5)+'–'+slot.end.slice(0,5)+' '+(slot.typeName||typeName(slot.typeId))
}

// 只有明确操作才更新地址，避免工作台轮询覆盖选择或制造多余历史记录。
let savedQuery
// 【前端】【体检预约】切换日期与筛选项时保留可恢复的选择，便于从详情返回。
function remember(){
  replacePageQuery('appointments',{
    mode:mode.value,team:teamName.value,doctor:requestedDoctor.value,hospital:hospital.value,type:examType.value,
    period:period.value,date:selectedDate.value,schedule:selectedId.value,layout:preferredView.value,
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
  selectDate(value)
}
function nearest(){if(firstDate.value)selectDate(firstDate.value)}
function shiftRange(delta) {
  const next=addDays(rangeStart.value,delta)
  rangeStart.value=next<props.today?props.today:next
  selectDate((days.value.find(d=>d.available)||days.value.find(d=>d.slots.length)||days.value[0]).date)
}
function changeHospital(){
  if(!teamOptions.value.includes(teamName.value))teamName.value=''
  if(!doctors.value.some(d=>d.id===requestedDoctor.value))requestedDoctor.value=''
  changeFilter()
}
function changeFilter(){
  if(!availableTypes.value.some(t=>t.id===examType.value))examType.value=''
  rangeStart.value=props.today
  selectDate(firstDate.value||filtered.value[0]?.date||props.today)
}
function reset(){
  mode.value='';teamName.value='';requestedDoctor.value='';hospital.value='';examType.value='';period.value='';availableOnly.value=false;preferredView.value=''
  replacePageQuery('appointments',{})
  rangeStart.value=props.today
  selectDate(firstDate.value||filtered.value[0]?.date||props.today,false)
}
// 【前端】功能模块 · 学生在线体检预约功能开发
// 【前端】【体检预约】选择时段与最终提交分开，核对前不占用名额。
function choose(slot){
  if(availability(slot)!=='available')return
  selectedId.value=slot.id
  requestedMissing.value=''
  remember()
}
// 【前端】 【体检预约】学生确认可约时段后触发 book，父页面负责最终提交。
function book(){if(canBook.value)emit('book',selected.value)}
function statusText(slot){
  return {available:`余 ${remaining(slot)} 个名额`,completed:'已完成',booked:'已预约',conflict:'时间冲突',full:'已满额',ended:'已结束',closed:'已关闭'}[availability(slot)]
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
  period.value=['morning','afternoon','evening'].includes(query.period)?query.period:''
  mode.value=['doctor','team'].includes(query.mode)?query.mode:''
  teamName.value=mode.value==='team'?query.team||'':''
  requestedDoctor.value=mode.value==='team'?'':query.doctor||''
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
    <div class="booking-modes" role="group" aria-label="预约方式">
      <button v-for="[id,label] in [['','全部排班'],['doctor','按负责医生'],['team','按体检组']]" :key="id" type="button"
        :aria-pressed="mode===id" @click="changeMode(id)">{{label}}</button>
    </div>
    <p v-if="mode==='team'" class="team-hint">{{teamOptions.length?'一次预约包含组内全部检查，展开体检流程可查看医生分工。':hospital?'当前科室暂无开放的体检组，可以切换科室或按负责医生预约。':'目前暂无开放的体检组，可以先查看负责医生的排班。'}}</p>
    <div v-if="requestedDoctor" class="booking-doctor-context" aria-label="当前医生排班筛选"><UiIcon name="user" :size="16"/><span>正在查看 {{userName(requestedDoctor)}} 的体检排班</span><DoctorVisitStatus :doctor-id="requestedDoctor"/><button class="link-button" @click="requestedDoctor='';changeFilter()">查看全部医生</button></div>
    <div class="booking-service-filters">
      <label class="filter-field">校内科室<select v-model="hospital" @change="changeHospital" aria-label="校内科室"><option value="">全部科室</option><option v-for="h in state.hospitals.filter(h=>h.enabled&&h.kind==='campus')" :key="h.id" :value="h.id">{{h.name}}</option></select></label>
      <label v-if="mode==='team'" class="filter-field">体检组<select v-model="teamName" aria-label="体检组" @change="changeFilter">
        <option value="">全部体检组</option>
        <option v-for="name in teamOptions" :key="name" :value="name">{{name}}</option>
      </select></label>
      <label v-else class="filter-field">负责医生<select v-model="requestedDoctor" aria-label="负责医生" @change="changeFilter">
        <option value="">全部医生</option>
        <option v-for="d in doctors" :key="d.id" :value="d.id">{{d.name}}{{hospital?'':' · '+hospitalName(d.hospitalId)}}</option>
      </select></label>
      <label class="filter-field">体检类型<select v-model="examType" @change="changeFilter" aria-label="体检类型"><option value="">全部体检类型</option><option v-for="t in availableTypes" :key="t.id" :value="t.id">{{t.name}}</option></select></label>
      <label class="filter-field">体检时段<select v-model="period" aria-label="体检时段" @change="selectDate(selectedDate)"><option value="">全部时段</option><option value="morning">上午</option><option value="afternoon">下午</option><option value="evening">晚间</option></select></label>
      <button v-if="!mobile||mode||hospital||requestedDoctor||examType||period" class="btn" type="button" @click="reset">重置选择</button>
      <p class="booking-filter-hint"><UiIcon name="shield" :size="16"/>仅展示已开放的体检安排</p>
    </div>

    <section class="booking-date-section" aria-labelledby="booking-date-title">
      <div class="booking-section-heading"><div class="booking-step-title"><span class="booking-step-number">1</span><div><h2 id="booking-date-title">选择日期</h2><p>先选一天，再比较不同科室、项目的空余时段。</p></div></div><label class="booking-date-input"><span>更多日期</span><input type="date" :value="selectedDate" :min="today" max="9999-12-25" aria-label="体检日期" @change="dateChanged"/></label></div>
      <div class="booking-date-toolbar"><span>{{rangeLabel}}</span><div><button type="button" class="link-button" :disabled="!firstDate" @click="nearest">最近可约</button><button type="button" class="icon-button" aria-label="前七天" :disabled="rangeStart<=today" @click="shiftRange(-7)"><UiIcon name="chevron" :size="16" style="transform:rotate(180deg)"/></button><button type="button" class="icon-button" aria-label="后七天" :disabled="addDays(rangeStart,6)>=lastDate" @click="shiftRange(7)"><UiIcon name="chevron" :size="16"/></button></div></div>
      <div class="booking-date-grid" role="group" aria-label="选择预约日期">
        <button v-for="day in days" :key="day.date" type="button" class="booking-date-card" :class="{selected:selectedDate===day.date,unavailable:day.full}" :data-date="day.date" :aria-label="`选择日期 ${day.date}，${day.label}`" :aria-pressed="selectedDate===day.date" :disabled="!day.slots.length" @click="selectDate(day.date)"><span class="booking-day-week">{{day.week}}</span><strong>{{day.day}}</strong><span class="booking-day-month">{{Number(day.date.slice(5,7))}}月</span><span class="booking-day-status">{{mobile?(day.available?'可约':day.label==='已预约'?'已约':day.label==='已满额'?'已满':day.label==='时间冲突'?'冲突':'—'):day.label}}</span></button>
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
            <table class="booking-board"><caption class="booking-board-caption">{{selectedDate}} {{weekday(selectedDate)}}体检时段，选择可约单元格后在右侧核对</caption><thead><tr><th scope="col">科室 / 体检项目</th><th v-for="time in board.times" :key="time" scope="col">{{time}}</th></tr></thead><tbody><tr v-for="row in board.rows" :key="row.key"><th scope="row"><strong>{{typeName(row.typeId)}}</strong><span>{{hospitalName(row.hospitalId)}}</span><small v-if="row.teamName">{{row.teamName}} · 组长 {{userName(row.doctorId)}}</small><small v-else>{{row.doctorId?userName(row.doctorId):'本院医生协作接待'}}</small><small v-if="row.location">{{row.location}}</small></th><td v-for="(slots,index) in row.cells" :key="board.times[index]"><span v-if="!slots.length" class="booking-unassigned">暂无排班</span><button v-for="slot in slots" :key="slot.id" type="button" class="booking-grid-slot" :class="[availability(slot),{selected:selectedId===slot.id}]" :data-schedule-id="slot.id" :aria-label="`${slot.start}–${slot.end}，${hospitalName(slot.hospitalId)}，${typeName(slot.typeId)}，${slot.team?.name||userName(slot.doctorId)}，${statusText(slot)}`" :aria-pressed="selectedId===slot.id" :disabled="availability(slot)!=='available'" @click="choose(slot)"><UiIcon v-if="selectedId===slot.id" name="check" :size="15"/><strong>{{selectedId===slot.id?'已选择':statusText(slot)}}</strong><small>{{selectedId===slot.id?statusText(slot):availability(slot)==='available'?'点击选择此时段':slot.start.slice(0,5)+'–'+slot.end.slice(0,5)}}</small></button></td></tr></tbody></table>
          </div>
          <div class="booking-board-legend"><span class="available">可约</span><span class="selected">已选择</span><span class="booked">本人已预约</span><span class="unavailable">满额 / 已结束 / 时间冲突</span><small>空白时段表示暂无排班</small></div>
          <p class="booking-board-mobile-hint"><UiIcon name="arrow" :size="13"/>左右滑动查看其他时段；也可切换为时段卡片。</p>
        </template>
        <template v-else>
        <div v-for="group in groups" :key="group.name" class="booking-time-group">
          <h3><UiIcon :name="group.icon" :size="16"/>{{group.name}}<span>{{group.slots.length}} 个时段</span></h3>
          <div class="booking-slot-grid">
            <button v-for="slot in group.slots" :key="slot.id" type="button" class="booking-slot-card" :class="[availability(slot),{selected:selectedId===slot.id}]" :data-schedule-id="slot.id" :aria-label="`${slot.start}–${slot.end}，${hospitalName(slot.hospitalId)}，${typeName(slot.typeId)}，${slot.team?.name||userName(slot.doctorId)}，${statusText(slot)}`" :aria-pressed="selectedId===slot.id" :disabled="availability(slot)!=='available'" @click="choose(slot)">
              <div class="booking-slot-time"><strong>{{slot.start.slice(0,5)}}<span>–</span>{{slot.end.slice(0,5)}}</strong><UiIcon v-if="selectedId===slot.id" name="check" :size="19"/></div>
              <span class="booking-slot-hospital">{{hospitalName(slot.hospitalId)}}</span><span class="booking-slot-type">{{typeName(slot.typeId)}}</span>
              <span class="team-label" v-if="slot.team">{{slot.team.name}} · {{slot.team.members.length}} 位医生</span>
              <span v-if="mobile && (slot.doctorId || slot.checkinLocation)" class="h5-slot-context"><span v-if="slot.doctorId">{{userName(slot.doctorId)}}</span><span v-if="slot.checkinLocation">{{slot.checkinLocation}}</span></span>
              <span class="booking-slot-status">{{statusText(slot)}}</span>
            </button>
          </div>
        </div>
        </template>
      </section>

      <aside class="booking-selection" aria-label="预约确认信息">
        <div class="booking-selection-heading"><UiIcon name="calendar" :size="20"/><h2>本次预约</h2></div>
        <div v-if="canBook" class="booking-selection-details" aria-live="polite"><strong>{{hospitalName(selected.hospitalId)}}</strong><p>{{typeName(selected.typeId)}}</p><dl><dt>体检日期</dt><dd>{{selected.date}}<small>{{weekday(selected.date)}}</small></dd><dt>时间段</dt><dd class="booking-selection-time">{{selected.start.slice(0,5)}}–{{selected.end.slice(0,5)}}</dd><template v-if="selected.team"><dt>体检组</dt><dd>{{selected.team.name}} · {{selected.team.members.length}} 位医生</dd></template><dt>{{selected.team?'组长':'负责医生'}}</dt><dd>{{selected.doctorId?userName(selected.doctorId):'本院体检医生协作接待'}}</dd><dt>报到地点</dt><dd>{{selected.checkinLocation||state.hospitals.find(h=>h.id===selected.hospitalId)?.address||'请联系医院确认'}}</dd><dt>剩余名额</dt><dd>{{remaining(selected)}} 个</dd></dl><p v-if="typeInfo?.preparation" class="booking-preparation"><UiIcon name="info" :size="15"/>{{typeInfo.preparation}}</p></div>
        <div v-else class="booking-selection-empty"><UiIcon name="clock" :size="30"/><strong>请选择一个时间段</strong><p v-if="selectedDate">已选 {{dateLabel(selectedDate)}}，点击可预约时段继续。</p><p v-else>选好日期和时间段后，在这里核对预约信息。</p></div>
        <div v-if="canBook&&selected.doctorId" class="booking-selected-visit"><DoctorVisitStatus :doctor-id="selected.doctorId"/></div>
        <button class="btn btn-primary booking-confirm" type="button" :disabled="!canBook" @click="book">确认预约<UiIcon name="arrow" :size="16"/></button>
        <p class="booking-confirm-note">提交后可在“我的预约”查看确认进度。</p>
      </aside>
    </div>
    <details v-if="canBook" class="booking-guide-preview"><summary>{{selected.team?'查看组内分工、报到地点与体检流程':'查看完整地点、准备要求与体检流程'}}</summary><CheckupGuide :schedule="selected" preview/></details>
    <div v-if="canBook" class="booking-mobile-confirm" aria-label="手机预约核对"><div><strong>{{dateLabel(selected.date)}} {{selected.start.slice(0,5)}}–{{selected.end.slice(0,5)}}</strong><span>{{typeName(selected.typeId)}}{{selected.team?' · '+selected.team.name:selected.doctorId?' · '+userName(selected.doctorId):''}}</span></div><button class="btn btn-primary" type="button" @click="book">核对预约<UiIcon name="arrow" :size="14"/></button></div>
  </div>
</template>

<style scoped>
.team-hint{font-size:13px;line-height:1.6;color:#4e6587;margin:0 0 12px}
.booking-modes{display:flex;gap:4px;margin:0 0 12px;flex-wrap:wrap}
.booking-modes button{border:1px solid #dce5f4;background:white;color:#496185;border-radius:8px;padding:9px 13px;font:inherit;font-size:14px}
.booking-modes button[aria-pressed=true]{color:#165cd3;border-color:#9dbfff;background:#eaf2ff;font-weight:600}
.team-label{display:block;color:#1558bd;font-weight:600;font-size:13px;overflow-wrap:anywhere}
@media(max-width:560px){.booking-modes button{flex:1;font-size:13px;padding:10px 3px}}
.booking-service-filters .filter-field {flex:1 1 145px;min-width:0}
.booking-service-filters .filter-field select {min-width:0;text-overflow:ellipsis}
@media(max-width:760px){
  .booking-service-filters .filter-field {flex:1 1 calc(50% - 6px);max-width:calc(50% - 4px)}
}
.existing-visits{margin:0 0 14px;padding:0 14px;border-radius:12px;background:#eef5ff;color:#2b4f78;font-size:13px;line-height:1.6}
.existing-visits>div{display:flex;gap:12px;justify-content:space-between;align-items:center;padding:11px 0}
.existing-visits>div+div{border-top:1px solid #d9e6f5}
.existing-visits strong{display:block;color:#183b68}
.existing-visits button{flex:none;min-height:38px}
.booking-grid-slot.conflict,.booking-slot-card.conflict .booking-slot-status{background:#fff5e8;color:#945316;border-color:#efd9b9}
</style>
