<script setup>
// 【前端】【风险复核】按角色查看复核队列，处理医生复核、学生反馈和随访。
import {displayLabel} from '../preset-copy.mjs'
import {computed,ref,watch} from 'vue'
import {api} from '../api.mjs'
import {state,role,currentUser,routeQuery,navigate,mutation,notify,refreshWorkspace,userName} from '../store'
import DataPager from './DataPager.vue'
import RecordDrawer from './RecordDrawer.vue'
import '../risk-review.css'
import UiIcon from './UiIcon.vue'
import RiskEvidence from './RiskEvidence.vue'

// 【前端】功能模块 · 管理员病情预测管理、医生复核与学生随访反馈
const admin=role.value==='admin',doctor=role.value==='doctor',student=role.value==='student'
const keyword=ref(''),page=ref(1),filter=ref(routeQuery.value.filter||'全部')
const target=ref(''),busy=ref(false),error=ref(''),detail=ref(null),loading=ref(false)
// 【前端】 【健康随访】处理方式、医生意见、随访日期和转交对象随当前任务切换。
const action=ref(''),note=ref(''),dueOn=ref(''),nextDoctor=ref('')
const students=computed(()=>state.users.filter(u=>u.role==='学生'&&u.enabled))
const activeRule=computed(()=>state.rules.find(r=>r.type==='风险提示'&&r.enabled))
// 【前端】【病情预测】学生优先看到逾期和待随访记录，复核前隐藏详细依据。
const overdue=r=>r.dueOn && r.dueOn<state.serverDate
const priority=r=>overdue(r)?0:student&&r.status==='待随访'?1:r.status==='已反馈'?1:r.status==='待复核'&&r.alertCount?2:r.status==='待复核'?3:r.status==='待随访'?4:5
const records=computed(()=>state.riskReviews.filter(r=>[r.studentName,r.doctorName,r.triggerName,r.ruleName]
  .some(t=>t.includes(keyword.value.trim()))).sort((a,b)=>priority(a)-priority(b)||(a.dueOn||'').localeCompare(b.dueOn||'')))
const matches=(r,key)=>key==='全部'||(key==='已逾期'?overdue(r):r.status===key)
const filtered=computed(()=>records.value.filter(r=>matches(r,filter.value)))
const selected=computed(()=>state.riskReviews.find(r=>r.id===routeQuery.value.review))
// 【前端】【病情预测管理】管理员可在参与原始业务的其他医生中选择转交对象。
const candidates=computed(()=>(detail.value?.candidates||[]).filter(id=>id!==selected.value?.doctorId))
const hasRule=computed(()=>student||!!activeRule.value)
// 【前端】 【风险复核】已完成的记录只读。医生可安排随访，也可以直接完成复核。
const showForm=computed(()=>selected.value?.status!=='已完成'&&(doctor||
  (student&&selected.value?.status==='待随访')||(admin&&candidates.value.length)))
// 【前端】【完成复核】处理方式切换为完成复核后，不再显示日期输入框。
const submitLabel=computed(()=>student?'提交反馈':admin?'确认转交':action.value==='安排随访'?'发布随访安排':'确认完成复核')
watch([keyword,filter],()=>page.value=1)
watch(()=>routeQuery.value.filter,f=>{filter.value=f||'全部'})
function show(id){navigate('predictions',{review:id,filter:filter.value==='全部'?'':filter.value})}
function close(){if(!busy.value)show('')}
function chooseFilter(value){filter.value=value;show('')}

watch([()=>selected.value?.id,()=>selected.value?.version],async ([id,version],prior,onCleanup)=>{
  let cancelled=false
  onCleanup(()=>cancelled=true)
  detail.value=null
  error.value=''
  if(!id)return
  if(prior?.[0]===id && !busy.value && note.value)notify('复核进度已更新，请核对后重新填写。')
  action.value=student?'提交反馈':admin?'转交':'安排随访'
  dueOn.value=note.value=nextDoctor.value=''
  loading.value=true
  try {
    const result=await api('/risk-reviews/'+id)
    if(cancelled)return
    if(result.version!==version){
      await refreshWorkspace()
      if(!cancelled)error.value='记录已更新，请关闭后重新打开。'
      return
    }
    detail.value=result
  } catch(e){if(!cancelled)error.value=e.message}
  finally{if(!cancelled)loading.value=false}
},{immediate:true})

// 【前端】【风险复核】依据选中学生的档案生成复核记录，打开详情查看依据。
// 【前端】 【病情预测管理】按选中学生的最新资料生成任务，资料未变时打开原记录。
async function generate(){
  if(busy.value)return
  busy.value=true
  error.value=''
  try {
    const result=await mutation('/risk-reviews',{studentId:student?currentUser.value.id:target.value})
    keyword.value=''
    filter.value='全部'
    show(result.id)
    notify(result.created?'已交给负责医生复核。':'资料和规则未变化，已打开原记录。')
  } catch(e){error.value=e.message}
  finally{busy.value=false}
}
// 【前端】【健康随访】根据当前角色和任务阶段提交处理意见或反馈。
// 【前端】【随访反馈】学生反馈和医生处理共用提交入口，依据版本防止覆盖。
async function process(){
  if(busy.value||!detail.value)return
  busy.value=true
  error.value=''
  try {
    // 【前端】 【病情预测】学生提交反馈时带上当前记录版本，只有医生安排随访时才发送日期。
    await mutation('/risk-reviews/'+selected.value.id,{
      version:detail.value.version,action:action.value,note:note.value.trim(),
      dueOn:action.value==='安排随访'?dueOn.value:undefined,doctorId:nextDoctor.value||undefined
    })
    notify(student?'反馈已交给医生。':admin?'已转交复核。':'处理意见已发布给学生。')
  } catch(e){
    if([403,409].includes(e.status))await refreshWorkspace().catch(()=>{})
    error.value=e.message
  } finally{busy.value=false}
}
</script>

<template>
  <div class="risk-reviews">
    <section class="panel review-intro">
      <div>
        <h2>{{student?'我的风险提示':doctor?'复核与随访':'风险复核任务'}}</h2>
        <p v-if="student">体检归档或计分问卷审核通过后，医生会收到复核任务。这里展示医生发布的意见，不提供诊断或发病概率。</p>
        <p v-else-if="doctor">先核对原始数据和适用条件，再发布处理意见。学生反馈后可继续随访或完成复核。</p>
        <p v-else>{{activeRule?activeRule.name+' · V'+activeRule.version+' 已启用。':'未启用风险提示规则，已暂停新任务。'}}已有任务保留当时的规则与处理进度。</p>
        <button v-if="student" class="link-button" @click="navigate('profile')">{{state.profile.shareRiskHistory?'病史已授权 · 管理授权':'病史未授权 · 前往个人资料'}}</button>
        <button v-if="admin" class="link-button" @click="navigate('rules')">管理评估规则 →</button>
      </div>
      <form v-if="!doctor" class="review-create" @submit.prevent="generate">
        <select v-if="admin" v-model="target" required aria-label="选择评估学生">
          <option value="" disabled>选择学生</option>
          <option v-for="u in students" :key="u.id" :value="u.id">{{u.name}} · {{u.number}}</option>
        </select>
        <button class="btn btn-primary" :disabled="busy||!hasRule||(admin&&!target)"><UiIcon name="plus" :size="16"/>按最新资料评估</button>
      </form>
    </section>
    <p v-if="error&&!selected" role="alert" class="form-error">{{error}}</p>
    <p v-if="routeQuery.review&&!selected" class="notice">该任务已转交或不在你的可见范围内。</p>
    <section class="panel review-list">
      <div class="review-filters">
        <nav aria-label="复核进度">
          <button v-for="key in ['全部','待复核','待随访','已反馈','已完成','已逾期']" :key="key"
            :aria-pressed="filter===key" @click="chooseFilter(key)">{{key}} <b>{{records.filter(r=>matches(r,key)).length}}</b></button>
        </nav>
        <input v-if="!student" type="search" aria-label="搜索复核任务" placeholder="学生、医生或来源" v-model="keyword"/>
      </div>
      <article v-for="r in filtered.slice((page-1)*6,page*6)" :key="r.id" class="review-row" :data-review="r.id">
        <div>
          <strong>{{student?r.triggerName:r.studentName}}</strong>
          <span class="review-pill" :class="{done:r.status==='已完成'}">{{r.status}}</span>
          <small>{{student?'':r.triggerName+' · '}}{{r.createdAt}} · {{r.doctorName}}医生</small>
        </div>
        <div class="review-source">
          {{[r.appointmentId?'体检':'',r.assessmentId?'问卷':''].filter(Boolean).join(' + ')}}
          <strong v-if="r.alertCount && !student">{{r.alertCount}} 项核对提示</strong>
          <small :class="{late:overdue(r)}">{{r.dueOn?(overdue(r)?'已逾期 · ':'')+'随访日期 '+r.dueOn:r.ruleName+' · V'+r.ruleVersion}}</small>
        </div>
        <button class="btn btn-small" :class="{'btn-primary':(student&&r.status==='待随访')||(doctor&&r.status!=='已完成')}" @click="show(r.id)">
          {{student&&r.status==='待随访'?'填写反馈':doctor&&r.status!=='已完成'?'查看并处理':'查看详情'}}
        </button>
      </article>
      <div v-if="!filtered.length" class="empty-state">
        <UiIcon name="shield" :size="29"/><h3>暂无{{filter==='全部'?'':filter}}记录</h3>
        <p v-if="!records.length&&!keyword">仅使用本人已归档的体检和已审核的计分问卷。</p>
        <button v-if="student&&!records.length" class="link-button" @click="navigate('surveys')">查看健康问卷 →</button>
      </div>
      <DataPager v-if="filtered.length>6" v-model:page="page" :total="filtered.length"/>
    </section>
  </div>

  <RecordDrawer v-if="selected" :title="student?'风险提示与随访':admin?'复核任务详情':'风险复核'"
    :subtitle="[selected.studentName,selected.doctorName+'医生',selected.status].join(' · ')" @close="close">
    <div class="review-detail">
      <p v-if="loading" role="status">正在读取复核记录…</p>
      <template v-if="detail">
        <section v-if="student&&selected.status==='待复核'" class="review-info">
          <h3>等待医生复核</h3><p>医生核对后，处理意见和本次评估依据会显示在这里。如有不适，请及时就医。</p>
        </section>
        <section v-if="detail.events.length">
          <h3>处理记录</h3>
          <ol class="review-timeline">
            <li v-for="event in detail.events" :key="event.version">
              <strong>{{event.action}}</strong> · {{event.actor}} <small>{{event.at}}</small>
              <p v-if="event.note">{{event.note}}</p>
              <b v-if="event.dueOn&&event.action==='安排随访'">随访日期 {{event.dueOn}}</b>
            </li>
          </ol>
        </section>
        <RiskEvidence v-if="detail.evidence" :evidence="detail.evidence" :student="student"/>
        <p v-if="admin">当前由{{selected.doctorName}}医生负责。仅可转交给本次体检归档或问卷审核的其他在用医生。管理页不展示病史与随访正文。</p>
        <details v-if="!student||detail.evidence" class="review-rule">
          <summary>评估规则 · {{detail.rule.reminder.name}} V{{detail.rule.reminder.version}}</summary>
          <p>{{detail.rule.method}} · {{displayLabel(detail.rule.reminder.description)}}</p>
          <p v-for="field in ['measurements','pressure','bmi','report','survey','history']" :key="field">{{detail.rule[field]}}</p>
          <p v-if="detail.rule.reminder.reviewSteps">复核要求 · {{detail.rule.reminder.reviewSteps}}</p>
          <a v-for="s in detail.rule.sources" :key="s.url" :href="s.url" target="_blank" rel="noopener noreferrer">{{s.title}} ↗</a>
        </details>

        <form v-if="showForm" class="review-form" @submit.prevent="process">
          <label v-if="admin" class="field">转交给
            <select required v-model="nextDoctor"><option value="" disabled>选择负责医生</option><option v-for="id in candidates" :key="id" :value="id">{{userName(id)}}</option></select>
          </label>
          <template v-else>
            <label v-if="doctor" class="field">处理方式
              <select v-model="action"><option>安排随访</option><option>完成复核</option></select>
            </label>
            <label v-if="doctor&&action==='安排随访'" class="field">随访日期<input type="date" required v-model="dueOn" :min="state.serverDate"/></label>
            <label class="field">{{student?'随访反馈':'复核意见与后续安排'}}
              <textarea v-model="note" required maxlength="1000" rows="4" :placeholder="student?'记录变化、复查情况或需要医生了解的问题':'请结合本次资料填写意见。提交后学生可见，完成复核后只读。'"></textarea>
            </label>
          </template>
          <button class="btn btn-primary" :disabled="busy||(!admin&&!note.trim())">{{submitLabel}}</button>
        </form>
      </template>
      <p v-if="error" role="alert" class="form-error">{{error}}</p>
    </div>
  </RecordDrawer>
</template>
