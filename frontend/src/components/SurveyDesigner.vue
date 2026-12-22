<script setup>
// 【前端】【健康问卷】管理员编排题目和计分选项，预览后保存草稿。
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { state, saveSurveyApi, uniqueId, confirmAction } from '../store'
import { appendOptions, checkSurvey, dimensions, fourDimensions, isScored, makeQuestion, missingDimensions, moveQuestion, surveyPayload } from '../survey-design.mjs'
import UiIcon from './UiIcon.vue'
import SurveyFields from './SurveyFields.vue'
import RecordDrawer from './RecordDrawer.vue'

const props = defineProps({ survey: Object, visible: Boolean })
const emit = defineEmits(['exit', 'saved'])
// 编辑副本只保留在当前管理会话中，预览时使用独立的回答。
const draft = ref(JSON.parse(JSON.stringify(props.survey)))
const initial = JSON.stringify(draft.value)
const dirty = computed(() => JSON.stringify(draft.value) !== initial)
const questions = computed(() => draft.value.questions)
const doctors = computed(() => state.users.filter(u => u.role === '医生' && u.enabled))
const active = ref(questions.value[0]?.id)
const busy = ref(false), error = ref(''), preview = ref(null), answers = ref({})
const designer = ref(null), settings = ref(null), outline = ref(null)
const narrow = window.matchMedia('(max-width: 1150px)')
const compact = ref(narrow.matches)
function resize(){ compact.value = narrow.matches }
const types = { 单选:'single', 多选:'multiple', 文本:'text' }
const dragId = ref(''), overId = ref('')
const batch = ref(null), batchText = ref(''), batchError = ref('')
const missing = computed(() => missingDimensions(draft.value))
const scored = q => isScored(draft.value,q)
const requiredCount = computed(() => questions.value.filter(q => q.required).length)

function warn(event) {
  if (dirty.value) { event.preventDefault(); event.returnValue = '' }
}
onMounted(() => {
  window.addEventListener('beforeunload',warn)
  narrow.addEventListener('change',resize)
})
onUnmounted(() => {
  window.removeEventListener('beforeunload',warn)
  narrow.removeEventListener('change',resize)
})
function exit() {
  if (!dirty.value) return emit('exit')
  confirmAction('放弃未保存的修改？','返回列表后，本次未保存的内容将丢失。',()=>emit('exit'),'放弃修改')
}
async function select(id, field) {
  active.value = id
  await nextTick()
  const row = designer.value?.querySelector('.question-editor.selected')
  if (!row) return
  const input = field && row.querySelector('[data-field="'+field+'"]')
  if (input) input.focus({preventScroll:true})
  const target = field && field !== 'prompt' ? input : row
  target?.scrollIntoView({block:'start'})
  const entry = outline.value?.querySelector('[aria-current=true]')
  if (entry) {
    const list = entry.parentElement
    if (entry.offsetTop < list.scrollTop || entry.offsetTop+entry.offsetHeight > list.scrollTop+list.clientHeight)
      list.scrollTop = entry.offsetTop - list.clientHeight/2
  }
}
// 【前端】【健康问卷】新增、删除和移动题目，同时维护当前选中项。
function insert(type, source) {
  if (questions.value.length >= 50) { error.value='每份问卷最多 50 道题。'; return }
  const q = makeQuestion(uniqueId('q'),type,source)
  const index = questions.value.findIndex(item => item.id === active.value)
  questions.value.splice(index < 0 ? questions.value.length : index+1,0,q)
  error.value=''
  select(q.id,'prompt')
}
function remove(index) {
  const question=questions.value[index]
  confirmAction('删除第 '+(index+1)+' 题？', question.title || '选项及对应分值将一并移除。', () => {
    questions.value.splice(index,1)
    select((questions.value[index] || questions.value.at(-1))?.id)
  }, '删除题目')
}
function move(from,to) {
  moveQuestion(questions.value,from,to)
  select(questions.value[to].id)
}
function dragStart(event,id) {
  dragId.value=id
  event.dataTransfer.effectAllowed='move'
  event.dataTransfer.setData('text/plain',id)
}
function drop(index) {
  const from=questions.value.findIndex(q=>q.id===dragId.value)
  if (from>=0) move(from,index)
  dragId.value=overId.value=''
}
function changeType(q,type) {
  q.type=type
  if(type!=='文本' && !q.options.length) q.options=['','']
  if(scored(q)) q.required=true
}
// 【前端】【健康评估】维护题目是否参与计分以及各选项分值。
function setScored(q,enabled) {
  if (enabled) {
    q.required=true
    q.scoring={dimension:missing.value[0] || 'sleep', scores:q.options.map(()=>50)}
  } else delete q.scoring
}
function addOption(q) {
  if(q.options.length>=12) return
  q.options.push('')
  q.scoring?.scores.push(50)
  nextTick(()=>designer.value.querySelector('[data-field="option'+(q.options.length-1)+'"]')?.focus())
}
function showBatch(q) {
  batch.value=q
  batchText.value=batchError.value=''
}
function applyBatch() {
  batchError.value=appendOptions(batch.value,batchText.value)
  if(!batchError.value) batch.value=null
}
// 【前端】【健康问卷】检查题目配置后开放预览和草稿保存。
async function validate(previewOnly) {
  const issue=checkSurvey(draft.value,doctors.value,previewOnly)
  error.value=issue?.message || ''
  if(!issue) return true
  if(issue.index!=null) await select(questions.value[issue.index].id,issue.field)
  else {
    const target=designer.value.querySelector('[data-field="'+issue.field+'"]')
    if(settings.value.contains(target)) settings.value.open=true
    await nextTick()
    target?.focus({preventScroll:true})
    target?.scrollIntoView({block:'center'})
  }
  return false
}
async function showPreview() {
  if(!await validate(true)) return
  preview.value=surveyPayload(draft.value)
  answers.value=Object.fromEntries(preview.value.questions.map(q => [q.id,q.type==='多选'?[]:'']))
}
async function save() {
  if(busy.value || !await validate(false) || busy.value) return
  busy.value=true
  try {
    const result=await saveSurveyApi(surveyPayload(draft.value))
    emit('saved',result.id)
  } catch(e) {error.value=e.message}
  finally {busy.value=false}
}
</script>

<template>
 <form ref="designer" class="draft-editor designer" novalidate @submit.prevent="save" @keydown.enter="($event.target.tagName==='INPUT')&&$event.preventDefault()" @input="error=''">
  <header class="design-top">
    <div class="design-bar">
      <button type="button" class="back" aria-label="返回问卷列表" title="返回问卷列表" :disabled="busy" @click="exit"><UiIcon name="arrow" :size="18"/></button>
      <h1>编辑问卷</h1><span class="version">草稿 · V{{draft.version}}</span>
      <small>{{dirty?'有未保存的修改':'共 '+questions.length+' 题'}}</small>
      <button type="button" class="btn" :disabled="busy" @click="showPreview"><UiIcon name="eye" :size="16"/>预览</button>
      <button class="btn btn-primary" type="submit" :disabled="busy"><UiIcon name="check" :size="16"/>{{busy?'保存中…':'保存草稿'}}</button>
    </div>
    <div v-if="error" class="design-error" role="alert">{{error}}</div>
  </header>
  <div class="design-grid" :inert="busy">
    <aside class="tools">
      <section class="panel palette">
        <h2>添加题目</h2>
        <div class="types">
          <button v-for="(icon,type,index) in types" :key="type" type="button" :data-field="index===0?'types':null" @click="insert(type)">
            <UiIcon :name="icon" :size="18"/>{{type}}题
          </button>
        </div>
      </section>
      <details ref="outline" class="panel outline" :open="!compact">
        <summary>题目目录 <small>{{questions.length}} 题</small><UiIcon name="down" :size="14"/></summary>
        <div class="outline-scroll">
          <button v-for="(q,i) in questions" :key="q.id" type="button" draggable="true" :aria-label="'定位第'+(i+1)+'题'" :title="q.title||'未填写题干'"
            :aria-current="q.id===active" :class="{over:overId===q.id}" @click="select(q.id)"
            @dragstart="dragStart($event,q.id)" @dragover.prevent="overId=q.id" @drop.prevent="drop(i)" @dragend="dragId=overId=''">
            <UiIcon name="grip" :size="15"/><b>{{i+1}}</b><span>{{q.title||'未填写题干'}}</span>
          </button>
        </div>
        <p class="hint">{{questions.length?'拖动目录调整题序':'选择题型开始编排'}}</p>
      </details>
    </aside>
    <div class="paper">
      <section class="survey-header panel">
        <input v-model="draft.title" data-field="title" aria-label="问卷名称" maxlength="160" placeholder="请输入问卷名称"/>
        <textarea v-model="draft.description" aria-label="问卷说明" rows="2" maxlength="2000" placeholder="填写问卷说明，例如调查目的和填写要求（选填）"></textarea>
        <div class="paper-meta"><span>{{questions.length}} 道题</span><span>{{requiredCount}} 道必答</span><span>{{draft.assessmentEnabled?(fourDimensions(draft)?'四维生活习惯自评':'基础评分'):'仅收集回答'}}</span></div>
      </section>
      <section v-if="!questions.length" class="panel empty-paper">
        <UiIcon name="clipboard" :size="34"/><h2>添加第一道题</h2>
        <p>选择题型后，可直接编辑题干和选项。</p>
        <button type="button" class="btn" @click="insert('单选')"><UiIcon name="plus" :size="16"/>添加单选题</button>
      </section>
      <article v-for="(q,i) in questions" :key="q.id" class="panel question-editor" :class="{selected:active===q.id}">
        <button v-if="active!==q.id" type="button" class="summary-row" @click="select(q.id,'prompt')">
          <span class="number">{{i+1}}</span>
          <span><strong>{{q.title||'未填写题干'}}<em v-if="q.required"> *</em></strong>
            <small>{{q.type}}题{{q.type==='文本'?'':' · '+q.options.length+' 个选项'}}{{scored(q)?' · '+dimensions[q.scoring.dimension]:''}}</small>
          </span>
          <UiIcon name="edit" :size="16"/>
        </button>
        <template v-else>
          <div class="edit-line">
            <span class="number">{{i+1}}</span>
            <select :aria-label="'第'+(i+1)+'题题型'" :value="q.type" @change="changeType(q,$event.target.value)">
              <option v-for="(_,type) in types" :key="type" :value="type">{{type}}题</option>
            </select>
            <label class="flag"><input v-model="q.required" type="checkbox" :disabled="scored(q)"/>必答</label>
            <div class="actions">
              <button type="button" title="上移" aria-label="上移" :disabled="!i" @click="move(i,i-1)"><UiIcon class="up" name="arrow" :size="16"/></button>
              <button type="button" title="下移" aria-label="下移" :disabled="i===questions.length-1" @click="move(i,i+1)"><UiIcon class="down" name="arrow" :size="16"/></button>
              <button type="button" title="复制题目" aria-label="复制题目" @click="insert(q.type,q)"><UiIcon name="copy" :size="16"/></button>
              <button type="button" title="删除题目" :aria-label="'删除第'+(i+1)+'题'" @click="remove(i)"><UiIcon name="trash" :size="16"/></button>
            </div>
          </div>
          <textarea v-model="q.title" rows="1" maxlength="400" :aria-label="'第'+(i+1)+'题题干'" class="prompt" data-field="prompt" placeholder="请输入题干"></textarea>
          <template v-if="q.type!=='文本'">
            <div class="options-label"><span>选项内容</span><span v-if="scored(q)">分值（0–100）</span></div>
            <div v-for="(_,j) in q.options" :key="j" class="option-line">
              <span class="symbol" :class="{circle:q.type==='单选'}"></span>
              <input v-model="q.options[j]" :data-field="'option'+j" :aria-label="'第'+(i+1)+'题选项'+(j+1)" maxlength="200" :placeholder="'选项 '+(j+1)" @keydown.enter.prevent="j===q.options.length-1 && addOption(q)"/>
              <input v-if="scored(q)" v-model.number="q.scoring.scores[j]" class="points" :data-field="'score'+j" :aria-label="'第'+(i+1)+'题选项'+(j+1)+'分值'" type="number" min="0" max="100"/>
              <button type="button" :aria-label="'删除第'+(i+1)+'题选项'+(j+1)" :disabled="q.options.length<=2" @click="q.options.splice(j,1);q.scoring?.scores.splice(j,1)"><UiIcon name="close" :size="16"/></button>
            </div>
            <div class="add-options">
              <button type="button" :disabled="q.options.length>=12" @click="addOption(q)"><UiIcon name="plus" :size="15"/>添加选项</button>
              <button type="button" @click="showBatch(q)">批量添加</button>
              <small>{{q.options.length}} / 12</small>
            </div>
          </template>
          <p v-else class="text-answer">学生可在此输入文字，最多 500 字。</p>
          <div v-if="fourDimensions(draft)&&q.type==='单选'" class="scoring-line">
            <label class="flag"><input type="checkbox" :checked="!!q.scoring" @change="setScored(q,$event.target.checked)"/>计入四维评估</label>
            <select v-if="q.scoring" v-model="q.scoring.dimension" aria-label="评分维度"><option v-for="(name,key) in dimensions" :key="key" :value="key">{{name}}</option></select>
          </div>
        </template>
      </article>
    </div>
    <details ref="settings" class="panel design-settings" :open="!compact">
      <summary><UiIcon name="settings" :size="17"/>问卷设置<UiIcon name="down" :size="14"/></summary>
      <div class="settings-fields">
        <label>开始日期<input v-model="draft.start" data-field="start" type="date" :max="draft.end||undefined"/></label>
        <label>截止日期<input v-model="draft.end" data-field="end" type="date" :min="draft.start||undefined"/></label>
        <label>审核医生<select v-model="draft.reviewerId" data-field="reviewer">
          <option disabled value="">请选择审核医生</option>
          <option v-for="doctor in doctors" :key="doctor.id" :value="doctor.id">{{doctor.name}} · {{doctor.department}}</option>
        </select></label>
        <label class="flag"><input v-model="draft.assessmentEnabled" type="checkbox"/>审核后生成健康评估</label>
        <template v-if="draft.assessmentEnabled">
          <label>评估方式<select v-model="draft.assessmentMethod" data-field="method">
            <option value="legacy">基础评分</option>
            <option value="campus-lifestyle-v1">四维生活习惯自评</option>
          </select></label>
          <div v-if="fourDimensions(draft)" class="coverage">
            <h3>维度覆盖 <span>{{4-missing.length}} / 4</span></h3>
            <div v-for="(name,key) in dimensions" :key="key">
              <span>{{name}}</span><b :class="{absent:missing.includes(key)}">{{missing.includes(key)?'待设置':questions.filter(q=>scored(q)&&q.scoring.dimension===key).length+' 题'}}</b>
            </div>
            <p class="hint">仅必答单选题计分。四个维度各占 25%，请逐项核对分值，分数越高表示习惯越稳定。</p>
          </div>
          <p v-else class="hint">按前两道单选题的选项顺序计分。请核对题序和选项方向，评分仅供健康管理参考。</p>
        </template>
        <p class="hint">保存后回到列表发布。发布后题目锁定，后续修改需创建新版本。</p>
      </div>
    </details>
  </div>
 </form>
 <RecordDrawer v-if="visible&&batch" title="批量添加选项" subtitle="每行一个选项，保留已有内容，自动跳过空行。" @close="batch=null">
    <textarea class="batch-input" v-model="batchText" aria-label="批量选项" rows="10" placeholder="从文档或表格中粘贴选项" @input="batchError=''"></textarea>
    <p v-if="scored(batch)" class="hint">新选项默认 50 分，请根据问卷设计逐项核对。</p>
    <p v-if="batchError" role="alert" class="design-error">{{batchError}}</p>
    <template #actions><button class="btn" @click="batch=null">取消</button><button class="btn btn-primary" @click="applyBatch">添加到本题</button></template>
 </RecordDrawer>
 <RecordDrawer v-if="visible&&preview" title="学生填写预览" subtitle="可试填，关闭后清空，不会生成提交或评估记录。" @close="preview=null">
    <div class="survey-preview"><h2>{{preview.title}}</h2><p>{{preview.description}}</p>
      <SurveyFields :questions="preview.questions" :answers="answers"/>
    </div>
    <template #actions><button class="btn btn-primary" @click="preview=null">继续编辑</button></template>
 </RecordDrawer>
</template>

<style scoped src="./survey-designer.css"></style>
