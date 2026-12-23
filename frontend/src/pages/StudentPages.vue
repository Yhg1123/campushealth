<script setup>
// 【前端】【学生工作台】串联预约、问诊、问卷、画像和个人资料页面，处理页面间跳转。
import RiskReviews from '../components/RiskReviews.vue'
import {useConversation} from '../use-conversation'
import { ref,computed,watch,nextTick } from 'vue'
import UiIcon from '../components/UiIcon.vue'
import SurveyFields from '../components/SurveyFields.vue'
import TableAction from '../components/TableAction.vue'
import StatusTag from '../components/StatusTag.vue'
import ConsultationWorkspace from '../components/ConsultationWorkspace.vue'
import AppointmentBooking from '../components/AppointmentBooking.vue'
import MyAppointments from '../components/MyAppointments.vue'
import AppointmentNotices from '../components/AppointmentNotices.vue'
import RiskAssessment from '../components/RiskAssessment.vue'
import SurveySubmissionDetail from '../components/SurveySubmissionDetail.vue'
import HealthRecords from '../components/HealthRecords.vue'
import {openCampusSchedules,slotState} from '../booking-utils.mjs'
import DoctorFinder from '../mobile/DoctorFinder.vue'
import AnswerList from '../mobile/AnswerList.vue'
import StudentOverview from '../components/StudentOverview.vue'
import DoctorDirectory from '../components/DoctorDirectory.vue'
import { useCarousel } from '../use-carousel'
import { aiStatus,userName,currentUser,submitSurveyApi,closeAsStudent,withdrawConsultation,saveProfileApi,saveProfileGenderApi,saveHealthFollowup,state,currentPage,routeQuery,navigate,replacePageQuery,DEMO_DAY,demoDateLabel,notify,openForm,confirmAction,hospitalName,typeName,scheduleFor,bookSchedule,cancelAppointment,createConsultation,log,uniqueId,nowText } from '../store'
const props=defineProps({mobile:Boolean})
const healthPages = [
  {id:'records', label:'健康档案'},
  {id:'surveys', label:'健康问卷'},
  {id:'assessments', label:'健康评估'},
  {id:'predictions', label:'病情预测'}
]
const chosenSurvey=ref(null),answers=ref({}),surveyError=ref(''),profile=ref({...state.profile}),followupTrend=ref('差不多'),followupNote=ref('')
// 【前端】 【健康首页】按展示顺序播放首页海报，点击后由 openPoster 进入关联业务。
const banners=computed(()=>state.banners.filter(x=>x.enabled).sort((a,b)=>a.sort-b.sort))
const {index:bannerIndex}=useCarousel(()=>banners.value.length,{enabled:()=>currentPage.value==='overview'})
const currentBanner=computed(()=>banners.value[bannerIndex.value]||{title:'把健康，放进你的校园日常',subtitle:'便捷预约、及时沟通，记录每一次健康变化。',theme:'teal'})
const subtitles={predictions:'查看医生复核意见、体检指标变化和随访安排。',overview:'把健康放进日常，安心享受每一天的校园生活。',doctors:'查看医生在岗时间、接诊地点与已公布排班。',appointments:'选择合适的体检时间，查看预约进度与安排。',consultations:'向医生描述你的问题，在这里查看沟通进展。',records:'汇集你的体检、问诊和健康评估记录。',surveys:'填写健康问卷，让健康服务更了解你的需要。',assessments:'了解评估依据，关注需要改善的生活习惯。',profile:'完善健康背景，记录变化，并继续健康问诊。'}
const titles=computed(()=>({predictions:'病情预测',overview:'你好，'+state.profile.name,doctors:'找医生',appointments:'体检预约',consultations:'健康问诊',records:'我的健康档案',surveys:'健康问卷',assessments:'评级与风险提示',profile:'个人资料'}))
const myAppointments=computed(()=>state.appointments.filter(x=>x.studentId===currentUser.value.id))
// 预约列表保留提交时的指引，时段冲突使用服务端当前排班。
const bookingAppointments=computed(()=>{
 const slots=new Map(state.schedules.map(s=>[s.id,s]))
 return myAppointments.value.filter(a=>!a.isSimulated&&['待确认','已确认','已完成'].includes(a.status))
   .map(a=>({...a,slot:slots.get(a.scheduleId)}))
})
// 【前端】【健康问诊】只列出当前学生的会话，新建入口为 newConsultation，结束入口为 finishVisit。
const myConsultations=computed(()=>state.consultations.filter(x=>x.studentId===currentUser.value.id))
const realConsultations=computed(()=>myConsultations.value.filter(x=>!x.isSimulated))
const healthFollowups=computed(()=>state.healthFollowups||[])
const pendingGender=ref(''),profileSaving=ref(false),genderError=ref('')
const profileGender=computed(()=>pendingGender.value||state.profile.gender)
const profileBusy=computed(()=>profileSaving.value||!!pendingGender.value)
const profileCompletion=computed(()=>{
 const fields=[
  {id:'phone',label:'联系电话',value:profile.value.phone},
  {id:'gender',label:'性别',value:profileGender.value,empty:'未填写'},
  {id:'birth',label:'出生日期',value:profile.value.birth},
  {id:'emergency',label:'紧急联系人',value:profile.value.emergency,optional:true},
  {id:'allergy',label:'过敏信息',value:profile.value.allergy,empty:'未填写'},
  {id:'medicalHistory',label:'既往病史',value:profile.value.medicalHistory}
 ].map(field=>({...field,complete:!!field.value?.trim()&&field.value!=='未填写'&&field.value!=='未登记'}))
 const required=fields.filter(field=>!field.optional),done=required.filter(field=>field.complete).length
 return{fields,done,total:required.length,percent:Math.round(done/required.length*100)}
})
const {conversation,selectConversation,reply,chatError,send,pending}=useConversation(myConsultations)
// 【前端】【体检排班】整理学生可查看的日期、机构和时段，保留从手机返回时的选择。
const bookingToday=computed(()=>state.serverDate||DEMO_DAY)
const availableSchedules=computed(()=>openCampusSchedules(state,bookingToday.value))
// 列表、排班与预约详情都可由同一个地址恢复，支持手机返回和刷新。
const bookableSchedules=computed(()=>availableSchedules.value.filter(s=>
 slotState(s,bookingAppointments.value,bookingToday.value,state.serverTime)==='available'))
const tab=computed(()=>routeQuery.value.appointment||routeQuery.value.view==='mine'?'mine':'available')
const surveyTab=computed(()=>routeQuery.value.submission||routeQuery.value.view==='mine'?'mine':'available')
const mySubmissions=computed(()=>state.submissions.filter(x=>x.studentId===currentUser.value.id))
const activeSurveys=computed(()=>state.surveys.filter(x=>x.status==='已发布'&&x.start<=bookingToday.value&&x.end>=bookingToday.value))
const submissionDetail=computed(()=>mySubmissions.value.find(s=>s.id===routeQuery.value.submission))
const completedQuestions=computed(()=>chosenSurvey.value?.questions.filter(q=>Array.isArray(answers.value[q.id])?answers.value[q.id].length:String(answers.value[q.id]||'').trim()).length||0)
watch(currentPage,()=>{surveyError.value=''})
// 【前端】【体检预约】选中时段后提交预约，取消时再次确认。
function book(s){openForm({title:'确认体检预约',description:`${hospitalName(s.hospitalId)} · ${typeName(s.typeId)}\n${s.date} ${s.start}–${s.end}。\n${s.team?s.team.name+' · '+s.team.members.length+' 位医生\n组长':'负责医生'}：${s.doctorId?userName(s.doctorId):'本院体检医生协作接待'}\n报到地点：${s.checkinLocation||state.hospitals.find(h=>h.id===s.hospitalId)?.address||'请联系服务科室确认'}\n请核对安排，提交后等待负责医生或管理员确认。`,submitText:'提交预约',onSubmit:async()=>{const a=await bookSchedule(s.id);navigate('appointments',{appointment:a.id})}})}
function cancel(a){openForm({title:'取消体检预约',description:'取消后释放本次预约名额，历史记录会保留。',fields:[{key:'reason',label:'取消原因',type:'textarea',required:true,wide:true}],submitText:'确认取消',onSubmit:async v=>{
 await cancelAppointment(a,v.reason)
 replacePageQuery('appointments',{appointment:a.id})
}})}
// 【前端】【在线问诊】创建会话并跳转到聊天页面，已发起的问诊可在这里撤回。
function newConsultation(prefill,report){
 const values={aiEnabled:false,...(prefill?.subject?prefill:{})}
 const description=report
  ? '将关联 '+report.date+' 的《'+report.title+'》。接诊医生可查阅这份报告，报告不会自动发给智能助手。'
  : '日常不适可直接发起问诊，无需预约体检。问诊由在线医生接诊，不指定体检医生。'
 openForm({values,title:report?'带报告问诊':'发起健康问诊',description:description+' 请在提交前核对要分享的内容。',
  fields:[
   {key:'subject',label:'问诊标题',required:true,wide:true,maxlength:160,placeholder:'请简要描述你想咨询的问题'},
   {key:'content',label:'问题描述',type:'textarea',required:true,wide:true,rows:5,maxlength:4000,placeholder:report?'想了解报告中的哪一项？可以补充自己的疑问和近况。':'请描述相关情况、持续时间及希望获得的帮助'},
   ...(aiStatus.configured?[{key:'aiEnabled',label:'启用智能候诊助手',type:'checkbox',wide:true,hint:'只有主动勾选智能候诊，问诊文字才会脱敏后发送至深度求索。医生未接诊或暂时离开时，助手可自动回复并整理交接摘要。可随时关闭，智能助手不能替代医生。'}]:[])
  ],submitText:report?'关联报告并提交问诊':'提交问诊',
  onSubmit:async v=>{
   const c=await createConsultation(report?{...v,examAppointmentId:report.sourceId}:v)
   navigate('consultations',{consultation:c.id})
  }
 })
}
// 【前端】【问诊复核】关闭智能候诊、撤销和结束复核分别处理。
// 【前端】【结束问诊】学生主动结束后保留消息，等待医生复核。撤销则退出候诊队列。
function finishVisit(c){
 const draft=reply.value.trim()?'当前输入框里的内容尚未发送。':''
 confirmAction('确认结束问诊？',draft+'结束后将停止智能回复，不能再追加消息。医生和管理员仍可查看记录，医生会复核是否建议复诊。AI 回复仅供参考，如有紧急不适请立即线下求助。',()=>closeAsStudent(c),'确认结束')
}
function withdraw(c){confirmAction('撤销问诊','撤销后不再排队接诊，也不会安排医生复核。问诊历史会保留。',()=>withdrawConsultation(c),'确认撤销')}
// 【前端】功能模块 · 问卷发布与学生在线填写开发
// 【前端】【健康问卷】选择问卷并提交答案，提交完成后切换到对应记录。
function startSurvey(s){chosenSurvey.value=s;answers.value={};surveyError.value='';for(const q of s.questions)answers.value[q.id]=q.type==='多选'?[]:''}
async function submitSurvey(){surveyError.value='';try{await submitSurveyApi(chosenSurvey.value,answers.value);chosenSurvey.value=null;navigate('surveys',{view:'mine'})}catch(e){surveyError.value=e.message}}
function surveySubmitted(s){return mySubmissions.value.some(x=>x.surveyId===s.id&&x.version===s.version&&!x.isSimulated&&['待审核','已通过'].includes(x.status))}
// 【前端】【个人资料】分别处理性别自动保存和个人资料表单提交。
async function changeGender(gender){
 if(profileBusy.value||gender===state.profile.gender)return
 pendingGender.value=gender
 genderError.value=''
 try{
  await saveProfileGenderApi(gender)
 }catch(e){
  genderError.value='性别未保存，请重新选择。'
  notify(genderError.value)
 }finally{pendingGender.value=''}
}
// 【前端】 【个人资料】校验并提交学生资料，性别单独保存，健康跟进由 recordHealthFollowup 处理。
async function saveProfile(){
 if(profileBusy.value)return
 profileSaving.value=true
 try{await saveProfileApi({...profile.value,gender:state.profile.gender})}
 catch(e){notify(e.message)}
 finally{profileSaving.value=false}
}
function focusProfileField(id){const field=document.getElementById('profile-'+id);field?.scrollIntoView({behavior:'smooth',block:'center'});field?.focus({preventScroll:true})}
// 【前端】【健康跟进】记录近期变化，也可从健康记录继续发起问诊。
async function recordHealthFollowup(){const note=followupNote.value.trim();if(!note){notify('请补充本次的变化或感受。');return}try{await saveHealthFollowup(followupTrend.value,note);followupNote.value=''}catch(e){notify(e.message)}}
// 【前端】【带上资料发起问诊】将学生选用的近期跟进内容带入问诊表单，仍需确认提交。
function startHealthConsultation(){const recent=healthFollowups.value.slice(0,5).map(x=>x.createdAt+' · '+x.trend+'：'+x.note);const content=['我想对当前情况做持续跟进，以下均为本人自述，供医生了解：','当前关注：'+(profile.value.currentConcern?.trim()||'暂未填写，请在问诊中补充。'),'既往病史：'+(profile.value.medicalHistory?.trim()||'暂未填写。'),'过敏信息：'+(profile.value.allergy?.trim()&&profile.value.allergy!=='未登记'?profile.value.allergy:'暂未填写。'),recent.length?'最近自我记录：\n'+recent.join('\n'):'最近自我记录：暂无。','希望先了解需要补充哪些信息，以及适合的后续服务安排。'].join('\n');newConsultation({subject:'健康情况持续跟进',content})}
function openOverviewAppointments({view='available',id}={}){navigate('appointments',id?{appointment:id}:view==='mine'?{view:'mine'}:{})}
function openOverviewSurveys(id){navigate('surveys',id?{survey:id}:{})}
function openPoster(poster){if(poster.kind==='survey'){navigate('surveys',poster.submissionId?{submission:poster.submissionId}:{survey:poster.surveyId})}else{navigate('appointments',Object.fromEntries(Object.entries({hospital:poster.hospitalId,type:poster.typeId,schedule:poster.scheduleId}).filter(([,v])=>v)))}}
function openOverviewConsult(){newConsultation()}
watch([currentPage,routeQuery],async()=>{if(currentPage.value==='profile'&&routeQuery.value.focus==='followup'){await nextTick();const field=document.querySelector('[aria-label="补充今天的情况"]');field?.scrollIntoView({block:'center'});field?.focus({preventScroll:true})}},{immediate:true})
function openConsultation(c){navigate('consultations',{consultation:c.id})}
const canContinueConsultation = c => ['待接诊','进行中'].includes(c.status)

watch([currentPage,()=>routeQuery.value.survey],()=>{chosenSurvey.value=null;if(currentPage.value!=='surveys')return;const survey=activeSurveys.value.find(s=>s.id===routeQuery.value.survey);if(survey&&!surveySubmitted(survey))startSurvey(survey)},{immediate:true})
</script>
<template>
 <div v-if="currentPage!=='account'&&(!mobile||currentPage==='consultations'||(chosenSurvey&&currentPage==='surveys'))" class="page-heading"><div><h1>{{titles[currentPage]}}</h1><p>{{subtitles[currentPage]}}</p></div><div class="heading-actions"><button v-if="['appointments','consultations'].includes(currentPage)" class="btn" @click="navigate('doctors')"><UiIcon name="hospital" :size="16"/>查看在岗医生</button><span v-if="currentPage==='overview'" class="date-pill"><UiIcon name="calendar" :size="16"/>今天 · {{demoDateLabel}}</span><button v-if="currentPage==='consultations'" class="btn btn-primary" @click="newConsultation"><UiIcon name="plus" :size="16"/>发起问诊</button><button v-if="chosenSurvey" class="btn" @click="openOverviewSurveys()">返回问卷列表</button></div></div>
 <nav v-if="mobile && healthPages.some(page=>page.id===currentPage)" class="h5-health-tabs" aria-label="健康记录导航">
  <a v-for="page in healthPages" :key="page.id" :href="`#/student/${page.id}`"
   :aria-current="page.id===currentPage?'page':undefined" @click.exact.prevent="navigate(page.id)">{{page.label}}</a>
 </nav>
 <template v-if="currentPage==='overview'">
 <AppointmentNotices/>
 <button v-if="state.riskReviews.some(r=>r.status==='待随访')" class="review-reminder" @click="navigate('predictions',{filter:'待随访'})"><UiIcon name="clock" :size="17"/>有医生安排的随访待反馈<span>查看安排 →</span></button>
 <StudentOverview :mobile="mobile" @poster="openPoster" :banner="currentBanner" :banner-count="banners.length" :banner-index="bannerIndex" @appointments="openOverviewAppointments" @surveys="openOverviewSurveys()" @survey="openOverviewSurveys" @consult="openOverviewConsult" @followup="navigate('profile',{focus:'followup'})"/>
 </template>
 <DoctorFinder v-else-if="mobile&&currentPage==='doctors'" :schedules="availableSchedules" :appointments="bookingAppointments" :today="bookingToday" @consult="newConsultation"/>
 <DoctorDirectory v-else-if="currentPage==='doctors'" :schedules="availableSchedules" :appointments="bookingAppointments" :today="bookingToday" @consult="newConsultation"/>
 <template v-else-if="currentPage==='appointments'">
  <section class="panel appointment-panel">
   <div class="tabs"><button :class="{active:tab==='available'}" @click="openOverviewAppointments()">预约体检<span v-if="!mobile" class="count-pill">{{bookableSchedules.length}}</span></button><button :class="{active:tab==='mine'}" @click="openOverviewAppointments({view:'mine'})">我的预约<span class="count-pill">{{myAppointments.length}}</span></button>
    <button v-if="mobile" class="find-doctor-link" @click="navigate('doctors')"><UiIcon name="hospital" :size="16"/>找医生</button>
   </div>
   <AppointmentBooking v-if="tab==='available'" :schedules="availableSchedules" :appointments="bookingAppointments" :today="bookingToday" :mobile="mobile" @book="book"/>
   <MyAppointments v-else :mobile="mobile" :appointments="myAppointments" :appointment-id="routeQuery.appointment" :bookable="bookableSchedules" @book="openOverviewAppointments()" @cancel="cancel"/>
  </section>
  <div class="notice"><UiIcon name="info" :size="16"/><p><strong>预约小提示：</strong>请按预约时段到场，携带学生证。已确认预约可在体检前一天 18:00 前直接改期或取消。检查准备要求以体检中心通知为准。可用名额以提交时的实时结果为准。</p></div>
 </template>
 <template v-else-if="currentPage==='consultations'">
  <section class="panel">
   <ConsultationWorkspace :conversations="myConsultations" :conversation="conversation" mode="student" list-title="我的问诊" v-model:reply="reply" :error="chatError" :send="send" :pending="pending" @select="selectConversation">
    <template #actions>
     <button v-if="conversation?.status==='待接诊'" class="btn btn-small" :disabled="pending" @click="withdraw(conversation)">撤销问诊</button>
     <button v-if="!conversation?.isSimulated&&['待接诊','进行中'].includes(conversation?.status)" class="btn btn-small btn-soft" :disabled="pending" @click="finishVisit(conversation)">结束问诊</button>
    </template>
   </ConsultationWorkspace>
  </section>
  <div class="notice"><UiIcon name="info" :size="16"/><p>健康问诊用于沟通健康服务和一般健康问题。持续或明显不适请及时寻求线下专业帮助。</p></div>
 </template>
 <HealthRecords v-else-if="currentPage==='records'" @consult-report="newConsultation({subject:'体检报告咨询'},$event)"/>
 <template v-else-if="currentPage==='surveys'"><template v-if="submissionDetail"><div class="appointment-guide-tools"><button class="btn" @click="navigate('surveys',{view:'mine'})">返回提交列表</button></div><SurveySubmissionDetail :submission="submissionDetail"/></template><section v-else-if="chosenSurvey" class="panel"><div class="survey-intro"><h2>{{chosenSurvey.title}}</h2><p>{{chosenSurvey.description}}　版本 V{{chosenSurvey.version}}<br>带 * 的题目为必答题。填写内容将在提交后由指定医生审核。</p></div><form class="survey-form" @submit.prevent="submitSurvey"><SurveyFields :questions="chosenSurvey.questions" :answers="answers"/><p v-if="surveyError" class="form-error" role="alert">{{surveyError}}</p><div class="survey-footer"><span class="survey-completion">已填写 {{completedQuestions}} / {{chosenSurvey.questions.length}} 题 · 回答保留当前版本</span><button type="submit" class="btn btn-primary">提交问卷</button></div></form></section><section v-else class="panel"><div class="tabs"><button :class="{active:surveyTab==='available'}" @click="openOverviewSurveys()">可填写问卷<span class="count-pill">{{activeSurveys.length}}</span></button><button :class="{active:surveyTab==='mine'}" @click="navigate('surveys',{view:'mine'})">我的提交<span class="count-pill">{{mySubmissions.length}}</span></button></div><div v-if="surveyTab==='available'" class="panel-body content-list"><article v-for="s in activeSurveys" :key="s.id" class="panel list-card"><span class="soft-icon"><UiIcon name="clipboard" :size="24"/></span><div class="list-card-main"><h3>{{s.title}}</h3><p>{{s.description}}</p><div class="list-card-meta"><span>版本 V{{s.version}}</span><span>{{s.questions.length}} 道题目</span><span>截止 {{s.end}}</span><span>预计 {{Math.max(2,Math.ceil(s.questions.length*.35))}} 分钟</span><span>{{s.assessmentEnabled?'健康自评 · 审核后生成评估':'服务调查 · 不生成健康评分'}}</span></div></div><div class="list-card-side"><StatusTag :value="surveySubmitted(s)?'已提交':'已发布'"/><button class="btn btn-small" :class="surveySubmitted(s)?'':'btn-primary'" :disabled="surveySubmitted(s)" @click="openOverviewSurveys(s.id)">{{surveySubmitted(s)?'已提交':'填写问卷'}}</button></div></article><p v-if="!activeSurveys.length" class="empty-state">暂无开放的问卷</p></div>
   <AnswerList v-else-if="mobile" :items="mySubmissions" @open="navigate('surveys',{submission:$event.id})"/>
   <div v-else class="table-wrap"><table><thead><tr><th>提交编号</th><th>问卷名称</th><th>提交时间</th><th>审核状态</th><th>审核意见</th><th>操作</th></tr></thead><tbody><tr v-for="s in mySubmissions" :key="s.id"><td>{{s.id}}</td><td>{{state.surveys.find(q=>q.id===s.surveyId)?.title}}<small>版本 V{{s.version}}</small></td><td>{{s.createdAt}}</td><td><StatusTag :value="s.status"/></td><td><small v-if="s.isSimulated" class="simulation-pill">预置记录</small><template v-else>{{s.comment||'等待审核'}}</template></td><td><TableAction @click="navigate('surveys',{submission:s.id})" icon="clipboard">查看回答</TableAction></td></tr></tbody></table><div v-if="!mySubmissions.length" class="empty-state"><p>你还没有提交过问卷。</p></div></div></section><div class="notice"><UiIcon name="shield" :size="17"/><p>问卷答案按版本保存。启用健康评估的问卷在医生审核后生成评估；服务反馈仅保存回答与审核结果。自编评估不作为医疗诊断。</p></div></template>
 <RiskReviews v-else-if="currentPage==='predictions'"/>
 <RiskAssessment v-else-if="currentPage==='assessments'" :gender="profileGender" @consult="newConsultation($event)"/>

 <template v-else-if="currentPage==='profile'"><div class="profile-dashboard" data-testid="student-profile-dashboard">
  <section class="panel profile-summary"><div class="profile-summary-person"><span class="avatar profile-summary-avatar">{{profile.name.slice(0,1)}}</span><div><h2>{{profile.name}}</h2><p>{{profile.studentNo}} <i>·</i> {{profile.className}}</p></div><StatusTag value="启用"/></div><div class="profile-completion" aria-label="个人健康资料完善度"><div class="profile-completion-heading"><span>资料完善度</span><strong>{{profileCompletion.percent}}%</strong><small>{{profileCompletion.done}} / {{profileCompletion.total}} 项</small></div><div class="profile-completion-track" role="progressbar" aria-label="个人健康资料完善度" :aria-valuenow="profileCompletion.percent" aria-valuemin="0" aria-valuemax="100"><i :style="{width:profileCompletion.percent+'%'}"></i></div><div class="profile-completion-fields"><button v-for="field in profileCompletion.fields" :key="field.id" type="button" :class="{complete:field.complete,optional:field.optional}" :aria-label="`${field.label}${field.complete?'已填写':field.optional?'选填，待填写':'待填写'}`" @click="focusProfileField(field.id)"><i>{{field.complete?'✓':field.optional?'·':'+'}}</i>{{field.label}}<small v-if="field.optional">选填</small></button></div></div><div class="profile-summary-counts"><span><strong>{{healthFollowups.length}}</strong>条跟进</span><span><strong>{{realConsultations.length}}</strong>次问诊</span></div></section>
  <div class="profile-health-layout">
   <section class="panel profile-data-panel"><div class="panel-head"><div><h2>个人资料与健康背景</h2><p>联系方式、既往情况与当前关注</p></div><UiIcon name="user" :size="19"/></div><form class="panel-body" @submit.prevent="saveProfile"><div class="form-grid profile-form-grid">
    <label class="field">姓名<input id="profile-name" v-model="profile.name" required maxlength="30"/></label><label class="field">联系电话<input id="profile-phone" v-model="profile.phone" aria-label="联系电话" type="tel" inputmode="tel" autocomplete="tel" placeholder="用于预约与服务联系" required maxlength="20"/><small>可填写常用手机号；资料仅供授权健康服务使用。</small></label>
    <div class="field">
     <label for="profile-gender">性别</label>
     <select id="profile-gender" :value="profileGender" :disabled="profileBusy" aria-describedby="gender-save-state" @change="changeGender($event.target.value)">
      <option>未填写</option><option>男</option><option>女</option><option>其他</option>
     </select>
     <small id="gender-save-state" role="status" :class="{'form-error':genderError}">{{pendingGender?'正在保存性别…':genderError||'选择后自动保存，健康画像同步更新。'}}</small>
    </div><label class="field">出生日期<input id="profile-birth" v-model="profile.birth" type="date"/></label>
    <label class="field">学号<input :value="profile.studentNo" disabled/></label><label class="field">专业班级<input :value="profile.className" disabled/></label>
    <label class="field wide">紧急联系人（选填）<input id="profile-emergency" v-model="profile.emergency" maxlength="160" placeholder="联系人姓名及联系电话"/><small>仅在需要联系你时使用，请先征得联系人的同意。</small></label>
    <label class="field wide">过敏信息<textarea id="profile-allergy" v-model="profile.allergy" rows="2" maxlength="500" placeholder="药物、食物或其他已知过敏；没有请填“无”，尚不清楚请填“未确认”"></textarea><small>请按已知情况填写；有过敏史时注明物质和曾出现的反应。</small></label>
    <label class="field wide">既往病史、手术史与长期用药<textarea id="profile-medicalHistory" v-model="profile.medicalHistory" aria-label="既往病史与长期用药" rows="4" maxlength="2000" placeholder="可写曾确诊或治疗的情况、住院或手术经历、长期用药名称。没有请填“无”，尚不清楚请填“未确认”。"></textarea><small>按时间、情况和目前状态描述即可。内容为本人自述，医生核对后才会形成正式医疗记录。</small></label>
    <label class="field wide">当前想持续关注的问题<textarea id="profile-currentConcern" v-model="profile.currentConcern" aria-label="当前想持续关注的问题" rows="3" maxlength="1000" placeholder="例如：从什么时候开始、出现频率、最近有什么变化"></textarea></label>
   <label class="wide risk-consent"><input type="checkbox" v-model="profile.shareRiskHistory"/>同意将既往病史用于后续病情预测，供负责复核的医生查看</label>
   </div><div class="profile-privacy-note"><UiIcon name="shield" :size="16"/><p>默认不共享病史。勾选并保存后，新评估会留存当时的病史，取消授权不改变已有记录。带资料问诊需另行提交，只有主动启用智能候诊才会将脱敏后的问诊文字发送给深度求索。</p></div><div class="editor-actions"><button class="btn btn-primary" type="submit" :disabled="profileBusy">保存资料</button><button class="btn" type="button" :disabled="profileBusy" @click="genderError='';profile={...state.profile};notify('已恢复已保存的资料。')">恢复修改</button></div></form></section>
   <aside class="profile-support-column">
    <section class="panel profile-followup-panel"><div class="panel-head"><div><h2>健康变化跟进</h2><p>按自己的感受定期记录，便于回顾</p></div><span class="followup-count">{{healthFollowups.length}} 条</span></div><div class="panel-body"><div class="followup-focus"><span>当前关注</span><p>{{profile.currentConcern?.trim()||'先在左侧填写一个想持续观察的问题。'}}</p></div><form class="profile-followup-form" @submit.prevent="recordHealthFollowup"><fieldset><legend>和上次相比</legend><div class="followup-trends"><button v-for="trend in ['好转','差不多','加重']" :key="trend" type="button" :class="[{active:followupTrend===trend},{better:trend==='好转',worse:trend==='加重'}]" :aria-pressed="followupTrend===trend" @click="followupTrend=trend">{{trend}}</button></div></fieldset><label class="field">补充今天的情况<textarea v-model="followupNote" aria-label="补充今天的情况" rows="2" maxlength="1000" placeholder="记录发生时间、频率或对生活的影响"></textarea></label><button class="btn btn-primary btn-small" type="submit"><UiIcon name="plus" :size="14"/>保存本次记录</button></form><div class="followup-history"><h3>最近记录</h3><article v-for="item in healthFollowups.slice(0,5)" :key="item.id"><span class="followup-marker" :class="{better:item.trend==='好转',worse:item.trend==='加重'}"></span><div><div><strong>{{item.trend}}</strong><time>{{item.createdAt}}</time></div><p>{{item.note}}</p></div></article><p v-if="!healthFollowups.length" class="followup-empty">还没有自我记录。保存后会按时间显示在这里。</p></div></div></section>
    <section class="panel profile-consult-card">
     <div class="panel-head"><div><h2>和医生 / 智能助手沟通</h2><p>把已有情况带入问诊，后续可继续补充</p></div><span class="ai-status-chip" :class="{available:aiStatus.configured}" role="status"><i></i>{{aiStatus.configured?'智能助手可用':'智能助手暂不可用'}}</span></div>
     <div class="panel-body">
      <p class="consult-card-copy">提交后由医生接诊。医生未接诊或暂时离开时，你可以在问诊表单中主动开启智能候诊助手；问诊内容和自我记录会留在对话里，方便持续回顾。</p>
      <button class="btn btn-primary profile-consult-cta" @click="startHealthConsultation"><UiIcon name="chat" :size="16"/>带上资料发起问诊</button>
      <p class="urgent-care-note">智能助手不能诊断或开药。突发胸痛、呼吸困难、意识异常等急症，请立即拨打 120，不要等待线上回复。</p>
      <div class="profile-recent-consults">
       <h3>最近的本人问诊</h3>
       <article v-for="c in realConsultations.slice(0,3)" :key="c.id" :data-consultation-id="c.id">
        <div class="profile-consult-info">
         <strong>{{c.subject}}</strong>
         <div class="profile-consult-meta"><StatusTag :value="c.status"/><time>{{c.createdAt}}</time></div>
        </div>
        <TableAction :icon="canContinueConsultation(c)?'chat':'log'" :tone="canContinueConsultation(c)?'primary':'neutral'" @click="openConsultation(c)">
         {{canContinueConsultation(c)?'继续沟通':'查看记录'}}
        </TableAction>
       </article>
       <p v-if="!realConsultations.length" class="followup-empty">提交的真实问诊会显示在这里。</p>
      </div>
     </div>
    </section>
   </aside>
  </div>
 </div></template>
</template>

<style scoped>
.appointment-history table { min-width:900px; }
.appointment-history td:nth-child(3) { white-space:nowrap; }
.appointment-history .table-actions { flex-wrap:nowrap; gap:8px; }

.profile-dashboard{display:grid;gap:17px}
.profile-summary{display:grid;grid-template-columns:minmax(250px,.9fr) minmax(400px,1.45fr) auto;align-items:center;gap:24px;padding:17px 22px;min-height:100px}
.profile-summary-person{display:flex;align-items:center;gap:13px;min-width:0}
.profile-summary-avatar{width:48px;height:48px;font-size:19px;flex:none}
.profile-summary-person h2{font-size:17px;color:#20324d;margin:0}
.profile-summary-person p{font-size:11px;color:#7d8da4;margin:5px 0 0}
.profile-summary-person p i{font-style:normal;padding:0 5px;color:#b3bfd0}
.profile-completion{min-width:0;padding:0 22px;border-left:1px solid #e7edf6;border-right:1px solid #e7edf6}
.profile-completion-heading{display:flex;align-items:baseline;gap:9px;color:#73859d;font-size:11px}.profile-completion-heading strong{font-size:19px;color:#276bea}.profile-completion-heading small{margin-left:auto;color:#93a0b2;font-size:10px}
.profile-completion-track{height:5px;margin:7px 0 11px;border-radius:99px;background:#edf2f9;overflow:hidden}.profile-completion-track i{display:block;height:100%;border-radius:inherit;background:linear-gradient(90deg,#4b88fa,#36bba4);transition:width .22s ease}
.profile-completion-fields{display:flex;gap:6px;flex-wrap:wrap}.profile-completion-fields button{display:inline-flex;align-items:center;gap:4px;padding:4px 7px;border:1px solid #e5ebf4;border-radius:7px;background:#fff;color:#7b8ca2;font-size:9px;cursor:pointer}.profile-completion-fields button:hover{border-color:#a8c4fa;background:#f5f8ff}.profile-completion-fields button.complete{border-color:#d7eee5;background:#f2faf7;color:#398b72}.profile-completion-fields button.optional{color:#93a0b2}.profile-completion-fields button i{font-style:normal;font-size:10px;color:#4b82e8}.profile-completion-fields button.complete i{color:#36a382}.profile-completion-fields button small{font-size:8px;color:#9aa7b6}
.profile-summary-counts{display:grid;gap:8px;white-space:nowrap;color:#8392a7;font-size:10px}.profile-summary-counts strong{color:#3a5679;font-size:13px;margin-right:4px}
.profile-health-layout{display:grid;grid-template-columns:minmax(0,1.28fr) minmax(350px,.88fr);gap:18px;align-items:start}
.profile-data-panel,.profile-support-column>.panel{min-width:0}
.profile-form-grid{gap:14px 16px}
.profile-data-panel .panel-body{padding:19px 22px 21px}
.profile-data-panel .field input,.profile-data-panel .field select,.profile-data-panel .field textarea,.profile-followup-form .field textarea{font-size:12px}
.profile-data-panel .field textarea{min-height:70px}
.profile-privacy-note{display:flex;align-items:flex-start;gap:9px;margin-top:17px;padding:11px 13px;border:1px solid #e1eaf8;border-radius:9px;background:#f4f8ff;color:#6c83a3}
.profile-privacy-note svg{flex:none;margin-top:2px;color:#648dc3}
.profile-privacy-note p{font-size:10px;line-height:1.7;margin:0}
.profile-data-panel .editor-actions{margin-top:15px}
.profile-support-column{display:grid;gap:17px;min-width:0}
.followup-count{font-size:11px;color:#748aa5;white-space:nowrap}
.followup-focus{padding:11px 13px;border:1px solid #e7edf6;border-radius:9px;background:linear-gradient(120deg,#f8fbff,#f7fafc)}
.followup-focus>span{font-size:10px;color:#8b99ad}
.followup-focus p{font-size:12px;color:#3f5877;line-height:1.7;margin:5px 0 0;overflow-wrap:anywhere}
.profile-followup-form{display:grid;gap:11px;margin-top:14px}
.profile-followup-form fieldset{border:0;padding:0;margin:0;min-width:0}
.profile-followup-form legend{font-size:11px;color:#697e98;margin-bottom:7px}
.followup-trends{display:grid;grid-template-columns:repeat(3,1fr);gap:7px}
.followup-trends button{min-height:34px;border:1px solid #e2e9f2;border-radius:8px;background:#fff;color:#72849b;font-size:11px;cursor:pointer}
.followup-trends button.active{border-color:#9ab7eb;background:#eef5ff;color:#326cce;font-weight:600}
.followup-trends button.active.better{border-color:#a5d8c7;background:#eff9f5;color:#26876f}
.followup-trends button.active.worse{border-color:#efc7ae;background:#fff5ef;color:#bd7042}
.profile-followup-form .field textarea{min-height:64px}
.profile-followup-form>.btn{justify-self:start}
.followup-history,.profile-recent-consults{margin-top:17px;padding-top:14px;border-top:1px solid #edf1f6}
.followup-history h3,.profile-recent-consults h3{font-size:12px;color:#344e6e;margin:0 0 10px}
.followup-history article{display:grid;grid-template-columns:9px 1fr;gap:9px;padding:8px 0}
.followup-marker{width:8px;height:8px;margin-top:5px;border-radius:50%;background:#8298b5;box-shadow:0 0 0 3px #edf2f8}
.followup-marker.better{background:#35a187;box-shadow:0 0 0 3px #e8f6f1}
.followup-marker.worse{background:#d28a54;box-shadow:0 0 0 3px #fff2e8}
.followup-history article>div>div{display:flex;align-items:center;justify-content:space-between;gap:8px}
.followup-history article strong{font-size:10px;color:#56708e}
.followup-history article time{font-size:9px;color:#98a4b4;white-space:nowrap}
.followup-history article p{font-size:10px;color:#73849a;line-height:1.6;margin:4px 0 0;overflow-wrap:anywhere}
.followup-empty{font-size:10px;color:#95a2b4;line-height:1.7;margin:0}
.profile-consult-card .panel-body{padding-top:16px}
.ai-status-chip{display:flex;align-items:center;gap:7px;white-space:nowrap;color:#8a96a7;font-size:9px}
.ai-status-chip i{width:7px;height:7px;display:block;border-radius:50%;background:#bdc6d1;box-shadow:0 0 0 3px #f1f3f6}
.ai-status-chip.available{color:#368b77}
.ai-status-chip.available i{background:#35a187;box-shadow:0 0 0 3px #e8f6f1}
.consult-card-copy{font-size:11px;line-height:1.8;color:#71829a;margin:0 0 12px}
.profile-consult-cta{width:100%;min-height:39px}
.urgent-care-note{margin:10px 0 0;padding:9px 10px;border-radius:8px;background:#fff8ef;color:#98724b;font-size:10px;line-height:1.65}
.profile-recent-consults article{display:grid;grid-template-columns:minmax(0,1fr) auto;gap:12px;padding:11px 0;border-top:1px solid #edf1f6;align-items:center}
.profile-recent-consults article:first-of-type{border-top:0}
.profile-consult-info{min-width:0;display:grid;gap:6px}
.profile-consult-info strong{font-size:12px;color:#344e6e;line-height:1.55;overflow-wrap:anywhere}
.profile-consult-meta{display:flex;flex-wrap:wrap;align-items:center;gap:4px 8px}
.profile-consult-meta .status-tag{font-size:10px;padding:2px 6px}
.profile-consult-meta time{font-size:10px;color:#697e99}
@media(max-width:1150px){.profile-health-layout{grid-template-columns:minmax(0,1.1fr) minmax(300px,.9fr)}.profile-summary{grid-template-columns:minmax(190px,.7fr) minmax(360px,1.5fr) auto;gap:15px;padding:15px}.profile-completion{padding:0 14px}}
@media(max-width:850px){.profile-health-layout{grid-template-columns:1fr}.profile-support-column{grid-template-columns:repeat(2,minmax(0,1fr));align-items:start}}
@media(max-width:850px){.profile-summary{grid-template-columns:1fr auto}.profile-completion{grid-column:1/-1;grid-row:2;border:0;border-top:1px solid #e7edf6;padding:13px 0 0}.profile-summary-counts{grid-column:2;grid-row:1;display:flex;gap:12px}}
@media(max-width:600px){.profile-summary{grid-template-columns:1fr auto;align-items:start;gap:13px;padding:15px}.profile-summary-counts{align-self:center;display:grid;gap:5px}.profile-completion-fields{gap:5px}.profile-completion-fields button{font-size:9px;padding:5px 6px}.profile-health-layout{gap:14px}.profile-support-column{grid-template-columns:1fr}.profile-data-panel .panel-body{padding:16px}.profile-form-grid{grid-template-columns:1fr;gap:12px}.profile-form-grid .field.wide{grid-column:auto}.profile-privacy-note{margin-top:13px}}
</style>
