<script setup>
import { computed, ref, watch } from 'vue'
import CheckupGuide from './CheckupGuide.vue'
import UiIcon from './UiIcon.vue'
import { state, hospitalName, typeName, userName } from '../store'
import { addDays, dateLabel, weekday, remaining, slotState } from '../booking-utils.mjs'

const props = defineProps({ schedules: {type:Array,default:()=>[]}, appointments: {type:Array,default:()=>[]}, today: String })
const emit = defineEmits(['book'])
const hospital = ref(''), examType = ref(''), selectedDate = ref(''), selectedId = ref(''), rangeStart = ref(props.today)
const filtered = computed(() => props.schedules.filter(s => (!hospital.value || s.hospitalId===hospital.value) && (!examType.value || s.typeId===examType.value)))
const availability = s => slotState(s,props.appointments,props.today,state.serverTime || '')
const dateMap = computed(() => {
  const map = new Map()
  for (const slot of filtered.value) { if (!map.has(slot.date)) map.set(slot.date,[]); map.get(slot.date).push(slot) }
  return map
})
const firstDate = computed(() => filtered.value.find(s=>availability(s)==='available')?.date || filtered.value[0]?.date || '')
const days = computed(() => Array.from({length:7},(_,i)=>{
  const date=addDays(rangeStart.value,i),slots=dateMap.value.get(date)||[],available=slots.filter(s=>availability(s)==='available').length
  const label=available?`${available}个时段`:slots.some(s=>availability(s)==='booked')?'已预约':slots.some(s=>availability(s)==='full')?'已满额':slots.length?'已结束':'暂无时段'
  return {date,slots,available,label,day:Number(date.slice(8)),week:date===props.today?'今天':weekday(date),full:!available&&slots.length>0}
}))
const daySlots = computed(() => filtered.value.filter(s=>s.date===selectedDate.value))
const groups = computed(() => [
  {name:'上午',icon:'clock',slots:daySlots.value.filter(s=>s.start<'12:00')},
  {name:'下午',icon:'clock',slots:daySlots.value.filter(s=>s.start>='12:00'&&s.start<'18:00')},
  {name:'晚间',icon:'clock',slots:daySlots.value.filter(s=>s.start>='18:00')}
].filter(group=>group.slots.length))
const selected = computed(() => daySlots.value.find(s=>s.id===selectedId.value))
const canBook = computed(() => selected.value && availability(selected.value)==='available')
const lastDate = computed(() => filtered.value.at(-1)?.date || props.today)
const typeInfo = computed(() => state.examTypes.find(t=>t.id===selected.value?.typeId))
const rangeLabel = computed(() => `${dateLabel(rangeStart.value)} — ${dateLabel(addDays(rangeStart.value,6))}`)

function selectDate(date) {
  if (date && date < props.today) return
  selectedDate.value=date;selectedId.value=''
  if (date && (date<rangeStart.value || date>addDays(rangeStart.value,6))) rangeStart.value=date
}
function dateChanged(event) {
  const value=event.target.value
  if(value && value<props.today) { event.target.value=selectedDate.value;return }
  selectDate(value)
}
function nearest() { if(firstDate.value) selectDate(firstDate.value) }
function shiftRange(delta) {
  const next=addDays(rangeStart.value,delta)
  rangeStart.value=next<props.today?props.today:next
}
function reset() { hospital.value='';examType.value='';selectedId.value='';rangeStart.value=props.today;nearest() }
function choose(slot) { if(availability(slot)==='available')selectedId.value=slot.id }
function book() { if(canBook.value)emit('book',selected.value) }
function statusText(slot) { return {available:`余 ${remaining(slot)} 个名额`,booked:'已预约',full:'已满额',ended:'已结束',closed:'已关闭'}[availability(slot)] }
watch([hospital,examType],()=>{selectedId.value='';rangeStart.value=props.today;selectedDate.value='';nearest()})
watch([filtered,()=>props.appointments,()=>state.serverTime],()=>{
  if(!selectedDate.value)nearest()
  if(selectedId.value&&(!selected.value||availability(selected.value)!=='available'))selectedId.value=''
},{deep:true,immediate:true})
watch(()=>props.today,()=>{rangeStart.value=props.today;selectedDate.value='';selectedId.value='';nearest()})
</script>

<template>
  <div class="appointment-booking">
    <div class="booking-service-filters">
      <label class="filter-field">校内科室<select v-model="hospital" aria-label="校内科室"><option value="">全部科室</option><option v-for="h in state.hospitals.filter(h=>h.enabled&&h.kind==='campus')" :key="h.id" :value="h.id">{{h.name}}</option></select></label>
      <label class="filter-field">体检类型<select v-model="examType" aria-label="体检类型"><option value="">全部体检类型</option><option v-for="t in state.examTypes.filter(t=>t.enabled)" :key="t.id" :value="t.id">{{t.name}}</option></select></label>
      <button class="btn" type="button" @click="reset">重置选择</button>
      <p class="booking-filter-hint"><UiIcon name="shield" :size="16"/>仅展示已开放的体检安排</p>
    </div>

    <section class="booking-date-section" aria-labelledby="booking-date-title">
      <div class="booking-section-heading"><div class="booking-step-title"><span class="booking-step-number">1</span><div><h2 id="booking-date-title">选择日期</h2><p>先选一天，再查看当天可预约的时间段。</p></div></div><label class="booking-date-input">更多日期<input type="date" :value="selectedDate" :min="today" aria-label="体检日期" @change="dateChanged"/></label></div>
      <div class="booking-date-toolbar"><span>{{rangeLabel}}</span><div><button type="button" class="link-button" :disabled="!firstDate" @click="nearest">最近可约</button><button type="button" class="icon-button" aria-label="前七天" :disabled="rangeStart<=today" @click="shiftRange(-7)"><UiIcon name="chevron" :size="16" style="transform:rotate(180deg)"/></button><button type="button" class="icon-button" aria-label="后七天" :disabled="addDays(rangeStart,6)>=lastDate" @click="shiftRange(7)"><UiIcon name="chevron" :size="16"/></button></div></div>
      <div class="booking-date-grid" role="group" aria-label="选择预约日期">
        <button v-for="day in days" :key="day.date" type="button" class="booking-date-card" :class="{selected:selectedDate===day.date,unavailable:day.full}" :data-date="day.date" :aria-label="`选择日期 ${day.date}，${day.label}`" :aria-pressed="selectedDate===day.date" :disabled="!day.slots.length" @click="selectDate(day.date)"><span class="booking-day-week">{{day.week}}</span><strong>{{day.day}}</strong><span class="booking-day-month">{{Number(day.date.slice(5,7))}}月</span><span class="booking-day-status">{{day.label}}</span></button>
      </div>
    </section>

    <div class="booking-body">
      <section class="booking-slot-section" aria-labelledby="booking-time-title">
        <div class="booking-section-heading"><div class="booking-step-title"><span class="booking-step-number">2</span><div><h2 id="booking-time-title">选择时间段</h2><p v-if="selectedDate">{{dateLabel(selectedDate)}} · {{weekday(selectedDate)}}<span v-if="daySlots.length">，共 {{daySlots.length}} 个时段</span></p><p v-else>选择日期后，将展示当天的体检安排。</p></div></div></div>
        <div v-if="!daySlots.length" class="booking-no-slots"><UiIcon name="calendar" :size="34"/><h3>{{filtered.length?'这一天暂无可预约时段':'暂无符合条件的体检安排'}}</h3><p>{{filtered.length?'试试上方带有时段标记的日期。':'可以更换科室或体检类型，或稍后再来查看。'}}</p><button v-if="firstDate" class="btn btn-soft" type="button" @click="nearest">查看最近可约日期</button><button v-else class="btn" type="button" @click="reset">重置筛选条件</button></div>
        <div v-for="group in groups" :key="group.name" class="booking-time-group"><h3><UiIcon :name="group.icon" :size="16"/>{{group.name}}<span>{{group.slots.length}} 个时段</span></h3><div class="booking-slot-grid"><button v-for="slot in group.slots" :key="slot.id" type="button" class="booking-slot-card" :class="[availability(slot),{selected:selectedId===slot.id}]" :data-schedule-id="slot.id" :aria-label="`${slot.start}–${slot.end}，${hospitalName(slot.hospitalId)}，${typeName(slot.typeId)}，${statusText(slot)}`" :aria-pressed="selectedId===slot.id" :disabled="availability(slot)!=='available'" @click="choose(slot)"><div class="booking-slot-time"><strong>{{slot.start.slice(0,5)}}<span>–</span>{{slot.end.slice(0,5)}}</strong><UiIcon v-if="selectedId===slot.id" name="check" :size="19"/></div><span class="booking-slot-hospital">{{hospitalName(slot.hospitalId)}}</span><span class="booking-slot-type">{{typeName(slot.typeId)}}</span><span class="booking-slot-status">{{statusText(slot)}}</span></button></div></div>
      </section>

      <aside class="booking-selection" aria-label="预约确认信息">
        <div class="booking-selection-heading"><UiIcon name="calendar" :size="20"/><h2>本次预约</h2></div>
        <div v-if="canBook" class="booking-selection-details" aria-live="polite"><strong>{{hospitalName(selected.hospitalId)}}</strong><p>{{typeName(selected.typeId)}}</p><dl><dt>体检日期</dt><dd>{{selected.date}}<small>{{weekday(selected.date)}}</small></dd><dt>时间段</dt><dd class="booking-selection-time">{{selected.start.slice(0,5)}}–{{selected.end.slice(0,5)}}</dd><dt>负责医生</dt><dd>{{selected.doctorId?userName(selected.doctorId):'本院体检医生协作接待'}}</dd><dt>报到地点</dt><dd>{{selected.checkinLocation||state.hospitals.find(h=>h.id===selected.hospitalId)?.address||'请联系医院确认'}}</dd><dt>剩余名额</dt><dd>{{remaining(selected)}} 个</dd></dl><p v-if="typeInfo?.preparation" class="booking-preparation"><UiIcon name="info" :size="15"/>{{typeInfo.preparation}}</p></div>
        <div v-else class="booking-selection-empty"><UiIcon name="clock" :size="30"/><strong>请选择一个时间段</strong><p v-if="selectedDate">已选 {{dateLabel(selectedDate)}}，点击可预约时段继续。</p><p v-else>选好日期和时间段后，在这里核对预约信息。</p></div>
        <button class="btn btn-primary booking-confirm" type="button" :disabled="!canBook" @click="book">确认预约<UiIcon name="arrow" :size="16"/></button>
        <p class="booking-confirm-note">提交后可在“我的预约”查看确认进度。</p>
      </aside>
    </div>
    <details v-if="canBook" class="booking-guide-preview"><summary>查看完整地点、准备要求与体检流程</summary><CheckupGuide :schedule="selected" preview/></details>
  </div>
</template>
