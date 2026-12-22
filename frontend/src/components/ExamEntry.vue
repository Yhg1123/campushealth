<script setup>
import {computed, onMounted, onUnmounted, ref, watch} from 'vue'
import {api} from '../api.mjs'
import {refreshWorkspace, saveExamResult} from '../store'

const props = defineProps({appointment:Object, earliest:String, today:String})
const emit = defineEmits(['close'])
const path = '/appointments/' + props.appointment.id + '/result-draft'
const definition = ref(null)
const values = ref({})
const active = ref('')
const busy = ref(false), saving = ref(false), revision = ref(0)
const error = ref(''), saveError = ref('')
const saved = ref('')
let timer, inFlight

const items = computed(() => definition.value?.items || [])
const groups = computed(() => [...new Set(items.value.map(i=>i.group))])
const visible = computed(() => items.value.filter(i=>i.group === active.value))
const filled = computed(() => items.value.filter(i=>String(values.value[i.key] ?? '').trim()))
const pending = computed(() => filled.value.filter(i=>String(values.value[i.key]).trim()==='待出报告'))
const shortcut = item => item.kind==='exam'?'未见异常':'待出报告'
const snapshot = computed(() => JSON.stringify(values.value))
const dirty = computed(() => definition.value && saved.value !== snapshot.value)
const progress = computed(() => {
  if (saving.value) return '正在暂存…'
  if (dirty.value) return '有修改待保存'
  return revision.value ? '已暂存，可稍后续填' : '逐项自动暂存'
})

async function load() {
  error.value = ''
  try {
    const result = await api(path)
    values.value = {date:props.today, summary:'', recommendConsultation:false, ...result.data}
    saved.value = snapshot.value
    revision.value = result.revision
    definition.value = result
    active.value = pending.value[0]?.group || result.firstGroup
  } catch (e) { error.value = e.message }
}

// 同一窗口串行保存，跨窗口由服务端检查草稿版本。正式归档必须等待最后一笔写入。
async function flush() {
  clearTimeout(timer)
  while (inFlight) await inFlight
  if (!dirty.value) return
  const data = snapshot.value
  saving.value = true
  saveError.value = ''
  inFlight = api(path,{method:'POST',body:{...values.value,version:definition.value.version,draftRevision:revision.value}})
    .then(result => { revision.value=result.revision; saved.value=data })
    .catch(e => {saveError.value=e.message})
    .finally(() => { saving.value=false; inFlight=null })
  await inFlight
}
watch(snapshot, () => {
  clearTimeout(timer)
  error.value = ''
  if (dirty.value || saving.value) timer = setTimeout(flush, 650)
})
function warnBeforeExit(event) {
  if (dirty.value || saving.value) {
    event.preventDefault()
    event.returnValue = true
  }
}
onMounted(() => {load(); window.addEventListener('beforeunload',warnBeforeExit)})
onUnmounted(() => {clearTimeout(timer); window.removeEventListener('beforeunload',warnBeforeExit)})

async function leave() {
  if (busy.value) return
  busy.value = true
  await flush()
  busy.value = false
  if (!dirty.value) {
    emit('close')
    if (revision.value) refreshWorkspace().catch(() => {})
  }
}
defineExpose({leave})

function focusItem(item) {
  active.value = item.group
  requestAnimationFrame(() => document.getElementById('exam-'+item.key)?.focus())
}
function nextItem(index) {
  const next = visible.value[index+1]
  if (next) focusItem(next)
  else document.getElementById('exam-summary')?.focus()
}
function checkMeasurements() {
  for (const item of items.value) {
    const text = String(values.value[item.key] ?? '').trim()
    if (!text) {
      if (definition.value.required.includes(item.key)) return [item,'请填写'+item.label+'。']
      continue
    }
    if (text === '待出报告') return [item,'请先补录待出报告，或暂存后继续。']
    if (item.kind !== 'number') continue
    const integer = ['pulse','vitalCapacity'].includes(item.key)
    if (!(integer ? /^\d+$/ : /^\d+(\.\d{1,2})?$/).test(text) || Number(text)<item.min || Number(text)>item.max) {
      return [item,item.label+'录入有误，请核对数值与单位（'+item.unit+'）'+(integer?'，填写整数。':'，最多保留两位小数。')]
    }
  }
  const {systolic,diastolic} = values.value
  if ((systolic||diastolic) && !(Number(systolic)>Number(diastolic) && Number(diastolic)>0)) {
    return [items.value.find(i=>i.key==='systolic'),'请核对两项血压，收缩压须大于舒张压。']
  }
}
async function archive() {
  if (busy.value || !definition.value) return
  const invalid = checkMeasurements()
  if (invalid) {
    error.value=invalid[1]
    return focusItem(invalid[0])
  }
  busy.value = true
  try {
    await flush()
    if (dirty.value || saveError.value) return
    await saveExamResult({...props.appointment,version:definition.value.version},
      {...values.value,draftRevision:revision.value})
    emit('close')
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
</script>

<template>
  <div v-if="!definition" role="status">
    {{error || '正在读取登记进度…'}}
    <button v-if="error" type="button" class="btn" @click="load">重新读取</button>
  </div>
  <form v-else class="exam-form" @submit.prevent="archive">
    <fieldset :disabled="busy">
      <div class="entry-meta">
        <label>测量日期 <input type="date" v-model="values.date" :min="earliest" :max="today" required/></label>
        <span role="status">{{progress}}</span>
      </div>
      <nav aria-label="体检登记分组">
        <button v-for="g in groups" :key="g" type="button" :aria-pressed="active===g" @click="active=g">
          {{g}} <b>{{filled.filter(i=>i.group===g).length}}</b>
        </button>
      </nav>
      <div class="measurements">
        <div v-for="(item,index) in visible" :key="item.key" class="measurement" :class="{full:['exam','report'].includes(item.kind)}">
          <label :for="'exam-'+item.key">{{item.label}}<span v-if="item.unit">（{{item.unit}}）</span><b v-if="definition.required.includes(item.key)" class="required"> *</b></label>
          <div class="controls">
            <input :id="'exam-'+item.key" v-model="values[item.key]" autocomplete="off"
              @focus="values[item.key]==='待出报告' && $event.target.select()"
              :maxlength="item.limit" :inputmode="item.kind==='number'?'decimal':'text'"
              :placeholder="item.kind==='vision'?'按视力表原值填写':item.kind==='number'?'输入测量值':item.key==='other'?'项目名称和结果':'填写检查所见或报告结论'"
              @keydown.enter.prevent="nextItem(index)"/>
            <button v-if="item.kind==='exam'||item.kind==='report'" type="button" class="quick"
              :disabled="!!values[item.key] && values[item.key]!==shortcut(item)"
              :aria-pressed="values[item.key]===shortcut(item)" :aria-label="item.label+shortcut(item)"
              @click="values[item.key]=values[item.key]?'':shortcut(item)">
              {{shortcut(item)}}
            </button>
          </div>
        </div>
      </div>
      <details class="review">
        <summary>核对已登记项目（{{filled.length-pending.length}}）<span v-if="pending.length">另有 {{pending.length}} 项待出报告</span></summary>
        <button v-for="i in filled" :key="i.key" type="button" @click="focusItem(i)">
          <strong>{{i.label}}</strong> {{values[i.key]}} {{i.unit}}
        </button>
        <p v-if="!filled.length">只登记本次实际检查的项目，空白项不写入报告。</p>
      </details>
      <label class="field" for="exam-summary">检查摘要与说明 <b class="required">*</b></label>
      <textarea id="exam-summary" v-model="values.summary" maxlength="4000" required rows="3"
        placeholder="归档时填写本次检查摘要和后续安排。暂存时可留空。"></textarea>
      <label class="recommend"><input type="checkbox" v-model="values.recommendConsultation"/>建议学生就本次报告咨询医生</label>
    </fieldset>
    <div class="entry-actions">
      <p v-if="saveError||error" role="alert">{{saveError||error}}</p>
      <p v-else-if="pending.length" class="pending">{{pending.map(i=>i.label).join('、')}}待出报告，补录后再归档。</p>
      <div class="buttons">
        <button v-if="saveError" class="link-button" type="button" :disabled="saving||busy" @click="emit('close')">放弃未保存修改</button>
        <small v-else>归档后学生可见，结果不可修改</small>
        <button class="btn" type="button" :disabled="busy" @click="leave">{{saveError?'重试暂存':'暂存并关闭'}}</button>
        <button class="btn btn-primary" type="submit" :disabled="busy||!!pending.length">保存结果并归档</button>
      </div>
    </div>
  </form>
</template>

<style scoped>
:global(.modal.exam-modal),:global(.modal.archive-modal) {width:min(760px,100%);padding:22px 26px}
:global(.modal.exam-modal .modal-description),:global(.modal.archive-modal .modal-description) {margin:0 0 14px}
.exam-form {color:#354969;font-size:14px}
fieldset {min-width:0;padding:0;margin:0;border:0}
.entry-meta,.buttons,.controls,.recommend,.entry-meta label {display:flex;align-items:center;gap:9px}
.entry-meta {justify-content:space-between;color:#526887;flex-wrap:wrap;font-size:13px}
.entry-meta span {color:#157661}
.entry-meta input,.controls input,textarea {border:1px solid #d6e1f0;border-radius:8px;background:white;font:inherit;color:#253b5f;min-width:0;padding:9px 11px}
.entry-meta input {padding:5px 9px}
.controls input {width:100%;min-height:41px}
.exam-form :is(input,textarea,button):focus-visible {outline:2px solid #3573ee;outline-offset:1px}
nav {display:grid;grid-template-columns:repeat(4,1fr);gap:4px;margin:15px 0;background:#f0f4fa;border-radius:10px;padding:4px}
nav button,.quick {color:#526681;font-size:13px;border-radius:7px;min-height:36px}
nav b {font-size:12px;margin-left:4px}
nav button[aria-pressed=true] {background:white;box-shadow:0 1px 5px #1934591f;color:#1656d1;font-weight:600}
.measurements {display:grid;grid-template-columns:1fr 1fr;gap:12px 18px}
.measurement {min-width:0;display:grid;gap:5px;font-size:13px}
.measurement.full {grid-column:1/-1;grid-template-columns:88px minmax(0,1fr);align-items:center}
.quick {flex:none;background:#eef5ff;color:#215cc2;padding:0 10px;min-height:40px}
.quick[aria-pressed=true] {background:#d9e9ff;box-shadow:inset 0 0 0 1px #6a9df2}
.quick:disabled {opacity:.5}
.review {background:#f5f8fc;padding:10px 12px;border-radius:8px;margin:16px 0;font-size:13px}
.review summary {cursor:pointer;color:#265598}
.review span,.pending {color:#945400}
.review button {display:block;width:100%;text-align:left;font-size:13px;padding:7px 0;color:#3d5270;overflow-wrap:anywhere}
.review strong {margin-right:6px}
.exam-form label.field {display:block}
textarea {width:100%;margin:6px 0 10px;line-height:1.6;resize:vertical}
.recommend {font-size:13px}
.recommend input {accent-color:#2967db;width:16px;height:16px}
.entry-actions {position:sticky;bottom:-22px;background:white;margin-top:12px;padding:13px 0 4px;border-top:1px solid #e3eaf5}
.entry-actions p {font-size:13px;margin:0 0 9px}
.entry-actions [role=alert] {color:#b33037}
.buttons {justify-content:flex-end;flex-wrap:wrap}
.buttons small,.buttons .link-button {margin-right:auto;font-size:12px;color:#5d718e}
@media(max-width:680px) {
  :global(.modal.exam-modal),:global(.modal.archive-modal) {padding:18px 15px}
  nav {grid-template-columns:1fr 1fr}
  nav button {min-height:40px}
  .measurements {gap:10px}
  .measurement.full {grid-template-columns:1fr}
  .controls input,textarea {font-size:16px}
  .buttons small,.buttons .link-button {width:100%}
  .buttons .btn {padding:9px 5px;white-space:nowrap}
  .entry-actions {bottom:-17px}
}
</style>
