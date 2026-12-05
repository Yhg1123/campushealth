<script setup>
import { ref,computed,watch } from 'vue'
import UiIcon from '../components/UiIcon.vue'
import TableAction from '../components/TableAction.vue'
import StatusTag from '../components/StatusTag.vue'
import DataPager from '../components/DataPager.vue'
import ConsultationWorkspace from '../components/ConsultationWorkspace.vue'
import AppointmentBooking from '../components/AppointmentBooking.vue'
import CheckupGuide from '../components/CheckupGuide.vue'
import RiskAssessment from '../components/RiskAssessment.vue'
import SurveySubmissionDetail from '../components/SurveySubmissionDetail.vue'
import HealthRecords from '../components/HealthRecords.vue'
import BannerBackdrop from '../components/BannerBackdrop.vue'
import { useCarousel } from '../use-carousel'
import { aiStatus,userName,currentUser,submitSurveyApi,withdrawConsultation,saveProfileApi,saveHealthFollowup,state,currentPage,routeQuery,navigate,DEMO_DAY,demoDateLabel,notify,openForm,confirmAction,hospitalName,typeName,scheduleFor,bookSchedule,cancelAppointment,createConsultation,sendMessage,log,uniqueId,nowText } from '../store'
const tab=ref('available'),page=ref(1),conversationId=ref('QZ20261128001'),reply=ref(''),chatError=ref(''),chosenSurvey=ref(null),answers=ref({}),surveyError=ref(''),surveyTab=ref('available'),appointmentStatus=ref(''),profile=ref({...state.profile}),followupTrend=ref('差不多'),followupNote=ref('')
const banners=computed(()=>state.banners.filter(x=>x.enabled).sort((a,b)=>a.sort-b.sort))
const {index:bannerIndex,paused:bannerPaused,select:selectBanner,toggle:toggleBannerPlayback}=useCarousel(()=>banners.value.length,{enabled:()=>currentPage.value==='overview'})
const currentBanner=computed(()=>banners.value[bannerIndex.value]||{title:'把健康，放进你的校园日常',subtitle:'便捷预约、及时沟通，记录每一次健康变化。',theme:'teal'})
const subtitles={overview:'把健康放进日常，安心享受每一天的校园生活。',appointments:'选择合适的体检时间，查看预约进度与安排。',consultations:'向医生描述你的问题，在这里查看沟通进展。',records:'汇集你的体检、问诊和健康评估记录。',surveys:'填写健康问卷，让健康服务更了解你的需要。',assessments:'了解评估依据，关注需要改善的生活习惯。',profile:'完善健康背景，记录变化，并继续健康问诊。'}
const titles=computed(()=>({overview:'你好，'+state.profile.name,appointments:'体检预约',consultations:'健康问诊',records:'我的健康档案',surveys:'健康问卷',assessments:'评级与风险提示',profile:'个人资料'}))
const myAppointments=computed(()=>state.appointments.filter(x=>x.studentId===currentUser.value.id))
const pendingAppointment=computed(()=>myAppointments.value.find(x=>['待确认','已确认'].includes(x.status)))
const myConsultations=computed(()=>state.consultations.filter(x=>x.studentId===currentUser.value.id))
const realConsultations=computed(()=>myConsultations.value.filter(x=>!x.isSimulated))
const healthFollowups=computed(()=>state.healthFollowups||[])
const profileCompletion=computed(()=>{
 const fields=[
  {id:'phone',label:'联系电话',value:profile.value.phone},
  {id:'gender',label:'性别',value:profile.value.gender,empty:'未填写'},
  {id:'birth',label:'出生日期',value:profile.value.birth},
  {id:'emergency',label:'紧急联系人',value:profile.value.emergency,optional:true},
  {id:'allergy',label:'过敏信息',value:profile.value.allergy,empty:'未填写'},
  {id:'medicalHistory',label:'既往病史',value:profile.value.medicalHistory}
 ].map(field=>({...field,complete:!!field.value?.trim()&&field.value!=='未填写'&&field.value!=='未登记'}))
 const required=fields.filter(field=>!field.optional),done=required.filter(field=>field.complete).length
 return{fields,done,total:required.length,percent:Math.round(done/required.length*100)}
})
const conversation=computed(()=>myConsultations.value.find(x=>x.id===conversationId.value)||myConsultations.value[0])
const bookingToday=computed(()=>state.serverDate||DEMO_DAY)
const availableSchedules=computed(()=>state.schedules.filter(s=>s.status==='开放'&&(!s.doctorId||state.users.some(u=>u.id===s.doctorId&&u.enabled&&u.hospitalId===s.hospitalId))&&state.hospitals.find(h=>h.id===s.hospitalId)?.enabled&&state.hospitals.find(h=>h.id===s.hospitalId)?.kind!=='external'&&state.examTypes.find(t=>t.id===s.typeId)?.enabled&&s.date>=bookingToday.value).sort((a,b)=>a.date.localeCompare(b.date)||a.start.localeCompare(b.start)))
const filteredAppointments=computed(()=>myAppointments.value.filter(a=>!appointmentStatus.value||a.status===appointmentStatus.value))
const shownAppointments=computed(()=>filteredAppointments.value.slice((page.value-1)*6,page.value*6))
const guidedAppointment=computed(()=>myAppointments.value.find(a=>a.id===routeQuery.value.appointment))
watch(()=>routeQuery.value.appointment,id=>{if(id)tab.value='mine'},{immediate:true})
const mySubmissions=computed(()=>state.submissions.filter(x=>x.studentId===currentUser.value.id))
const activeSurveys=computed(()=>state.surveys.filter(x=>x.status==='已发布'&&x.start<=DEMO_DAY&&x.end>=DEMO_DAY))
const submissionDetail=computed(()=>mySubmissions.value.find(s=>s.id===routeQuery.value.submission))
const completedQuestions=computed(()=>chosenSurvey.value?.questions.filter(q=>Array.isArray(answers.value[q.id])?answers.value[q.id].length:String(answers.value[q.id]||'').trim()).length||0)
watch([appointmentStatus,tab],()=>page.value=1)
watch(currentPage,()=>{surveyError.value='';chatError.value=''})
function book(s){openForm({title:'确认体检预约',description:`${hospitalName(s.hospitalId)} · ${typeName(s.typeId)}\n${s.date} ${s.start}–${s.end}。请核对时间，提交后等待管理员确认。`,submitText:'提交预约',onSubmit:async()=>{const a=await bookSchedule(s.id);tab.value='mine';navigate('appointments',{appointment:a.id})}})}
function cancel(a){openForm({title:'取消体检预约',description:'取消后释放本次预约名额，历史记录会保留。',fields:[{key:'reason',label:'取消原因',type:'textarea',required:true,wide:true}],submitText:'确认取消',onSubmit:v=>cancelAppointment(a,v.reason)})}
function newConsultation(prefill){const values={aiEnabled:false,...(prefill?.subject?prefill:{})};openForm({values,title:'发起健康问诊',description:'请先检查并调整要分享的内容；提交后负责医生可见。只有主动勾选 AI 候诊，相关文字才会脱敏后发送至 DeepSeek。AI 用于收集信息与一般健康沟通，不替代医生。',fields:[{key:'subject',label:'问诊标题',required:true,wide:true,placeholder:'请简要描述你想咨询的问题'},{key:'content',label:'问题描述',type:'textarea',required:true,wide:true,rows:6,placeholder:'请描述相关情况、持续时间及希望获得的帮助'},...(aiStatus.configured?[{key:'aiEnabled',label:'启用 AI 候诊助手',type:'checkbox',wide:true,hint:'医生未接诊或暂时离开时，将脱敏后的本次问诊文字发送至 DeepSeek，自动回复并整理医生交接摘要；可随时关闭。'}]:[])],submitText:'提交问诊',onSubmit:async v=>{const c=await createConsultation(v);conversationId.value=c.id;navigate('consultations',{consultation:c.id})}})}
async function send(){chatError.value='';try{await sendMessage(conversation.value,reply.value);reply.value='';notify('消息已发送。')}catch(e){chatError.value=e.message}}
function withdraw(c){confirmAction('撤销问诊','仅待接诊的问诊可以撤销，问诊历史会保留。',()=>withdrawConsultation(c),'确认撤销')}
function startSurvey(s){chosenSurvey.value=s;answers.value={};surveyError.value='';for(const q of s.questions)answers.value[q.id]=q.type==='多选'?[]:''}
async function submitSurvey(){surveyError.value='';try{await submitSurveyApi(chosenSurvey.value,answers.value);chosenSurvey.value=null;surveyTab.value='mine';navigate('surveys')}catch(e){surveyError.value=e.message}}
function surveySubmitted(s){return mySubmissions.value.some(x=>x.surveyId===s.id&&x.version===s.version&&!x.isSimulated&&['待审核','已通过'].includes(x.status))}
async function saveProfile(){try{await saveProfileApi(profile.value)}catch(e){notify(e.message)}}
function focusProfileField(id){const field=document.getElementById('profile-'+id);field?.scrollIntoView({behavior:'smooth',block:'center'});field?.focus({preventScroll:true})}
async function recordHealthFollowup(){const note=followupNote.value.trim();if(!note){notify('请补充本次的变化或感受。');return}try{await saveHealthFollowup(followupTrend.value,note);followupNote.value=''}catch(e){notify(e.message)}}
function startHealthConsultation(){const recent=healthFollowups.value.slice(0,5).map(x=>x.createdAt+' · '+x.trend+'：'+x.note);const content=['我想对当前情况做持续跟进，以下均为本人自述，供医生了解：','当前关注：'+(profile.value.currentConcern?.trim()||'暂未填写，请在问诊中补充。'),'既往病史：'+(profile.value.medicalHistory?.trim()||'暂未填写。'),'过敏信息：'+(profile.value.allergy?.trim()&&profile.value.allergy!=='未登记'?profile.value.allergy:'暂未填写。'),recent.length?'最近自我记录：\n'+recent.join('\n'):'最近自我记录：暂无。','希望先了解需要补充哪些信息，以及适合的后续服务安排。'].join('\n');navigate('consultations');newConsultation({subject:'健康情况持续跟进',content})}
function openConsultation(c){navigate('consultations',{consultation:c.id})}

watch([currentPage,routeQuery],()=>{chosenSurvey.value=null;if(currentPage.value!=='surveys')return;if(routeQuery.value.submission)surveyTab.value='mine';const survey=activeSurveys.value.find(s=>s.id===routeQuery.value.survey);if(survey&&!surveySubmitted(survey))startSurvey(survey)},{immediate:true})
watch(()=>routeQuery.value.consultation,id=>{if(myConsultations.value.some(c=>c.id===id))conversationId.value=id},{immediate:true})
</script>
<template>
 <div class="page-heading"><div><h1>{{titles[currentPage]}}</h1><p>{{subtitles[currentPage]}}</p></div><div class="heading-actions"><span v-if="currentPage==='overview'" class="date-pill"><UiIcon name="calendar" :size="16"/>今天 · {{demoDateLabel}}</span><button v-if="currentPage==='consultations'" class="btn btn-primary" @click="newConsultation"><UiIcon name="plus" :size="16"/>发起问诊</button><button v-if="chosenSurvey" class="btn" @click="chosenSurvey=null">返回问卷列表</button></div></div>
 <template v-if="currentPage==='overview'">
 <section class="welcome-hero photo-banner" :class="currentBanner.theme"><BannerBackdrop :theme="currentBanner.theme" eager/><div class="banner-content"><span class="eyebrow">YOUR HEALTH, OUR CARE</span><h2>{{currentBanner.title}}</h2><p>{{currentBanner.subtitle}}</p><button class="btn hero-cta" @click="navigate('appointments')">预约我的体检<UiIcon name="arrow" :size="14"/></button><div v-if="banners.length>1" class="banner-controls"><div class="banner-dots"><button v-for="(b,i) in banners" :key="b.id" :class="{active:i===bannerIndex}" :aria-label="`查看第${i+1}条首页内容`" :aria-pressed="i===bannerIndex" @click="selectBanner(i)"><span></span></button></div><button type="button" class="banner-playback" :aria-label="bannerPaused?'播放首页轮播':'暂停首页轮播'" @click="toggleBannerPlayback">{{bannerPaused?'播放':'暂停'}}</button></div></div></section>
 <div class="stats-grid"><div v-for="s in [{label:'我的体检预约',value:myAppointments.filter(x=>['待确认','已确认'].includes(x.status)).length,note:'查看即将到来的体检安排',icon:'calendar',color:''},{label:'进行中的问诊',value:myConsultations.filter(x=>x.status==='进行中').length,note:'与医生保持沟通',icon:'chat',color:'blue'},{label:'健康档案记录',value:state.records.filter(x=>x.studentId===currentUser.id).length,note:'记录每一次健康变化',icon:'folder',color:'amber'},{label:'可填写健康问卷',value:activeSurveys.filter(s=>!surveySubmitted(s)).length,note:'了解自己，从一份问卷开始',icon:'clipboard',color:'purple'}]" :key="s.label" class="panel stat"><div><p class="stat-label">{{s.label}}</p><strong class="stat-value">{{String(s.value).padStart(2,'0')}}<small>项</small></strong><p class="stat-note">{{s.note}}</p></div><span class="soft-icon" :class="s.color"><UiIcon :name="s.icon" :size="22"/></span></div></div>
 <div class="two-column"><div><section class="panel"><div class="panel-head"><h2>常用服务</h2><span class="table-count">健康服务，触手可及</span></div><div class="panel-body quick-grid"><button v-for="q in [['appointments','体检预约','calendar',''],['consultations','健康问诊','chat','blue'],['records','健康档案','folder','amber'],['surveys','健康问卷','clipboard','purple']]" :key="q[0]" class="quick-item" @click="navigate(q[0])"><span class="soft-icon" :class="q[3]"><UiIcon :name="q[2]" :size="22"/></span>{{q[1]}}</button></div></section><section class="panel section-gap"><div class="panel-head"><h2>最近健康记录</h2><button class="link-button" @click="navigate('records')">查看全部</button></div><div class="panel-body" style="padding-top:0;padding-bottom:5px"><div v-for="r in state.records.filter(x=>x.studentId===currentUser.id).slice(0,3)" :key="r.id" class="record-row"><span class="soft-icon" :class="r.type==='体检结果'?'':'blue'"><UiIcon :name="r.type==='体检结果'?'pulse':r.type==='健康问诊'?'chat':'clipboard'" :size="17"/></span><div><h3>{{r.title}}</h3><p>{{r.type}} · {{r.operator}}</p></div><time>{{r.date.slice(5)}}</time></div></div></section></div><aside><section class="panel"><div class="panel-head"><h2>下一次体检</h2><UiIcon name="calendar" :size="18" class="muted"/></div><div v-if="pendingAppointment" class="panel-body"><div class="appointment-summary" style="padding:0"><span class="soft-icon"><UiIcon name="hospital"/></span><div><h3>{{typeName(scheduleFor(pendingAppointment.scheduleId).typeId)}}</h3><p>{{hospitalName(scheduleFor(pendingAppointment.scheduleId).hospitalId)}}</p></div></div><div class="info-line" style="padding-top:21px"><span>体检时间</span><strong>{{scheduleFor(pendingAppointment.scheduleId).date.slice(5)}} {{scheduleFor(pendingAppointment.scheduleId).start}}</strong></div><div class="info-line"><span>预约状态</span><StatusTag :value="pendingAppointment.status"/></div><button class="btn btn-soft" style="width:100%;margin-top:14px" @click="tab='mine';navigate('appointments',{appointment:pendingAppointment.id})">查看我的预约</button></div><div v-else class="empty-state"><p>暂无即将到来的预约</p><button class="btn btn-soft" @click="navigate('appointments')">去预约体检</button></div></section><section class="panel section-gap"><div class="panel-head"><h2>健康小贴士</h2><UiIcon name="leaf" :size="18" class="text-teal"/></div><div class="tips-list"><div class="tip"><span class="soft-icon"><UiIcon name="clock" :size="17"/></span><div><h3>让作息更规律一点</h3><p>给学习与休息留出合适的时间，<br>保持相对稳定的作息安排。</p></div></div><div class="tip"><span class="soft-icon amber"><UiIcon name="heart" :size="17"/></span><div><h3>留意身体发出的信号</h3><p>持续不适时及时寻求专业帮助，<br>健康问诊可以协助你了解服务安排。</p></div></div></div></section></aside></div>
 </template>
 <template v-else-if="currentPage==='appointments'">
  <section class="panel appointment-panel">
   <div class="tabs"><button :class="{active:tab==='available'}" @click="tab='available'">预约体检<span class="count-pill">{{availableSchedules.length}}</span></button><button :class="{active:tab==='mine'}" @click="tab='mine'">我的预约<span class="count-pill">{{myAppointments.length}}</span></button></div>
   <AppointmentBooking v-if="tab==='available'" :schedules="availableSchedules" :appointments="myAppointments" :today="bookingToday" @book="book"/>
   <template v-else>
    <div v-if="guidedAppointment" class="appointment-guide-tools"><button class="link-button" @click="navigate('appointments');tab='mine'">收起体检指引</button></div><CheckupGuide v-if="guidedAppointment" :appointment="guidedAppointment"/>
    <div v-else-if="routeQuery.appointment" class="notice">未找到可查看的预约，请在下方选择本人预约。</div>
    <div class="filters"><label class="filter-field">预约状态<select v-model="appointmentStatus"><option value="">全部状态</option><option v-for="status in ['待确认','已确认','已取消','已完成']" :key="status">{{status}}</option></select></label><span class="filter-spacer"></span><span class="table-count">取消预约后，名额会自动释放。</span></div>
    <div class="table-wrap appointment-history"><table><thead><tr><th>预约编号</th><th>医院 / 体检类型</th><th>体检安排</th><th>预约状态</th><th>操作</th></tr></thead><tbody><tr v-for="a in shownAppointments" :key="a.id"><td><strong>{{a.id}}</strong><small>提交于 {{a.createdAt}}</small></td><td>{{hospitalName(scheduleFor(a.scheduleId)?.hospitalId)}}<small>{{typeName(scheduleFor(a.scheduleId)?.typeId)}}</small></td><td>{{a.examDate||scheduleFor(a.scheduleId)?.date}}<small>{{scheduleFor(a.scheduleId)?.start}}–{{scheduleFor(a.scheduleId)?.end}}</small></td><td><StatusTag :value="a.status"/><small v-if="a.reason">{{a.reason}}</small></td><td><div class="table-actions"><TableAction icon="log" @click="navigate('appointments',{appointment:a.id})">体检指引</TableAction><TableAction v-if="['待确认','已确认'].includes(a.status)" icon="close" tone="danger" @click="cancel(a)">取消预约</TableAction><TableAction v-else-if="a.status==='已完成'" icon="folder" @click="navigate('records',{source:a.id})">查看档案</TableAction></div></td></tr></tbody></table></div>
    <div v-if="!filteredAppointments.length" class="empty-state"><UiIcon name="calendar" :size="36"/><h3>暂无符合条件的预约</h3><p>可以调整状态，或到“预约体检”选择日期与时段。</p></div>
    <DataPager v-model:page="page" :total="filteredAppointments.length"/>
   </template>
  </section>
  <div class="notice"><UiIcon name="info" :size="16"/><p><strong>预约小提示：</strong>请按预约时段到场，携带学生证。已确认预约请于体检前一天18:00前取消；检查准备要求以体检中心通知为准。可用名额以提交时的实时结果为准。</p></div>
 </template>
 <template v-else-if="currentPage==='consultations'">
  <section class="panel">
   <ConsultationWorkspace :conversations="myConsultations" :conversation="conversation" mode="student" list-title="我的问诊" v-model:reply="reply" :error="chatError" :send="send" @select="conversationId=$event;chatError=''">
    <template #actions><button v-if="conversation?.status==='待接诊'" class="btn btn-small" @click="withdraw(conversation)">撤销问诊</button></template>
   </ConsultationWorkspace>
  </section>
  <div class="notice"><UiIcon name="info" :size="16"/><p>健康问诊用于沟通健康服务和一般健康问题。持续或明显不适请及时寻求线下专业帮助。</p></div>
 </template>
 <HealthRecords v-else-if="currentPage==='records'"/>
 <template v-else-if="currentPage==='surveys'"><template v-if="submissionDetail"><div class="appointment-guide-tools"><button class="btn" @click="navigate('surveys');surveyTab='mine'">返回提交列表</button></div><SurveySubmissionDetail :submission="submissionDetail"/></template><section v-else-if="chosenSurvey" class="panel"><div class="survey-intro"><h2>{{chosenSurvey.title}}</h2><p>{{chosenSurvey.description}}　版本 V{{chosenSurvey.version}}<br>带 * 的题目为必答题。填写内容将在提交后由指定医生审核。</p></div><form class="survey-form" @submit.prevent="submitSurvey"><div v-for="(q,i) in chosenSurvey.questions" :key="q.id" class="question"><div class="question-title">{{i+1}}. {{q.title}}<b v-if="q.required" class="required"> *</b><small>{{q.type}}</small></div><textarea v-if="q.type==='文本'" v-model="answers[q.id]" :aria-label="q.title" placeholder="请输入你的想法（选填）" maxlength="500"></textarea><label v-for="o in q.options" v-else :key="o" class="choice"><input v-model="answers[q.id]" :type="q.type==='多选'?'checkbox':'radio'" :name="q.id" :value="o"/>{{o}}</label></div><p v-if="surveyError" class="form-error" role="alert">{{surveyError}}</p><div class="survey-footer"><span class="survey-completion">已填写 {{completedQuestions}} / {{chosenSurvey.questions.length}} 题 · 回答保留当前版本</span><button type="submit" class="btn btn-primary">提交问卷</button></div></form></section><section v-else class="panel"><div class="tabs"><button :class="{active:surveyTab==='available'}" @click="surveyTab='available'">可填写问卷<span class="count-pill">{{activeSurveys.length}}</span></button><button :class="{active:surveyTab==='mine'}" @click="surveyTab='mine'">我的提交<span class="count-pill">{{mySubmissions.length}}</span></button></div><div v-if="surveyTab==='available'" class="panel-body content-list"><article v-for="s in activeSurveys" :key="s.id" class="panel list-card"><span class="soft-icon"><UiIcon name="clipboard" :size="24"/></span><div class="list-card-main"><h3>{{s.title}}</h3><p>{{s.description}}</p><div class="list-card-meta"><span>版本 V{{s.version}}</span><span>{{s.questions.length}} 道题目</span><span>截止 {{s.end}}</span><span>预计 {{Math.max(2,Math.ceil(s.questions.length*.35))}} 分钟</span><span>{{s.assessmentEnabled?'健康自评 · 审核后生成评估':'服务调查 · 不生成健康评分'}}</span></div></div><div class="list-card-side"><StatusTag :value="surveySubmitted(s)?'已提交':'已发布'"/><button class="btn btn-small" :class="surveySubmitted(s)?'':'btn-primary'" :disabled="surveySubmitted(s)" @click="startSurvey(s)">{{surveySubmitted(s)?'已提交':'填写问卷'}}</button></div></article></div><div v-else class="table-wrap"><table><thead><tr><th>提交编号</th><th>问卷名称</th><th>提交时间</th><th>审核状态</th><th>审核意见</th><th>操作</th></tr></thead><tbody><tr v-for="s in mySubmissions" :key="s.id"><td>{{s.id}}</td><td>{{state.surveys.find(q=>q.id===s.surveyId)?.title}}<small>版本 V{{s.version}}</small></td><td>{{s.createdAt}}</td><td><StatusTag :value="s.status"/></td><td>{{s.comment||'等待审核'}}<small v-if="s.isSimulated" class="simulation-pill">案例资料</small></td><td><button class="link-button" @click="navigate('surveys',{submission:s.id})">查看回答</button></td></tr></tbody></table><div v-if="!mySubmissions.length" class="empty-state"><p>你还没有提交过问卷。</p></div></div></section><div class="notice"><UiIcon name="shield" :size="17"/><p>问卷答案按版本保存。启用健康评估的问卷在医生审核后生成评估；服务反馈仅保存回答与审核结果。自编评估不作为医疗诊断。</p></div></template>
 <RiskAssessment v-else-if="currentPage==='assessments'" @consult="navigate('consultations');newConsultation($event)"/>

 <template v-else-if="currentPage==='profile'"><div class="profile-dashboard" data-testid="student-profile-dashboard">
  <section class="panel profile-summary"><div class="profile-summary-person"><span class="avatar profile-summary-avatar">{{profile.name.slice(0,1)}}</span><div><h2>{{profile.name}}</h2><p>{{profile.studentNo}} <i>·</i> {{profile.className}}</p></div><StatusTag value="启用"/></div><div class="profile-completion" aria-label="个人健康资料完善度"><div class="profile-completion-heading"><span>资料完善度</span><strong>{{profileCompletion.percent}}%</strong><small>{{profileCompletion.done}} / {{profileCompletion.total}} 项</small></div><div class="profile-completion-track" role="progressbar" aria-label="个人健康资料完善度" :aria-valuenow="profileCompletion.percent" aria-valuemin="0" aria-valuemax="100"><i :style="{width:profileCompletion.percent+'%'}"></i></div><div class="profile-completion-fields"><button v-for="field in profileCompletion.fields" :key="field.id" type="button" :class="{complete:field.complete,optional:field.optional}" :aria-label="`${field.label}${field.complete?'已填写':field.optional?'选填，待填写':'待填写'}`" @click="focusProfileField(field.id)"><i>{{field.complete?'✓':field.optional?'·':'+'}}</i>{{field.label}}<small v-if="field.optional">选填</small></button></div></div><div class="profile-summary-counts"><span><strong>{{healthFollowups.length}}</strong>条跟进</span><span><strong>{{realConsultations.length}}</strong>次问诊</span></div></section>
  <div class="profile-health-layout">
   <section class="panel profile-data-panel"><div class="panel-head"><div><h2>个人资料与健康背景</h2><p>联系方式、既往情况与当前关注</p></div><UiIcon name="user" :size="19"/></div><form class="panel-body" @submit.prevent="saveProfile"><div class="form-grid profile-form-grid">
    <label class="field">姓名<input id="profile-name" v-model="profile.name" required maxlength="30"/></label><label class="field">联系电话<input id="profile-phone" v-model="profile.phone" aria-label="联系电话" type="tel" inputmode="tel" autocomplete="tel" placeholder="用于预约与服务联系" required maxlength="20"/><small>可填写常用手机号；资料仅供授权健康服务使用。</small></label>
    <label class="field">性别<select id="profile-gender" v-model="profile.gender"><option>未填写</option><option>男</option><option>女</option><option>其他</option></select></label><label class="field">出生日期<input id="profile-birth" v-model="profile.birth" type="date"/></label>
    <label class="field">学号<input :value="profile.studentNo" disabled/></label><label class="field">专业班级<input :value="profile.className" disabled/></label>
    <label class="field wide">紧急联系人（选填）<input id="profile-emergency" v-model="profile.emergency" maxlength="160" placeholder="联系人姓名及联系电话"/><small>仅在需要联系你时使用，请先征得联系人的同意。</small></label>
    <label class="field wide">过敏信息<textarea id="profile-allergy" v-model="profile.allergy" rows="2" maxlength="500" placeholder="药物、食物或其他已知过敏；没有请填“无”，尚不清楚请填“未确认”"></textarea><small>请按已知情况填写；有过敏史时注明物质和曾出现的反应。</small></label>
    <label class="field wide">既往病史、手术史与长期用药<textarea id="profile-medicalHistory" v-model="profile.medicalHistory" aria-label="既往病史与长期用药" rows="4" maxlength="2000" placeholder="可写曾确诊或治疗的情况、住院或手术经历、长期用药名称。没有请填“无”，尚不清楚请填“未确认”。"></textarea><small>按时间、情况和目前状态描述即可。内容为本人自述，医生核对后才会形成正式医疗记录。</small></label>
    <label class="field wide">当前想持续关注的问题<textarea id="profile-currentConcern" v-model="profile.currentConcern" aria-label="当前想持续关注的问题" rows="3" maxlength="1000" placeholder="例如：从什么时候开始、出现频率、最近有什么变化"></textarea></label>
   </div><div class="profile-privacy-note"><UiIcon name="shield" :size="16"/><p>健康背景保存在你的个人资料中。只有你选择“带上资料发起问诊”并提交后，相关内容才会交给负责医生；主动开启 AI 候诊时，问诊文字会脱敏后发送至 DeepSeek。</p></div><div class="editor-actions"><button class="btn btn-primary" type="submit">保存资料</button><button class="btn" type="button" @click="profile={...state.profile};notify('已恢复已保存的资料。')">恢复修改</button></div></form></section>
   <aside class="profile-support-column">
    <section class="panel profile-followup-panel"><div class="panel-head"><div><h2>健康变化跟进</h2><p>按自己的感受定期记录，便于回顾</p></div><span class="followup-count">{{healthFollowups.length}} 条</span></div><div class="panel-body"><div class="followup-focus"><span>当前关注</span><p>{{profile.currentConcern?.trim()||'先在左侧填写一个想持续观察的问题。'}}</p></div><form class="profile-followup-form" @submit.prevent="recordHealthFollowup"><fieldset><legend>和上次相比</legend><div class="followup-trends"><button v-for="trend in ['好转','差不多','加重']" :key="trend" type="button" :class="[{active:followupTrend===trend},{better:trend==='好转',worse:trend==='加重'}]" :aria-pressed="followupTrend===trend" @click="followupTrend=trend">{{trend}}</button></div></fieldset><label class="field">补充今天的情况<textarea v-model="followupNote" aria-label="补充今天的情况" rows="2" maxlength="1000" placeholder="记录发生时间、频率或对生活的影响"></textarea></label><button class="btn btn-primary btn-small" type="submit"><UiIcon name="plus" :size="14"/>保存本次记录</button></form><div class="followup-history"><h3>最近记录</h3><article v-for="item in healthFollowups.slice(0,5)" :key="item.id"><span class="followup-marker" :class="{better:item.trend==='好转',worse:item.trend==='加重'}"></span><div><div><strong>{{item.trend}}</strong><time>{{item.createdAt}}</time></div><p>{{item.note}}</p></div></article><p v-if="!healthFollowups.length" class="followup-empty">还没有自我记录。保存后会按时间显示在这里。</p></div></div></section>
    <section class="panel profile-consult-card"><div class="panel-head"><div><h2>和医生 / AI 助手沟通</h2><p>把已有情况带入问诊，后续可继续补充</p></div><span class="ai-status-chip" :class="{available:aiStatus.configured}" role="status"><i></i>{{aiStatus.configured?'AI助手可用':'AI助手暂不可用'}}</span></div><div class="panel-body"><p class="consult-card-copy">提交后由医生接诊。医生未接诊或暂时离开时，你可以在问诊表单中主动开启 AI 候诊助手；问诊内容和自我记录会留在对话里，方便持续回顾。</p><button class="btn btn-primary profile-consult-cta" @click="startHealthConsultation"><UiIcon name="chat" :size="16"/>带上资料发起问诊</button><p class="urgent-care-note">AI 助手不能诊断或开药。突发胸痛、呼吸困难、意识异常等急症，请立即拨打 120，不要等待线上回复。</p><div class="profile-recent-consults"><h3>最近的本人问诊</h3><article v-for="c in realConsultations.slice(0,3)" :key="c.id"><div><strong>{{c.subject}}</strong><time>{{c.createdAt}}</time></div><StatusTag :value="c.status"/><button class="link-button" @click="openConsultation(c)">{{['待接诊','进行中'].includes(c.status)?'继续沟通':'查看记录'}}</button></article><p v-if="!realConsultations.length" class="followup-empty">提交的真实问诊会显示在这里。</p></div></div></section>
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
.followup-history article time,.profile-recent-consults article time{font-size:9px;color:#98a4b4;white-space:nowrap}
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
.profile-recent-consults article{display:grid;grid-template-columns:minmax(0,1fr) auto;gap:6px 8px;padding:9px 0;border-top:1px solid #f0f3f7;align-items:center}
.profile-recent-consults article:first-of-type{border-top:0}
.profile-recent-consults article>div{min-width:0;display:grid;gap:3px}
.profile-recent-consults article>div strong{font-size:10px;color:#526985;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.profile-recent-consults article>.link-button{grid-column:2;grid-row:1 / span 2;font-size:10px;white-space:nowrap}
.profile-recent-consults .status-tag{font-size:9px;padding:2px 6px;justify-self:start}
@media(max-width:1150px){.profile-health-layout{grid-template-columns:minmax(0,1.1fr) minmax(300px,.9fr)}.profile-summary{grid-template-columns:minmax(190px,.7fr) minmax(360px,1.5fr) auto;gap:15px;padding:15px}.profile-completion{padding:0 14px}}
@media(max-width:850px){.profile-health-layout{grid-template-columns:1fr}.profile-support-column{grid-template-columns:repeat(2,minmax(0,1fr));align-items:start}}
@media(max-width:850px){.profile-summary{grid-template-columns:1fr auto}.profile-completion{grid-column:1/-1;grid-row:2;border:0;border-top:1px solid #e7edf6;padding:13px 0 0}.profile-summary-counts{grid-column:2;grid-row:1;display:flex;gap:12px}}
@media(max-width:600px){.profile-summary{grid-template-columns:1fr auto;align-items:start;gap:13px;padding:15px}.profile-summary-counts{align-self:center;display:grid;gap:5px}.profile-completion-fields{gap:5px}.profile-completion-fields button{font-size:9px;padding:5px 6px}.profile-health-layout{gap:14px}.profile-support-column{grid-template-columns:1fr}.profile-data-panel .panel-body{padding:16px}.profile-form-grid{grid-template-columns:1fr;gap:12px}.profile-form-grid .field.wide{grid-column:auto}.profile-privacy-note{margin-top:13px}}
</style>
