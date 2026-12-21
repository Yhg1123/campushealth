<script setup>
import {scheduleEnded} from '../booking-utils.mjs'
import {examPhase} from '../appointment-utils.mjs'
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
import AppointmentNotices from '../components/AppointmentNotices.vue'
import DoctorHome from '../mobile/DoctorHome.vue'
import AnswerList from '../mobile/AnswerList.vue'
import DoctorAttendance from '../components/DoctorAttendance.vue'
import {currentUser,referralForm,reviewSubmissionApi,saveExamResult,generateAiDraft,aiStatus,state,currentPage,routeQuery,replacePageQuery,navigate,DEMO_DAY,demoDateLabel,userName,hospitalName,typeName,scheduleFor,notify,openForm,confirmAction,acceptConsultation,endConsultation,log,uniqueId,nowText} from '../store'
defineProps({mobile:Boolean})
const titles={appointments:'体检预约',attendance:'签到与签退',overview:'医生工作台',consultations:'问诊处理',review:'问卷审核',results:'体检结果录入',records:'授权健康档案'}
const descriptions={appointments:'处理本人排班的预约申请，核验到场后录入体检结果。',attendance:'发布到岗时间和接诊地点，让学生更方便找到你。',overview:'欢迎回来。这里是今天需要你关注的健康服务。',consultations:'及时接诊，认真回复，让每一次健康沟通都有回应。',review:'核对学生问卷答案，保留审核意见与评估依据。',results:'核对预约与学生信息，录入已完成体检的检查结果。',records:'查看授权范围内的学生健康记录，了解相关健康服务历史。'}
const consultTab=computed(()=>{
 const target=state.consultations.find(c=>c.id===routeQuery.value.consultation)
 if(target&&(target.status==='待接诊'||target.doctorId===currentUser.value.id)&&['待接诊','进行中','已结束'].includes(target.status))return target.status
 const queue=routeQuery.value.queue
 return ['待接诊','进行中','已结束'].includes(queue)?queue:'进行中'
})
function openQueue(queue){navigate('consultations',{queue})}
const reviewStatus=ref('待审核'),reviewDetail=ref(null),reviewComment=ref(''),reviewError=ref(''),page=ref(1),resultSearch=ref('')
const assignedSchedules=computed(()=>state.schedules.filter(s=>s.doctorId===currentUser.value.id&&!scheduleEnded(s,state.serverDate||DEMO_DAY,state.serverTime)&&s.status==='开放'))
const waiting=computed(()=>state.consultations.filter(x=>x.status==='待接诊'))
const active=computed(()=>state.consultations.filter(x=>x.status==='进行中'&&x.doctorId===currentUser.value.id))
const myConsultations=computed(()=>state.consultations.filter(x=>consultTab.value==='待接诊'?x.status==='待接诊':x.doctorId===currentUser.value.id&&x.status===consultTab.value))
const {conversation,selectConversation,reply,chatError,send,pending}=useConversation(myConsultations,true)
const submissions=computed(()=>state.submissions.filter(x=>(x.surveySnapshot?.reviewerId||state.surveys.find(s=>s.id===x.surveyId)?.reviewerId)===currentUser.value.id))
const filteredSubmissions=computed(()=>submissions.value.filter(x=>!reviewStatus.value||x.status===reviewStatus.value))
const pendingSubmissions=computed(()=>submissions.value.filter(x=>!x.isSimulated&&x.status==='待审核'))
const examTabs=[['all','全部'],['arrival','待到场'],['ready','待录入'],['upcoming','未到日期'],['archived','已归档']]
const examFilter=computed(()=>examTabs.some(([key])=>key===routeQuery.value.phase)?routeQuery.value.phase:'all')
const examDate=a=>scheduleFor(a.scheduleId)?.date
const phaseOf=a=>examPhase(a,scheduleFor(a.scheduleId),state.serverDate||DEMO_DAY)
const assignedExams=computed(()=>state.appointments.filter(a=>{
 const slot=scheduleFor(a.scheduleId)
 return slot?.hospitalId===currentUser.value.hospitalId && (!slot.doctorId||slot.doctorId===currentUser.value.id) && (!a.arrivedBy||a.arrivedBy===currentUser.value.id) && phaseOf(a)
}))
const countExams=key=>assignedExams.value.filter(a=>key==='all'||phaseOf(a)===key).length
const readyCount=computed(()=>countExams('ready'))
const resultGuide=computed(()=>assignedExams.value.find(a=>a.id===routeQuery.value.appointment))
const eligible=computed(()=>{
 const query=resultSearch.value.trim().toLowerCase()
 return assignedExams.value.filter(a=>(examFilter.value==='all'||phaseOf(a)===examFilter.value)&&
  (!query||[a.appointmentNumber,a.id,userName(a.studentId),state.users.find(u=>u.id===a.studentId)?.number,typeName(scheduleFor(a.scheduleId)?.typeId),examDate(a)].join(' ').toLowerCase().includes(query)))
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
const tasks=computed(()=>[
 {id:'waiting',label:'待接诊问诊',value:waiting.value.length,icon:'chat',color:'amber',note:'查看待接诊队列'},
 {id:'active',label:'我负责的问诊',value:active.value.length,icon:'pulse',color:'blue',note:'继续回复学生'},
 {id:'review',label:'待审核问卷',value:pendingSubmissions.value.length,icon:'clipboard',color:'purple',note:'核对答案与资料'},
 {id:'results',label:'待录入体检结果',value:readyCount.value,icon:'folder',color:'',note:'查看已核验到场的预约'}
])
const consultationTitle=c=>c?.isSimulated?'案例沟通 · '+String(c.subject||'').replace(/^课程模拟\s*·\s*/,''):c?.subject||''
watch(reviewStatus,()=>{page.value=1;reviewDetail.value=null})
watch(currentPage,()=>{reviewDetail.value=null;reviewError.value=''})
function accept(c){confirmAction('接诊确认',`接诊后，你将成为“${consultationTitle(c)}”的负责医生。`,async()=>{await acceptConsultation(c);selectConversation(c.id)},'确认接诊')}
function finish(c){openForm({title:'结束问诊并归档',description:'结束后问诊仅可查看。病历摘要将同步加入该学生的健康档案。',fields:[{key:'summary',label:'病历摘要与处理意见',type:'textarea',required:true,wide:true,rows:5}],submitText:'结束并归档',onSubmit:async v=>{await endConsultation(c,v.summary);selectConversation(c.id)}})}
function openReview(s){reviewDetail.value=s;reviewComment.value=s.comment||'';reviewError.value=''}
// 功能模块 · 健康问卷审核与退回修改功能开发
function review(approve){const s=reviewDetail.value;reviewError.value='';if(!s||s.status!=='待审核'){reviewError.value='该提交已经审核。';return}if(!approve&&!reviewComment.value.trim()){reviewError.value='退回时请填写审核意见。';return}confirmAction(approve?'确认通过审核':'确认退回问卷',approve?'服务端将按原问卷快照和当前有效评分规则生成评估。':'退回后保留历史回答，学生可重新填写。',async()=>{await reviewSubmissionApi(s,approve,reviewComment.value);reviewDetail.value=null},approve?'通过审核':'确认退回')}
function recordResult(a){const copy={...a};openForm({title:'录入体检结果',description:`${userName(a.studentId)} · ${a.guide?.typeName||typeName(scheduleFor(a.scheduleId)?.typeId)} · ${a.appointmentNumber}。请确认学生已完成本次体检。`,fields:[{key:'height',label:'身高（cm）',type:'number',required:true,min:50,max:250},{key:'weight',label:'体重（kg）',type:'number',required:true,min:10,max:300},{key:'systolic',label:'收缩压（mmHg）',type:'number',required:true,min:40,max:260},{key:'diastolic',label:'舒张压（mmHg）',type:'number',required:true,min:20,max:200},{key:'date',label:'测量日期',type:'date',min:examDate(a),max:state.serverDate||DEMO_DAY,required:true,wide:true},{key:'summary',label:'检查摘要与说明',type:'textarea',required:true,wide:true},{key:'recommendConsultation',type:'checkbox',wide:true,label:'建议学生就本次报告咨询医生',hint:'只在报告中提示，学生可自行决定是否发起问诊。'}],values:{date:state.serverDate||DEMO_DAY},submitText:'保存结果并归档',onSubmit:v=>saveExamResult(copy,v)})}
function surveyTitle(id){return state.surveys.find(q=>q.id===id)?.title||'健康问卷'}
function answerText(value){const clean=item=>String(item||'').replace(/^课程模拟回答：\s*/,'').replace(/；不代表组员实际情况。$/,'');return Array.isArray(value)?value.map(clean).join('、')||'未填写（选填）':value?clean(value):'未填写（选填）'}

function aiDraft(c){confirmAction('生成智能问诊摘要','将本次问诊文字发送至深度求索。系统会移除已登记姓名、账号、手机号等身份信息；生成后请核对和编辑，确认归档才会保存为病历。',async()=>{const result=await generateAiDraft(c);openForm({title:'审核智能摘要草稿',description:'请根据实际问诊核对内容，修正后再归档。智能生成的内容不能替代医生判断。',fields:[{key:'summary',label:'病历摘要与处理意见',type:'textarea',required:true,wide:true,rows:10,maxlength:4000}],values:{summary:result.text},submitText:'确认摘要并归档',onSubmit:async v=>{await endConsultation(c,v.summary);selectConversation(c.id)}});return false},'生成草稿')}
</script>
<template>
 <div v-if="currentPage!=='account'&&(!mobile||reviewDetail)" class="page-heading"><div><h1>{{titles[currentPage]}}</h1><p>{{descriptions[currentPage]}}</p></div><div class="heading-actions"><span class="date-pill"><UiIcon name="calendar" :size="16"/>今天 · {{demoDateLabel}}</span><button v-if="reviewDetail" class="btn" @click="reviewDetail=null">返回审核列表</button></div></div>
 <template v-if="currentPage==='overview'">
  <AppointmentNotices/>
  <DoctorAppointments compact/>
 </template>
 <nav v-if="mobile&&['appointments','results'].includes(currentPage)" class="exam-nav" aria-label="体检服务">
  <button v-for="key in ['appointments','results']" :key="key" :aria-pressed="currentPage===key" @click="navigate(key)">{{titles[key]}}</button>
 </nav>
 <DoctorHome v-if="mobile&&currentPage==='overview'" :schedules="assignedSchedules" :waiting="waiting.length" :active="active.length"
  :pending="pendingSubmissions.length" :exams="readyCount"
  @queue="openQueue" @task="openTask"/>
 <template v-else-if="currentPage==='overview'"><DoctorAttendance compact/><section class="welcome-hero"><div><span class="eyebrow">今日接诊</span><h2>每一次认真回应，都是一份守护</h2><p>从问诊接收到结果归档，让校园健康服务更有温度。</p><button class="btn hero-cta" @click="openQueue('待接诊')">查看待接诊<UiIcon name="arrow" :size="14"/></button></div><img class="welcome-photo" src="/images/campus-running.jpg" alt="" loading="lazy"/></section><div class="stats-grid"><button type="button" v-for="s in tasks" :key="s.id" @click="openTask(s.id)" class="panel stat doctor-task"><div><p class="stat-label">{{s.label}}</p><strong class="stat-value">{{String(s.value).padStart(2,'0')}}<small>项</small></strong><p class="stat-note">{{s.note}}</p></div><span class="soft-icon" :class="s.color"><UiIcon :name="s.icon" :size="22"/></span></button></div><div class="two-column"><div><section class="panel"><div class="panel-head"><h2>待处理问诊</h2><TableAction @click="openQueue('待接诊')" icon="chevron" tone="neutral">查看全部</TableAction></div><div class="panel-body"><article v-for="c in waiting.slice(0,3)" :key="c.id" class="record-row"><span class="avatar">{{userName(c.studentId).slice(0,1)}}</span><div style="flex:1"><h3>{{consultationTitle(c)}}</h3><p>{{userName(c.studentId)}} · {{c.createdAt}}</p></div><button class="btn btn-small btn-soft" @click="accept(c)">立即接诊</button></article><div v-if="!waiting.length" class="empty-state"><p>暂无待接诊问诊。</p></div></div></section><section class="panel section-gap"><div class="panel-head"><h2>工作入口</h2><span class="table-count">有序处理每一项服务</span></div><div class="panel-body task-grid"><button v-for="q in [['consultations','问诊处理','chat',active.length],['review','问卷审核','clipboard',pendingSubmissions.length],['results','体检录入','pulse',readyCount]]" :key="q[0]" class="panel task-item" @click="openTask(q[0])"><span class="soft-icon"><UiIcon :name="q[2]"/></span><div><strong>{{q[3]}}</strong><p>{{q[1]}}</p></div></button></div></section></div><aside><section class="panel"><div class="panel-head"><h2>我的工作信息</h2><UiIcon name="hospital" :size="18" class="text-teal"/></div><div class="panel-body"><div class="profile-hero" style="padding:0 0 20px"><span class="avatar doctor" style="width:48px;height:48px;font-size:20px">{{currentUser.name.slice(0,1)}}</span><div><h2>{{currentUser.name}}</h2><p>{{currentUser.username}} · 健康服务</p></div></div><div class="info-line"><span>所属科室</span><strong>{{hospitalName(currentUser.hospitalId)}}</strong></div><div class="info-line"><span>服务状态</span><StatusTag value="启用"/></div><div class="info-line"><span>已分配开放排班</span><strong>{{assignedSchedules.length}} 个</strong></div><div v-for="s in assignedSchedules.slice(0,3)" :key="s.id" class="record-row"><div><h3>{{typeName(s.typeId)}}</h3><p>{{s.date}} {{s.start}}–{{s.end}}</p><p>{{s.checkinLocation||state.hospitals.find(h=>h.id===s.hospitalId)?.address}}</p></div></div></div></section><section class="panel section-gap"><div class="panel-head"><h2>处理提醒</h2><UiIcon name="shield" :size="18" class="text-teal"/></div><div class="panel-body"><p class="front-note">结束问诊前请补充完整病历摘要。问卷退回需要填写清晰的修改意见。体检结果保存后同步更新预约与健康档案。</p></div></section></aside></div></template>
 <DoctorAppointments v-else-if="currentPage==='appointments'"/>
 <DoctorAttendance v-else-if="currentPage==='attendance'"/>
 <template v-else-if="currentPage==='consultations'">
  <section class="panel">
   <div class="tabs"><button v-for="t in ['待接诊','进行中','已结束']" :key="t" :class="{active:consultTab===t}" @click="openQueue(t)">{{t}}<span class="count-pill">{{t==='待接诊'?waiting.length:state.consultations.filter(x=>x.status===t&&x.doctorId===currentUser.id).length}}</span></button></div>
   <ConsultationWorkspace :conversations="myConsultations" :conversation="conversation" mode="doctor" :list-title="consultTab==='待接诊'?'待接诊队列':'我负责的问诊'" v-model:reply="reply" :error="chatError" :send="send" :pending="pending" @select="selectConversation">
    <template #actions><button v-if="conversation?.status==='待接诊'" class="btn btn-primary btn-small" @click="accept(conversation)">接诊此问诊</button><button v-if="conversation?.status==='已结束'&&conversation.doctorId===currentUser.id&&!conversation.isSimulated" class="btn btn-small btn-soft" @click="referralForm(conversation.id)">转诊建议</button><template v-else-if="conversation?.status==='进行中'"><button v-if="aiStatus.configured" class="btn btn-small btn-soft" @click="aiDraft(conversation)">智能摘要草稿</button><button class="btn btn-small" @click="finish(conversation)">结束问诊</button></template></template>
   </ConsultationWorkspace>
  </section>
  <div class="notice"><UiIcon name="shield" :size="16"/><p>只有负责医生可以回复与结束问诊。结束前请补充病历摘要与处理意见，归档后保留完整沟通记录。</p></div>
 </template>
 <template v-else-if="currentPage==='review'"><section v-if="reviewDetail" class="panel"><div class="survey-intro"><h2>{{reviewDetail.surveySnapshot?.title||surveyTitle(reviewDetail.surveyId)}}</h2><p>{{userName(reviewDetail.studentId)}}　·　{{reviewDetail.id}}　·　问卷版本 V{{reviewDetail.version}}<br>提交时间：{{reviewDetail.createdAt}}</p></div><div class="survey-form"><div v-if="reviewDetail.isSimulated" class="simulation-banner"><p><strong>案例资料</strong>这份内容用于展示问卷审核流程，尚未经过医生核验，不代表学生真实健康情况。</p></div><p v-if="!reviewDetail.questionSnapshot" class="notice">历史题目快照未保存，仅保留原审核结果。</p><div v-for="(q,i) in reviewDetail.questionSnapshot||[]" :key="q.id" class="question"><div class="question-title">{{i+1}}. {{q.title}}<small>{{q.type}}</small></div><p class="bubble">{{answerText(reviewDetail.answers[q.id])}}</p></div><label class="field">审核意见<textarea v-model="reviewComment" :disabled="reviewDetail.status!=='待审核'" rows="3" placeholder="填写核对说明；退回时请清楚说明需要补充的内容。" maxlength="500"></textarea></label><p v-if="reviewError" class="form-error" role="alert">{{reviewError}}</p><div v-if="reviewDetail.status==='待审核'" class="editor-actions"><button class="btn btn-primary" @click="review(true)"><UiIcon name="check" :size="16"/>通过审核</button><button class="btn btn-danger" @click="review(false)">退回修改</button></div><div class="notice"><UiIcon name="info" :size="16"/><p>评估只使用保存的答案快照与评分依据，审核页面不直接录入总分。</p></div></div></section><section v-else class="panel"><div class="filters"><label class="filter-field">审核状态<select v-model="reviewStatus"><option value="">全部状态</option><option v-for="s in ['待审核','已通过','已退回','模拟已归档']" :key="s">{{s==='模拟已归档'?'案例已归档':s}}</option></select></label><span class="filter-spacer"></span><span class="table-count">仅展示分配给当前医生的问卷提交</span></div>
  <AnswerList v-if="mobile" doctor :items="filteredSubmissions.slice((page-1)*6,page*6)" @open="openReview"/>
  <div v-else class="table-wrap"><table><thead><tr><th>学生信息</th><th>问卷名称</th><th>版本</th><th>提交时间</th><th>状态</th><th>操作</th></tr></thead><tbody><tr v-for="s in filteredSubmissions.slice((page-1)*6,page*6)" :key="s.id"><td><strong>{{userName(s.studentId)}}</strong><small>{{state.users.find(u=>u.id===s.studentId)?.number}}</small><small v-if="s.isSimulated" class="simulation-pill">案例资料</small></td><td>{{surveyTitle(s.surveyId)}}<small>{{s.id}}</small></td><td>V{{s.version}}</td><td>{{s.createdAt}}</td><td><StatusTag :value="s.status"/></td><td><button class="btn btn-small" :class="s.status==='待审核'?'btn-primary':''" @click="openReview(s)">{{s.status==='待审核'?'审核答案':'查看详情'}}</button></td></tr></tbody></table><div v-if="!filteredSubmissions.length" class="empty-state"><UiIcon name="clipboard" :size="38"/><h3>暂无{{reviewStatus||''}}问卷</h3><p>新的问卷提交将展示在这里。</p></div></div><DataPager v-model:page="page" :total="filteredSubmissions.length"/></section></template>
 <template v-else-if="currentPage==='results'"><div v-if="routeQuery.appointment" class="exam-guide-nav">
   <button class="btn btn-small" @click="showResults(examFilter)"><UiIcon name="chevron" style="transform:rotate(180deg)" :size="15"/>返回体检列表</button>
   <strong v-if="resultGuide">{{userName(resultGuide.studentId)}} · {{typeName(scheduleFor(resultGuide.scheduleId)?.typeId)}}</strong>
   <span v-else role="status">未找到可查看的预约，请重新选择。</span>
  </div>
  <div v-if="resultGuide&&phaseOf(resultGuide)==='ready'" class="exam-guide-nav"><button class="btn btn-primary" @click="recordResult(resultGuide)">录入本次体检结果</button></div>
  <CheckupGuide v-if="resultGuide" :appointment="resultGuide" class="section-gap"/>
  <section class="panel">
   <div class="tabs exam-tabs" role="group" aria-label="体检进度">
    <button v-for="[id,label] in examTabs" :key="id" :aria-pressed="examFilter===id" :class="{active:examFilter===id}" @click="showResults(id)">{{label}}<span class="count-pill">{{countExams(id)}}</span></button>
   </div>
   <div class="filters"><label class="filter-field grow">搜索学生或预约编号<div class="search-input"><UiIcon name="search" :size="16"/><input v-model="resultSearch" placeholder="姓名、账号、预约编号、项目或日期" aria-label="搜索体检预约"/></div></label><span class="filter-spacer"></span><span class="table-count">当前科室：{{hospitalName(currentUser.hospitalId)}}</span></div>
  <div v-if="mobile" class="mobile-exams">
   <article v-for="a in eligible" :key="a.id">
    <header><strong>{{userName(a.studentId)}} · {{a.guide?.typeName||typeName(scheduleFor(a.scheduleId)?.typeId)}}</strong><StatusTag :value="a.status"/></header>
    <p>{{a.examDate||scheduleFor(a.scheduleId)?.date}}　{{a.appointmentNumber}}</p>
    <div><button class="btn" @click="navigate('results',{appointment:a.id,phase:examFilter})">服务安排</button>
     <button v-if="phaseOf(a)==='ready'" class="btn btn-primary" @click="recordResult(a)">录入结果</button>
     <button v-else-if="phaseOf(a)==='archived'" class="btn btn-soft" @click="navigate('records',{student:a.studentId,source:a.id})">健康档案</button>
     <button v-else-if="phaseOf(a)==='arrival'" class="btn btn-soft btn-small" @click="navigate('appointments',{appointment:a.id})">前往核验</button><small v-else>体检当天核验后可录入</small>
    </div>
   </article>
   <p v-if="!eligible.length" class="empty-state">暂无匹配的体检预约</p>
  </div>
  <div v-else class="table-wrap"><table><thead><tr><th>学生</th><th>预约编号</th><th>体检类型</th><th>预约日期</th><th>状态</th><th>操作</th></tr></thead><tbody><tr v-for="a in eligible" :key="a.id"><td><strong>{{userName(a.studentId)}}</strong><small>{{state.users.find(u=>u.id===a.studentId)?.number}}</small></td><td>{{a.appointmentNumber}}</td><td>{{a.guide?.typeName||typeName(scheduleFor(a.scheduleId)?.typeId)}}</td><td>{{a.examDate||scheduleFor(a.scheduleId)?.date}}</td><td><StatusTag :value="a.status"/></td><td><div class="table-actions"><TableAction @click="navigate('results',{appointment:a.id,phase:examFilter})" icon="calendar">服务安排</TableAction><button v-if="phaseOf(a)==='ready'" class="btn btn-small btn-primary" @click="recordResult(a)">录入结果</button><TableAction v-else-if="phaseOf(a)==='archived'" @click="navigate('records',{student:a.studentId,source:a.id})" icon="folder">查看健康档案</TableAction><button v-else-if="phaseOf(a)==='arrival'" class="btn btn-soft btn-small" @click="navigate('appointments',{appointment:a.id})">前往核验</button><small v-else>体检当天核验后可录入</small></div></td></tr></tbody></table><div v-if="!eligible.length" class="empty-state"><UiIcon name="pulse" :size="36"/><h3>暂无匹配的体检预约</h3><p>可切换上方分类，或清除搜索条件查看其他安排。</p></div></div></section><div class="notice"><UiIcon name="shield" :size="17"/><p>录入前请核对学生身份与测量日期。保存结果会同步将预约置为“已完成”，并在学生健康档案中生成来源记录。如需进一步沟通，可在报告中建议问诊。院外转诊建议由接诊医生在病历归档后填写。</p></div></template>
 <HealthRecords v-else-if="currentPage==='records'"/>
</template>

<style scoped>
.exam-nav{display:flex;gap:6px;background:#fff;padding:5px;border-radius:12px;margin-bottom:14px}
.exam-nav button{flex:1;padding:12px 4px;color:#455e7c;border-radius:8px;font-size:14px}
.exam-nav [aria-pressed=true]{background:#eaf2ff;color:#1456c5;font-weight:700}
.doctor-task{text-align:left;color:inherit;cursor:pointer}
.doctor-task:is(:hover,:focus-visible){border-color:#83afff;background:#f9fbff}
.exam-guide-nav{display:flex;flex-wrap:wrap;align-items:center;gap:12px;margin-bottom:14px}
.exam-tabs{display:flex;flex-wrap:wrap}
@media(max-width:760px){
  .exam-tabs{display:grid;grid-template-columns:repeat(5,minmax(0,1fr));gap:0;padding:0 4px}
  .exam-tabs.tabs>button{display:flex;min-height:62px;flex-direction:column;align-items:center;gap:4px;font-size:13px;min-width:0;padding:10px 0}
  .exam-tabs .count-pill{margin:0}
}
</style>
