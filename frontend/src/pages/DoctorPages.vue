<script setup>
// 【前端】【医生工作台】分配接诊、体检登记、问卷审核和风险复核的页面与操作。
import RiskReviews from '../components/RiskReviews.vue'
import {scheduleEnded} from '../booking-utils.mjs'
import {examPhase,examTask,examMember} from '../appointment-utils.mjs'
import {archiveSummary, describeFacts, factGroups, summaryLimit} from '../consultation-facts.mjs'
import {useConversation} from '../use-conversation'
import {ref,computed,watch} from 'vue'
import UiIcon from '../components/UiIcon.vue'
import TableAction from '../components/TableAction.vue'
import StatusTag from '../components/StatusTag.vue'
import CheckupGuide from '../components/CheckupGuide.vue'
import HealthRecords from '../components/HealthRecords.vue'
import DataPager from '../components/DataPager.vue'
import ConsultationWorkspace from '../components/ConsultationWorkspace.vue'
import DoctorAppointments from '../components/DoctorAppointments.vue'
import DoctorOverview from '../components/DoctorOverview.vue'
import AnswerList from '../mobile/AnswerList.vue'
import DoctorAttendance from '../components/DoctorAttendance.vue'
import {reviewClosedVisit,currentUser,referralForm,reviewSubmissionApi,generateAiDraft,aiStatus,state,currentPage,routeQuery,replacePageQuery,navigate,DEMO_DAY,demoDateLabel,userName,hospitalName,typeName,scheduleFor,notify,openForm,confirmAction,acceptConsultation,endConsultation,log,uniqueId,nowText} from '../store'
defineProps({mobile:Boolean})
const titles={predictions:'风险复核',appointments:'体检预约',attendance:'签到与签退',overview:'医生工作台',consultations:'问诊处理',review:'问卷审核',results:'体检结果录入',records:'授权健康档案'}
const descriptions={predictions:'核实体检读数、问卷和已授权的病史，向学生反馈处理意见。',appointments:'处理本人排班的预约申请，核验到场后录入体检结果。',attendance:'发布到岗时间和接诊地点，让学生更方便找到你。',consultations:'及时接诊，认真回复，让每一次健康沟通都有回应。',review:'核对学生问卷答案，保留审核意见与评估依据。',results:'核对预约与学生信息，录入已完成体检的检查结果。',records:'查看授权范围内的学生健康记录，了解相关健康服务历史。'}
// 【前端】【问诊复核】待复核与医生已完成的记录分开计数，提交后继续定位原会话。
const queues=['待接诊','进行中','待复核','已结束']
// 【前端】【问诊处理】分流待接诊、进行中、学生结束后待复核和已结束的会话。
function visitQueue(c){
 if(c.studentEndedAt&&!c.closureReviewerId)return '待复核'
 return c.status
}
const consultTab=computed(()=>{
 const target=state.consultations.find(c=>c.id===routeQuery.value.consultation)
 const queue=target?visitQueue(target):routeQuery.value.queue
 return queues.includes(queue)?queue:'进行中'
})
const reviewQueue=computed(()=>state.consultations.filter(c=>visitQueue(c)==='待复核').sort((a,b)=>a.studentEndedAt.localeCompare(b.studentEndedAt)))
// 【前端】【复核问诊】医生核对学生主动结束的对话，选择复诊结论并给学生留言。
function reviewVisit(c){
 openForm({title:'复核学生问诊',description:'请先核对“'+consultationTitle(c)+'”的完整对话和已有的 AI 交接摘要。结果将同步给学生和管理员，提交后不能修改。',
  fields:[
   {key:'decision',label:'复核结果',type:'select',options:['建议复诊','暂不需要复诊'],wide:true,required:true},
   {key:'note',label:'给学生的意见',type:'textarea',wide:true,maxlength:500,placeholder:'建议复诊时，请说明后续安排，如时间、地点或需携带的资料。',hint:'建议复诊时必填，最多 500 字。',required:v=>v.decision==='建议复诊'}
  ],values:{decision:'',note:''},submitText:'确认复核',onSubmit:values=>reviewClosedVisit(c,values)})
}
function openQueue(queue){navigate('consultations',{queue})}
const reviewStatus=ref('待审核'),reviewDetail=ref(null),reviewComment=ref(''),reviewError=ref(''),page=ref(1),resultSearch=ref('')
const assignedSchedules=computed(()=>state.schedules.filter(s=>(s.doctorId===currentUser.value.id||examMember(s,currentUser.value.id))&&!scheduleEnded(s,state.serverDate||DEMO_DAY,state.serverTime)&&s.status==='开放'))
const waiting=computed(()=>state.consultations.filter(x=>x.status==='待接诊'))
const active=computed(()=>state.consultations.filter(x=>x.status==='进行中'&&x.doctorId===currentUser.value.id))
const myConsultations=computed(()=>consultTab.value==='待复核'?reviewQueue.value:state.consultations.filter(c=>visitQueue(c)===consultTab.value))
const {conversation,selectConversation,reply,chatError,send,pending}=useConversation(myConsultations,true)
// 【前端】【问卷审核】只列出分配给当前医生的问卷回答，并依据审核状态筛选。
const submissions=computed(()=>state.submissions.filter(x=>(x.surveySnapshot?.reviewerId||state.surveys.find(s=>s.id===x.surveyId)?.reviewerId)===currentUser.value.id))
const filteredSubmissions=computed(()=>submissions.value.filter(x=>!reviewStatus.value||x.status===reviewStatus.value))
const pendingSubmissions=computed(()=>submissions.value.filter(x=>!x.isSimulated&&x.status==='待审核'))
// 【前端】【体检分工】依据到场状态和分工区分待登记、待补录和待归档任务。
const examTabs=computed(()=>[
 ['all','全部'],['arrival','待到场'],['ready',assignedExams.value.some(a=>taskFor(a)?.label==='待汇总'&&phaseOf(a)==='ready')?'待录入或汇总':'待录入'],
 ...((routeQuery.value.phase==='submitted'||assignedExams.value.some(a=>phaseOf(a)==='submitted'))?[['submitted','已提交分项']]:[]),
 ['upcoming','未到日期'],['archived','已归档']
])
const examFilter=computed(()=>examTabs.value.some(([key])=>key===routeQuery.value.phase)?routeQuery.value.phase:'all')
const examDate=a=>scheduleFor(a.scheduleId)?.date
const taskFor=a=>examTask(a,scheduleFor(a.scheduleId),currentUser.value.id)
const phaseOf=a=>{
 const phase=examPhase(a,scheduleFor(a.scheduleId),state.serverDate||DEMO_DAY)
 return phase==='ready'&&taskFor(a)?.waiting?'submitted':phase
}
const assignedExams=computed(()=>state.appointments.filter(a=>{
 const slot=scheduleFor(a.scheduleId)
 if(slot?.team)return examMember(slot,currentUser.value.id)&&phaseOf(a)
 return slot?.hospitalId===currentUser.value.hospitalId && (!slot.doctorId||slot.doctorId===currentUser.value.id) && (!a.arrivedBy||a.arrivedBy===currentUser.value.id) && phaseOf(a)
}))
const countExams=key=>assignedExams.value.filter(a=>key==='all'||phaseOf(a)===key).length
const readyCount=computed(()=>countExams('ready'))
const resultGuide=computed(()=>assignedExams.value.find(a=>a.id===routeQuery.value.appointment))
const eligible=computed(()=>{
 const query=resultSearch.value.trim().toLowerCase()
 return assignedExams.value.filter(a=>(examFilter.value==='all'||phaseOf(a)===examFilter.value)&&
  (!query||[a.appointmentNumber,a.id,taskFor(a)?.description,userName(a.studentId),state.users.find(u=>u.id===a.studentId)?.number,typeName(scheduleFor(a.scheduleId)?.typeId),examDate(a)].join(' ').toLowerCase().includes(query)))
})
function showResults(phase){
 replacePageQuery('results',{phase:phase==='all'?'':phase})
}
function openTask(key){
 if(key==='review'){reviewStatus.value='待审核';page.value=1;navigate('review')}
 else if(key==='results'){resultSearch.value='';navigate('results',{phase:'ready'})}
 else openQueue(key==='waiting'?'待接诊':'进行中')
}
watch(currentPage,()=>{resultSearch.value=''})
const consultationTitle=c=>c?.isSimulated?'预置问诊 · '+c.subject:c?.subject||''
watch(reviewStatus,()=>{page.value=1;reviewDetail.value=null})
watch(currentPage,()=>{reviewDetail.value=null;reviewError.value=''})
// 【前端】【在线问诊】医生接管候诊，核实病史和问诊要点后填写归档意见。
function accept(c){confirmAction('接诊确认',`接诊后，你将成为“${consultationTitle(c)}”的负责医生。`,async()=>{await acceptConsultation(c);selectConversation(c.id)},'确认接诊')}
// 问诊归档常用语只补充处理意见，病历内容由负责医生核对后提交。
const summaryField={
 key:'summary',label:'病历摘要与处理意见',type:'textarea',required:true,wide:true,maxlength:summaryLimit,
 prefix:values=>describeFacts(values.facts),phraseHint:'处理建议可多选、可编辑',
 placeholder:'填写主要情况和处理意见，已选的问诊情况会一并归档。',
 phraseLabel:'归档常用语',
 phrases:[
  {label:'记录变化',text:'请记录不适出现的时间、持续时长和变化情况。'},
  {label:'补充病史',text:'请补充与本次问诊相关的既往病史和过敏史。'},
  {label:'整理用药',text:'请整理近期用药记录，注明药名、用量和使用时间。'},
  {label:'携带报告',text:'就诊时请携带相关检查报告。'},
  {label:'线下面诊',text:'建议到校医院面诊，进一步了解情况。'},
  {label:'复诊反馈',text:'复诊时请说明上次问诊后的变化和仍需解决的问题。'}
 ]
}
function finish(c,draft){
 const reviewing=draft!==undefined
 openForm({
  title:reviewing?'审核智能摘要草稿':'结束问诊并归档',
  description:reviewing?'请核对智能草稿，删除重复或与所选情况不符的内容后再归档。':'核对后归入学生健康档案，问诊将转为只读。',
  fields:[{key:'facts',type:'consultationFacts',groups:factGroups},{...summaryField,rows:reviewing?7:4}],
  values:{facts:{},summary:draft??''},
  submitText:reviewing?'确认摘要并归档':'结束并归档',
  onSubmit:async v=>{await endConsultation(c,archiveSummary(v.facts,v.summary));selectConversation(c.id)}
 })
}
// 【前端】【健康问卷】打开待审核答卷，提交审核结果或退回修改。
function openReview(s){reviewDetail.value=s;reviewComment.value=s.comment||'';reviewError.value=''}
// 【前端】功能模块 · 健康问卷审核与退回修改功能开发
// 【前端】 【问卷审核】提交通过或退回决定，退回时需说明补充要求。
function review(approve){const s=reviewDetail.value;reviewError.value='';if(!s||s.status!=='待审核'){reviewError.value='该提交已经审核。';return}if(!approve&&!reviewComment.value.trim()){reviewError.value='退回时请填写审核意见。';return}confirmAction(approve?'确认通过审核':'确认退回问卷',approve?'服务端将按原问卷快照和当前有效评分规则生成评估。':'退回后保留历史回答，学生可重新填写。',async()=>{await reviewSubmissionApi(s,approve,reviewComment.value);reviewDetail.value=null},approve?'通过审核':'确认退回')}
// 【前端】【体检登记】从待办定位预约，再将分项录入交给 ExamEntry。
// 【前端】 【体检结果录入】医生在任务列表选中预约后进入 ExamEntry，草稿和归档以该预约为准。
function recordResult(a){
 openForm({
  title:taskFor(a)?.action||'录入体检结果',
  description:[userName(a.studentId),a.guide?.typeName||typeName(scheduleFor(a.scheduleId)?.typeId),a.appointmentNumber].join(' · '),
  fields:[{type:'examEntry'}],
  values:{appointment:{...a},earliest:examDate(a),today:state.serverDate||DEMO_DAY}
 })
}
function surveyTitle(id){return state.surveys.find(q=>q.id===id)?.title||'健康问卷'}
function answerText(value){return (Array.isArray(value)?value.join('、'):value)||'未填写（选填）'}

// 【前端】【智能候诊】按当前会话生成仅供医生核对的交接草稿。
// 【前端】【智能摘要草稿】接诊医生核实并编辑生成的草稿，确认后才写入病历。
function aiDraft(c){
 confirmAction('生成智能问诊摘要','将本次问诊文字发送至深度求索。系统会移除已登记姓名、账号、手机号等身份信息；生成后请核对和编辑，确认归档才会保存为病历。',async()=>{
  const result=await generateAiDraft(c)
  finish(c,result.text)
  return false
 },'生成草稿')
}
</script>
<template>
 <div v-if="!['account','overview'].includes(currentPage)&&(!mobile||reviewDetail)" class="page-heading"><div><h1>{{titles[currentPage]}}</h1><p>{{descriptions[currentPage]}}</p></div><div class="heading-actions"><span class="date-pill"><UiIcon name="calendar" :size="16"/>今天 · {{demoDateLabel}}</span><button v-if="reviewDetail" class="btn" @click="reviewDetail=null">返回审核列表</button></div></div>
 <nav v-if="mobile&&['appointments','results'].includes(currentPage)" class="exam-nav" aria-label="体检服务">
  <button v-for="key in ['appointments','results']" :key="key" :aria-pressed="currentPage===key" @click="navigate(key)">{{titles[key]}}</button>
 </nav>
 <nav v-if="mobile && ['review','predictions'].includes(currentPage) && !reviewDetail" class="exam-nav" aria-label="审核服务">
  <button v-for="key in ['review','predictions']" :key="key" :aria-pressed="currentPage===key" @click="navigate(key)">{{titles[key]}}</button>
 </nav>
 <div v-if="currentPage==='overview'&&reviewQueue.length" class="closure-task notice"><UiIcon name="chat" :size="18"/><p>{{reviewQueue.length}} 条学生主动结束的问诊等待复核</p><button class="btn btn-small btn-soft" @click="openQueue('待复核')">去复核</button></div>
 <DoctorOverview v-if="currentPage==='overview'" :schedules="assignedSchedules" :waiting="waiting" :active="active"
  :pending="pendingSubmissions.length" :exams="readyCount" :consultation-title="consultationTitle"
  @task="openTask" @accept="accept" @open="selectConversation"/>
 <DoctorAppointments v-else-if="currentPage==='appointments'"/>
 <DoctorAttendance v-else-if="currentPage==='attendance'"/>
 <template v-else-if="currentPage==='consultations'">
  <section class="panel">
   <div class="tabs visit-tabs"><button v-for="t in queues" :key="t" :class="{active:consultTab===t}" @click="openQueue(t)">{{t}}<span class="count-pill">{{state.consultations.filter(c=>visitQueue(c)===t).length}}</span></button></div>
   <ConsultationWorkspace :conversations="myConsultations" :conversation="conversation" mode="doctor" :list-title="consultTab==='待接诊'?'待接诊队列':consultTab==='待复核'?'学生结束 · 待复核':'我负责的问诊'" v-model:reply="reply" :error="chatError" :send="send" :pending="pending" @select="selectConversation">
    <template #actions><button v-if="conversation?.status==='待接诊'" class="btn btn-primary btn-small" @click="accept(conversation)">接诊此问诊</button><button v-if="consultTab==='待复核'&&conversation" class="btn btn-primary btn-small" @click="reviewVisit(conversation)">复核问诊</button><button v-else-if="conversation?.status==='已结束'&&!conversation.studentEndedAt&&conversation.doctorId===currentUser.id&&!conversation.isSimulated" class="btn btn-small btn-soft" @click="referralForm(conversation.id)">转诊建议</button><template v-else-if="conversation?.status==='进行中'"><button v-if="aiStatus.configured" class="btn btn-small btn-soft" @click="aiDraft(conversation)">智能摘要草稿</button><button class="btn btn-small" @click="finish(conversation)">结束问诊</button></template></template>
   </ConsultationWorkspace>
  </section>
  <div class="notice"><UiIcon name="shield" :size="16"/><p>学生主动结束后，请在“待复核”核对对话并反馈复诊意见。医生结束问诊时请填写病历摘要并归档。</p></div>
 </template>
 <RiskReviews v-else-if="currentPage==='predictions'"/>
 <template v-else-if="currentPage==='review'"><section v-if="reviewDetail" class="panel"><div class="survey-intro"><h2>{{reviewDetail.surveySnapshot?.title||surveyTitle(reviewDetail.surveyId)}}</h2><p>{{userName(reviewDetail.studentId)}}　·　{{reviewDetail.id}}　·　问卷版本 V{{reviewDetail.version}}<br>提交时间：{{reviewDetail.createdAt}}</p></div><div class="survey-form"><div v-if="reviewDetail.isSimulated" class="simulation-banner"><p><strong>预置记录</strong>未经医生核验，不代表学生健康情况。</p></div><p v-if="!reviewDetail.questionSnapshot" class="notice">历史题目快照未保存，仅保留原审核结果。</p><div v-for="(q,i) in reviewDetail.questionSnapshot||[]" :key="q.id" class="question"><div class="question-title">{{i+1}}. {{q.title}}<small>{{q.type}}</small></div><p class="bubble">{{answerText(reviewDetail.answers[q.id])}}</p></div><label v-if="reviewDetail.status==='待审核'||!reviewDetail.isSimulated" class="field">审核意见<textarea v-model="reviewComment" :disabled="reviewDetail.status!=='待审核'" rows="3" placeholder="填写核对说明；退回时请清楚说明需要补充的内容。" maxlength="500"></textarea></label><p v-if="reviewError" class="form-error" role="alert">{{reviewError}}</p><div v-if="reviewDetail.status==='待审核'" class="editor-actions"><button class="btn btn-primary" @click="review(true)"><UiIcon name="check" :size="16"/>通过审核</button><button class="btn btn-danger" @click="review(false)">退回修改</button></div><div class="notice"><UiIcon name="info" :size="16"/><p>评估只使用保存的答案快照与评分依据，审核页面不直接录入总分。</p></div></div></section><section v-else class="panel"><div class="filters"><label class="filter-field">审核状态<select aria-label="审核状态" v-model="reviewStatus"><option value="">全部状态</option><option v-for="s in ['待审核','已通过','已退回','模拟已归档']" :key="s" :value="s">{{s==='模拟已归档'?'预置记录（已归档）':s}}</option></select></label><span class="filter-spacer"></span><span class="table-count">仅展示分配给当前医生的问卷提交</span></div>
  <AnswerList v-if="mobile" doctor :items="filteredSubmissions.slice((page-1)*6,page*6)" @open="openReview"/>
  <div v-else class="table-wrap"><table><thead><tr><th>学生信息</th><th>问卷名称</th><th>版本</th><th>提交时间</th><th>状态</th><th>操作</th></tr></thead><tbody><tr v-for="s in filteredSubmissions.slice((page-1)*6,page*6)" :key="s.id"><td><strong>{{userName(s.studentId)}}</strong><small>{{state.users.find(u=>u.id===s.studentId)?.number}}</small><small v-if="s.isSimulated" class="simulation-pill">预置记录</small></td><td>{{surveyTitle(s.surveyId)}}<small>{{s.id}}</small></td><td>V{{s.version}}</td><td>{{s.createdAt}}</td><td><StatusTag :value="s.status"/></td><td><button class="btn btn-small" :class="s.status==='待审核'?'btn-primary':''" @click="openReview(s)">{{s.status==='待审核'?'审核答案':'查看详情'}}</button></td></tr></tbody></table><div v-if="!filteredSubmissions.length" class="empty-state"><UiIcon name="clipboard" :size="38"/><h3>暂无{{reviewStatus==='模拟已归档'?'预置':reviewStatus}}问卷</h3><p>新的问卷提交将展示在这里。</p></div></div><DataPager v-model:page="page" :total="filteredSubmissions.length"/></section></template>
 <template v-else-if="currentPage==='results'"><div v-if="routeQuery.appointment" class="exam-guide-nav">
   <button class="btn btn-small" @click="showResults(examFilter)"><UiIcon name="chevron" style="transform:rotate(180deg)" :size="15"/>返回体检列表</button>
   <strong v-if="resultGuide">{{userName(resultGuide.studentId)}} · {{typeName(scheduleFor(resultGuide.scheduleId)?.typeId)}}</strong>
   <span v-else role="status">未找到可查看的预约，请重新选择。</span>
  </div>
  <div v-if="resultGuide&&phaseOf(resultGuide)==='ready'" class="exam-guide-nav"><button class="btn btn-primary" @click="recordResult(resultGuide)">{{taskFor(resultGuide)?.action||(resultGuide.hasExamDraft?'继续录入本次体检结果':'录入本次体检结果')}}</button></div>
  <CheckupGuide v-if="resultGuide" :appointment="resultGuide" class="section-gap"/>
  <section class="panel">
   <div class="tabs exam-tabs" role="group" aria-label="体检进度">
    <button v-for="[id,label] in examTabs" :key="id" :aria-pressed="examFilter===id" :class="{active:examFilter===id}" @click="showResults(id)">{{label}}<span class="count-pill">{{countExams(id)}}</span></button>
   </div>
   <div class="filters"><label class="filter-field grow">搜索学生或预约编号<div class="search-input"><UiIcon name="search" :size="16"/><input v-model="resultSearch" placeholder="姓名、账号、预约编号、项目或日期" aria-label="搜索体检预约"/></div></label><span class="filter-spacer"></span><span class="table-count">当前科室：{{hospitalName(currentUser.hospitalId)}}</span></div>
  <div v-if="mobile" class="mobile-exams">
   <article v-for="a in eligible" :key="a.id">
    <header><strong>{{userName(a.studentId)}} · {{a.guide?.typeName||typeName(scheduleFor(a.scheduleId)?.typeId)}}</strong><StatusTag :value="a.status"/></header>
    <p v-if="taskFor(a)">{{taskFor(a).description}}</p>
    <p>{{a.examDate||scheduleFor(a.scheduleId)?.date}}　{{a.appointmentNumber}}</p>
    <div><button class="btn" @click="navigate('results',{appointment:a.id,phase:examFilter})">服务安排</button>
     <button v-if="phaseOf(a)==='ready'" class="btn btn-primary" @click="recordResult(a)">{{taskFor(a)?.action||(a.hasExamDraft?'继续录入':'录入结果')}}</button><small v-else-if="phaseOf(a)==='submitted'">已提交，等待组长归档</small>
     <button v-else-if="phaseOf(a)==='archived'" class="btn btn-soft" @click="navigate('records',{student:a.studentId,source:a.id})">健康档案</button>
     <button v-else-if="phaseOf(a)==='arrival'" class="btn btn-soft btn-small" @click="navigate('appointments',{appointment:a.id})">前往核验</button><small v-else>体检当天核验后可录入</small>
    </div>
   </article>
   <p v-if="!eligible.length" class="empty-state">暂无匹配的体检预约</p>
  </div>
  <div v-else class="table-wrap"><table><thead><tr><th>学生</th><th>预约编号</th><th>体检类型</th><th>预约日期</th><th>状态</th><th>操作</th></tr></thead><tbody><tr v-for="a in eligible" :key="a.id"><td><strong>{{userName(a.studentId)}}</strong><small>{{state.users.find(u=>u.id===a.studentId)?.number}}</small></td><td>{{a.appointmentNumber}}</td><td>{{a.guide?.typeName||typeName(scheduleFor(a.scheduleId)?.typeId)}}<small v-if="taskFor(a)">{{taskFor(a).description}}</small></td><td>{{a.examDate||scheduleFor(a.scheduleId)?.date}}</td><td><StatusTag :value="a.status"/></td><td><div class="table-actions"><TableAction @click="navigate('results',{appointment:a.id,phase:examFilter})" icon="calendar">服务安排</TableAction><button v-if="phaseOf(a)==='ready'" class="btn btn-small btn-primary" @click="recordResult(a)">{{taskFor(a)?.action||(a.hasExamDraft?'继续录入':'录入结果')}}</button><small v-else-if="phaseOf(a)==='submitted'">已提交，等待组长归档</small><TableAction v-else-if="phaseOf(a)==='archived'" @click="navigate('records',{student:a.studentId,source:a.id})" icon="folder">查看健康档案</TableAction><button v-else-if="phaseOf(a)==='arrival'" class="btn btn-soft btn-small" @click="navigate('appointments',{appointment:a.id})">前往核验</button><small v-else>体检当天核验后可录入</small></div></td></tr></tbody></table><div v-if="!eligible.length" class="empty-state"><UiIcon name="pulse" :size="36"/><h3>暂无匹配的体检预约</h3><p>可切换上方分类，或清除搜索条件查看其他安排。</p></div></div></section><div class="notice"><UiIcon name="shield" :size="17"/><p>录入前请核对学生身份与测量日期。个人排班由负责医生归档。组内医生分别提交本人项目，全组提交后由组长审核归档，学生即可查看完整报告。如需进一步沟通，可在报告中建议问诊。院外转诊建议由接诊医生在病历归档后填写。</p></div></template>
 <HealthRecords v-else-if="currentPage==='records'"/>
</template>

<style scoped>
.exam-nav{display:flex;gap:6px;background:#fff;padding:5px;border-radius:12px;margin-bottom:14px}
.exam-nav button{flex:1;padding:12px 4px;color:#455e7c;border-radius:8px;font-size:14px}
.exam-nav [aria-pressed=true]{background:#eaf2ff;color:#1456c5;font-weight:700}
.doctor-task{text-align:left;color:inherit;cursor:pointer}
.doctor-task:is(:hover,:focus-visible){border-color:#83afff;background:#f9fbff}
.exam-guide-nav{display:flex;flex-wrap:wrap;align-items:center;gap:12px;margin-bottom:14px}
.closure-task{align-items:center;margin:0 0 14px;flex-wrap:wrap}
.closure-task p{flex:1;min-width:120px}
@media(max-width:600px){
 .visit-tabs.tabs{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:0;padding:0}
 .visit-tabs.tabs>button{display:flex;flex-direction:column;align-items:center;gap:3px;padding:7px 0;font-size:13px;min-width:0}
 .visit-tabs .count-pill{margin:0}
}
.exam-tabs{display:flex;flex-wrap:wrap}
@media(max-width:760px){
  .exam-tabs{display:grid;grid-template-columns:repeat(5,minmax(0,1fr));gap:0;padding:0 4px}
  .exam-tabs.tabs>button{display:flex;min-height:62px;flex-direction:column;align-items:center;gap:4px;font-size:13px;min-width:0;padding:10px 0}
  .exam-tabs .count-pill{margin:0}
}
</style>
