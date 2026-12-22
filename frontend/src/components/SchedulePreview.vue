<script setup>
// 【前端】【体检排班】预览时段、负责医生及名额安排。
import { computed, nextTick, onBeforeUnmount, ref, useId } from 'vue'
import { state, hospitalName, userName, navigate } from '../store'
import { dateLabel, weekday, remaining, openCampusSchedules } from '../booking-utils.mjs'
import TableAction from './TableAction.vue'
import UiIcon from './UiIcon.vue'

const props = defineProps({ exam: { type: Object, required: true } })
const tooltipId = useId()
const panel = ref(null)
const visible = ref(false)
let trigger, hideTimer

// 预览与排班页共用体检类型筛选，保留已满、未开放的场次供管理员核对。
const upcoming = computed(() => state.schedules.filter(s =>
  s.typeId === props.exam.id && (s.date > state.serverDate ||
    (s.date === state.serverDate && s.end > state.serverTime.slice(0, 5)))
).sort((a,b) => a.date.localeCompare(b.date) || a.start.localeCompare(b.start)))
const preview = computed(() => {
  const open = new Set(openCampusSchedules(state, state.serverDate).map(s => s.id))
  return upcoming.value.slice(0, 3).map(s => ({
    ...s,
    available: open.has(s.id) && remaining(s) > 0,
    label: !open.has(s.id) ? '未开放' : remaining(s) ? '余 ' + remaining(s) + ' 位' : '已满'
  }))
})

function position() {
  if (!panel.value || !trigger) return
  const box = trigger.getBoundingClientRect()
  if (box.bottom <= 0 || box.top >= innerHeight || box.right <= 0 || box.left >= innerWidth) return close()
  const { width, height } = panel.value.getBoundingClientRect()
  const gap = 10
  let x = box.left - width - gap
  let y = box.top + (box.height - height) / 2
  if (x < gap) {
    x = box.right + gap
    if (x + width > innerWidth - gap) {
      x = box.right - width
      y = box.top > innerHeight - box.bottom ? box.top - height - gap : box.bottom + gap
    }
  }
  panel.value.style.left = Math.max(gap, Math.min(x, innerWidth - width - gap)) + 'px'
  panel.value.style.top = Math.max(gap, Math.min(y, innerHeight - height - gap)) + 'px'
}
function escape(event) {
  if (event.key === 'Escape') close()
}
function show(event) {
  keepOpen()
  trigger = event.currentTarget
  visible.value = true
  nextTick(position)
  window.addEventListener('keydown', escape)
  window.addEventListener('scroll', position, true)
  window.addEventListener('resize', position)
}
function keepOpen() { clearTimeout(hideTimer) }
function leave() {
  keepOpen()
  hideTimer = setTimeout(close, 150)
}
function close() {
  keepOpen()
  visible.value = false
  window.removeEventListener('keydown', escape)
  window.removeEventListener('scroll', position, true)
  window.removeEventListener('resize', position)
}
function openSchedules() {
  close()
  navigate('schedules', { type: props.exam.id })
}
onBeforeUnmount(close)
</script>

<template>
  <TableAction icon="calendar" :aria-describedby="visible ? tooltipId : undefined"
    @mouseenter="show" @mouseleave="leave" @focus="show" @blur="close" @click="openSchedules">关联排班</TableAction>
  <Teleport to="body">
    <div v-if="visible" ref="panel" :id="tooltipId" role="tooltip" class="schedule-preview"
      @mouseenter="keepOpen" @mouseleave="leave">
      <header><UiIcon name="calendar" :size="17"/><strong>{{ exam.name }}</strong></header>
      <p v-if="!upcoming.length">暂无后续排班</p>
      <template v-else>
        <p>后续排班共 {{ upcoming.length }} 场<span v-if="upcoming.length > 3">，显示最近 3 场</span></p>
        <div v-for="slot in preview" :key="slot.id" class="preview-slot">
          <div>
            <strong>{{ dateLabel(slot.date) }} {{ weekday(slot.date) }}　{{ slot.start }}–{{ slot.end }}</strong>
            <small>{{ hospitalName(slot.hospitalId) }} · {{ userName(slot.doctorId) }}</small>
          </div>
          <span :class="{ available: slot.available }">{{ slot.label }}</span>
        </div>
      </template>
    </div>
  </Teleport>
</template>

<style scoped>
.schedule-preview {
  position:fixed; z-index:1100; width:min(340px, calc(100vw - 20px)); max-height:calc(100dvh - 20px);
  overflow:auto; box-sizing:border-box; padding:16px 18px; border:1px solid #d8e4f6;
  border-radius:14px; box-shadow:0 8px 30px #19365b21; background:#fff; color:#183557;
  font-size:13px; line-height:1.55; overflow-wrap:anywhere;
}
header,.preview-slot { display:flex; align-items:center; gap:10px; }
header { font-size:15px; }
header svg { color:#306ceb; flex:none; }
p,small { color:#5c7190; font-size:12px; }
p { margin:5px 0 0; }
.preview-slot { justify-content:space-between; border-top:1px solid #edf1f8; margin-top:11px; padding-top:11px; }
.preview-slot strong { font-variant-numeric:tabular-nums; font-weight:600; }
small { display:block; margin-top:3px; }
.preview-slot span { flex:none; border-radius:6px; padding:3px 7px; color:#54687e; background:#f0f3f8; font-size:12px; }
.preview-slot .available { color:#087565; background:#e8f8f3; }
</style>
