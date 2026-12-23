<script setup>
// 【前端】【健康评估】管理评级规则、风险提示及其生效状态。
import { computed, ref } from 'vue'
import { state, saveEntity, toggleEntity, confirmAction } from '../store'
import { dimensions, fourDimensions } from '../survey-design.mjs'
import UiIcon from './UiIcon.vue'
import TableAction from './TableAction.vue'
import RecordDrawer from './RecordDrawer.vue'

// 【前端】【评估规则】展示内置评分方法、适用范围与核对依据，规则编辑由 save 提交。
const builtIn = {
  id:'campus-lifestyle-v1',name:'校园生活习惯四维自评',version:1,type:'问卷专属',enabled:true,
  appliesTo:'已开启四维评估、由指定医生审核通过的生活习惯问卷。',
  sourceNote:'项目自编的生活习惯自评方法。分值和分段仅供健康教育，未经临床效度验证。',
  reviewSteps:'检查各维度是否齐全，逐题核对选项和分值。复核异常回答及资料缺口，必要时退回补填或建议面诊。'
}
const query=ref(''), category=ref(''), current=ref(null), editing=ref(null), source=ref(null)
const busy=ref(false), error=ref(''), surveyId=ref('')
const list=computed(()=>[builtIn,...state.rules].filter(rule=>
  (!category.value||rule.type===category.value)&&
  [rule.name,rule.id,rule.description,rule.type,rule.appliesTo].join(' ').toLowerCase().includes(query.value.trim().toLowerCase())))
const linked=computed(()=>state.surveys.filter(s=>s.status==='已发布'&&s.assessmentEnabled&&
  (current.value?.type==='风险提示'||fourDimensions(s)===(current.value?.type==='问卷专属'))))
const example=computed(()=>linked.value.find(s=>s.id===surveyId.value))
const sample=ref([null,null,null,null])
const total=computed(()=>sample.value.every(n=>Number.isInteger(n)&&n>=0&&n<=100)?Math.round(sample.value.reduce((a,b)=>a+b,0)/4):null)
const method=rule=>rule.type==='问卷专属'?'四维等权平均':rule.type==='风险提示'?'审核后生成提示':rule.scoringMethod==='option-index-v1'?'前两道单选题归一化':'仅保留说明，不计分'
const policy=rule=>rule.type==='问卷专属'
  ?'四个维度各占 25%。每题按问卷版本中的选项分值计分，任一维度缺失则不出总分。'
  :rule.type==='风险提示'
    ?'依据审核后的结果生成健康提示。资料不足时提醒补充，不单独计算疾病风险。'
    :rule.scoringMethod==='option-index-v1'
      ?'仅用于基础评分问卷。按前两道单选题的选项位置计算，任一题缺失则不出分。'
      :'仅记录复核说明，不生成基础分值。'
function inspect(rule){
  current.value=rule
  surveyId.value=linked.value[0]?.id||''
  sample.value=[null,null,null,null]
}
function create(prior=null){
  source.value=prior
  error.value=''
  editing.value={
    type:prior?.type||'评级规则',name:prior?.name||'',description:prior?.description||'',
    scoringMethod:prior?.scoringMethod||'none',appliesTo:prior?.appliesTo||'',
    sourceNote:prior?.sourceNote||'',reviewSteps:prior?.reviewSteps||'',revisionNote:'',enabled:false
  }
}
defineExpose({create})
// 【前端】 【评估规则】提交规则内容和版本，保存后同步列表和当前编辑状态。
async function save(){
  if(busy.value)return
  const data={...editing.value}
  if(data.type==='风险提示')data.scoringMethod='none'
  if(Object.values(data).some(v=>typeof v==='string'&&!v.trim())){error.value='请填写完整的适用范围、依据和复核说明。';return}
  busy.value=true
  try {await saveEntity('rules',source.value,data);editing.value=null;query.value=category.value=''}
  catch(e){error.value=e.message}
  finally{busy.value=false}
}
function toggle(rule){
  const previous=state.rules.find(r=>r.enabled&&r.type===rule.type)
  const action=rule.enabled?'停用':'启用'
  const effect=rule.type==='评级规则'?'此设置只影响基础评分，四维问卷独立计分。':'此设置决定体检归档和问卷审核后是否生成新复核任务。'
  const replacement=!rule.enabled&&previous?'将替换《'+previous.name+'》第 '+previous.version+' 版。':''
  confirmAction(action+'《'+rule.name+'》第 '+rule.version+' 版',replacement+effect+'既往评估保留原规则快照。',()=>toggleEntity('rules',rule),'确认'+action)
}
</script>
<template>
  <div class="rule-library">
    <section class="policy-info"><UiIcon name="shield" :size="21"/><div><strong>仅供校园健康管理参考</strong>
      <p>自编评分未经临床验证。分值反映问卷自报情况，不用于疾病诊断、分诊或治疗决策。由指定医生审核后生成记录。</p></div>
    </section>
    <section class="panel">
      <div class="filters">
        <label class="filter-field grow">搜索评估规则<div class="search-input"><UiIcon name="search" :size="16"/><input v-model="query" placeholder="输入名称、编号或适用范围"/></div></label>
        <label class="filter-field">规则类型<select v-model="category"><option value="">全部类型</option><option>问卷专属</option><option>评级规则</option><option>风险提示</option></select></label>
        <button class="btn" @click="query=category=''">重置</button>
      </div>
      <article v-for="r in list" :key="r.id" class="rule-entry" :data-rule-id="r.id">
        <div>
          <div class="rule-title"><h2>{{r.name}}</h2><small>第 {{r.version}} 版</small>
            <b :class="{enabled:r.enabled}">{{r.type==='问卷专属'?'随问卷生效':r.enabled?'已启用':'未启用'}}</b></div>
          <p>{{policy(r)}}</p>
          <div class="rule-meta"><span>{{r.type}}</span><span>{{method(r)}}</span><span v-if="r.type!=='问卷专属'">{{r.id}}</span></div>
        </div>
        <div class="table-actions">
          <TableAction icon="clipboard" @click="inspect(r)">规则详情</TableAction>
          <template v-if="r.type!=='问卷专属'">
            <TableAction icon="edit" tone="neutral" @click="create(r)">新版本</TableAction>
            <TableAction :icon="r.enabled?'close':'check'" :tone="r.enabled?'danger':'neutral'" @click="toggle(r)">{{r.enabled?'停用':'启用'}}</TableAction>
          </template>
        </div>
      </article>
      <p v-if="!list.length" class="empty-state">没有符合条件的规则。</p>
    </section>
    <RecordDrawer v-if="current" :title="current.name" :subtitle="current.type+' · 第 '+current.version+' 版'" @close="current=null">
      <div class="protocol">
        <h3>适用范围</h3><p>{{current.appliesTo||policy(current)}}</p>
        <h3>执行条件</h3>
        <p>学生提交时固定题目与答案，指定医生审核通过后才处理。退回补填或仅收集反馈的问卷不会生成评估。{{current.type==='问卷专属'?'按提交时的问卷版本计分。':'采用审核当时启用的同类型规则。'}}</p>
        <template v-if="current.type==='问卷专属'">
          <h3>计分与分段</h3>
          <p>仅统计带分值的必答单选题，每个选项取 0 至 100 分。维度内取算术平均并四舍五入到整数，再将四个维度的整数分等权平均，四舍五入为总分。</p>
          <div class="bands"><span>0–59　优先关注</span><span>60–79　建议调整</span><span>80–100　习惯较稳定</span></div>
          <p>缺题、答案不在选项中或分值无效时，该维度标为“资料待补充”，不补零、不推算总分。</p>
          <h3>分值试算</h3>
          <div class="trial"><label v-for="(label,key,i) in dimensions" :key="key">{{label}} · 25%<input type="number" v-model.number="sample[i]" min="0" max="100" placeholder="0–100"/></label></div>
          <output>{{total==null?'请填入四项整数分值，试算不会写入档案。':total+' 分 · '+(total>=80?'习惯较稳定':total>=60?'建议调整':'优先关注')}}</output>
        </template>
        <template v-else-if="current.type==='风险提示'">
          <h3>触发与处理</h3><p>资料不全时提示补充。四维问卷按维度结果给出生活习惯建议，基础评分提供一般沟通提示。体检归档和计分问卷审核通过后生成病情预测复核任务，供医生核对体检指标、答卷及经授权的病史。停用后不再生成新任务或问卷风险提示，已有随访仍可处理。说明文字供复核使用，不直接作为医嘱发送。</p>
        </template>
        <template v-else-if="current.scoringMethod==='option-index-v1'">
          <h3>基础评分</h3><p>取题序最前的两道单选题。每题按（所选序号 − 1）÷（选项数 − 1）计算，序号从 1 开始。两题均值乘 100 后四舍五入。越靠后的选项分越高。</p>
          <p>0–79 分为“持续关注”，80–100 分为“习惯较稳定”。不足两道、答案缺失或选项无效时不计算分值。调整题目或选项顺序前须重新核对计分方向。</p>
        </template>
        <p v-else>仅保存说明，不计算分值。启用后会替换同类型的基础评分规则。</p>
        <h3>当前适用的已发布问卷</h3>
        <p v-if="!current.enabled">此版本未启用，历史记录按原快照查看。</p>
        <p v-else-if="!linked.length">暂无使用该方式的已发布问卷。</p>
        <template v-else>
          <select v-model="surveyId" aria-label="查看适用问卷"><option v-for="s in linked" :key="s.id" :value="s.id">{{s.title}} · 第 {{s.version}} 版</option></select>
          <details v-if="current.type==='问卷专属'&&example"><summary>核对各题选项与分值</summary>
            <section v-for="q in example.questions.filter(q=>q.scoring)" :key="q.id" class="evidence">
              <strong>{{dimensions[q.scoring.dimension]}} · {{q.title}}</strong>
              <div v-for="(o,j) in q.options" :key="j">{{o}}<b>{{q.scoring.scores[j]}} 分</b></div>
            </section>
          </details>
        </template>
        <h3>依据与限制</h3><p>{{current.sourceNote||'历史版本未单独登记依据。请在新版本中补充来源和限制。'}}</p>
        <h3>复核要求</h3><p>{{current.reviewSteps||'核实问卷版本、必答项和选项含义，资料不足时退回补填。对结果存疑时由医生进一步核实。'}}</p>
        <template v-if="current.description"><h3>版本说明</h3><p>{{current.description}}</p><p v-if="current.revisionNote">{{current.revisionNote}}</p></template>
      </div>
      <template #actions><button class="btn" @click="current=null">关闭</button></template>
    </RecordDrawer>
    <RecordDrawer v-if="editing" :title="source?'创建规则新版本':'新增评估规则'" subtitle="保存为未启用版本，核对后再启用。原版本和历史评估保留。" @close="!busy&&(editing=null)">
      <form class="protocol rule-form" id="rule-form" @submit.prevent="save">
        <label>规则名称<input required maxlength="160" v-model="editing.name"/></label>
        <label>规则类型<select :disabled="!!source" v-model="editing.type"><option>评级规则</option><option>风险提示</option></select></label>
        <label v-if="editing.type==='评级规则'">计算方式<select v-model="editing.scoringMethod"><option value="none">仅保存说明，不计分</option><option value="option-index-v1">前两道单选题归一化</option></select></label>
        <p>{{policy(editing)}} 说明字段用于审核，不能改变算法或阈值。</p>
        <label>适用范围<textarea required v-model="editing.appliesTo" maxlength="300" placeholder="适用问卷、人群和排除情形"></textarea></label>
        <label>规则说明<textarea required v-model="editing.description" maxlength="2000" placeholder="输入数据、结果含义和使用限制"></textarea></label>
        <label>依据与来源<textarea required v-model="editing.sourceNote" maxlength="500" placeholder="填写实际来源、版本和验证情况，自编规则须注明"></textarea></label>
        <label>复核步骤<textarea required v-model="editing.reviewSteps" maxlength="1000" placeholder="医生需核对的项目、缺失处理和后续安排"></textarea></label>
        <label>本次变更说明<input required v-model="editing.revisionNote" maxlength="300"/></label>
        <p v-if="error" role="alert">{{error}}</p>
      </form>
      <template #actions><button class="btn" :disabled="busy" @click="editing=null">取消</button><button form="rule-form" class="btn btn-primary" :disabled="busy">保存版本</button></template>
    </RecordDrawer>
  </div>
</template>

<style scoped>
.policy-info,.rule-entry,.rule-title,.rule-meta,.bands,.evidence div{display:flex;align-items:center;gap:12px;flex-wrap:wrap}
.policy-info{background:#edf5ff;border:1px solid #d8e7fc;border-radius:12px;padding:18px 22px;margin-bottom:18px;color:#204f92;font-size:14px;flex-wrap:nowrap}
.policy-info svg{flex:none}
.policy-info p,.rule-entry p,.protocol p{color:#526b89;font-size:13px;line-height:1.85;margin:6px 0 0;white-space:pre-line;overflow-wrap:anywhere}
.rule-entry{border-top:1px solid #e7edf5;justify-content:space-between;padding:22px 25px}
.rule-entry>div:first-child{flex:1 1 440px;min-width:0;overflow-wrap:anywhere}
.rule-title h2{font-size:17px;color:#233d60;margin:0}
.rule-title small,.rule-meta{font-size:12px;color:#607699}
.rule-title b,.bands span{background:#f1f5fa;color:#526b87;padding:5px 8px;border-radius:6px;font-size:12px;font-weight:500}
.rule-title b.enabled{color:#12705a;background:#e9f8f2}
.rule-meta{margin-top:12px}
.rule-meta span+span{border-left:1px solid #d8e1ec;padding-left:10px}
.protocol{font-size:14px;color:#213c5c;overflow-wrap:anywhere}
.protocol h3{font-size:15px;margin:20px 0 8px}
.protocol h3:first-child{margin-top:0}
.bands,.trial{margin:10px 0}
.trial{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
.protocol label{font-size:13px;display:grid;gap:8px;min-width:0}
.protocol input,.protocol textarea,.protocol select{background:white;border:1px solid #d8e3f1;padding:10px 12px;border-radius:8px;font:inherit;color:#243f60;width:100%;min-width:0}
.protocol output,.protocol summary{color:#235bbe;font-size:13px}
.protocol summary{cursor:pointer;padding:15px 0}
.evidence{font-size:13px;padding:12px;background:#f6f9fd;margin-bottom:10px;line-height:1.8}
.evidence div{justify-content:space-between}
.rule-form{display:grid;gap:16px;grid-template-columns:minmax(0,1fr)}
.rule-form [role=alert]{color:#b23930}
</style>
