<script setup>
// 【前端】【后台管理】连接资源编辑表单与服务端写入，分发排班、问卷、档案和海报页面。
import RiskReviews from '../components/RiskReviews.vue'
import {scheduleEnded} from '../booking-utils.mjs'
import {ref,computed,watch,nextTick} from 'vue'
import ConsultationClosure from '../components/ConsultationClosure.vue'
import AiReplyText from '../components/AiReplyText.vue'
import UiIcon from '../components/UiIcon.vue'
import TableAction from '../components/TableAction.vue'
import StatusTag from '../components/StatusTag.vue'
import DataPager from '../components/DataPager.vue'
import CampusOverview from '../components/CampusOverview.vue'
import ClinicDepartments from '../components/ClinicDepartments.vue'
import ScheduleManager from '../components/ScheduleManager.vue'
import SchedulePreview from '../components/SchedulePreview.vue'
import StudentDossier from '../components/StudentDossier.vue'
import RecordDrawer from '../components/RecordDrawer.vue'
import AssessmentDetail from '../components/AssessmentDetail.vue'
import CheckupGuide from '../components/CheckupGuide.vue'
import AssessmentRules from '../components/AssessmentRules.vue'
import SurveyDesigner from '../components/SurveyDesigner.vue'
import SurveyResponses from '../components/SurveyResponses.vue'
import PosterManager from '../components/PosterManager.vue'
import {currentUser,saveEntity,toggleEntity,appointmentAction,confirmAppointmentApi,publishSurveyApi,closeSurveyApi,resetUserPassword,state,currentPage,routeQuery,navigate,DEMO_DAY,demoDateLabel,userName,hospitalName,typeName,scheduleFor,notify,openForm,confirmAction,cancelAppointment,log,dateAfter} from '../store'
const ruleManager=ref(null)
const answersSurvey=ref('')
const clinicKind=ref('campus')
const page=ref(1),search=ref(''),filterRole=ref(''),statusFilter=ref(''),editor=ref(null)
const titles={predictions:'病情预测管理',overview:'管理概览',users:'人员与账号',doctors:'医生管理',hospitals:'校医院科室',types:'体检类型',schedules:'体检排班',appointments:'预约管理',consultations:'问诊管理',records:'健康档案',surveys:'问卷管理',rules:'评估规则',assessments:'评级与风险记录',banners:'活动与海报',audit:'操作日志'}
const descriptions={predictions:'管理复核任务、核对规则版本，跟进待处理的随访。',overview:'集中查看校园健康服务，关注每一项待办与进展。',users:'学生可自行注册。医生和管理员账号请通过“新增账号”创建并分配。',doctors:'分配校内接诊科室，关联外聘医生的来源医院，查看排班和预约。',hospitals:'管理校内接诊科室，维护外聘医生和转诊所需的院外协作机构。',types:'配置检查内容、准备要求与到场流程，供学生预约时查看。',schedules:'关联科室、体检类型、负责医生和报到地点，发布清晰的体检安排。',appointments:'处理预约确认与取消，保持排班名额与预约状态一致。',consultations:'查看健康问诊与负责关系，保留沟通和病历历史。',records:'按学生查看健康记录，追溯体检、问诊与评估来源。',surveys:'编排问卷、维护发布版本，跟踪学生填写与审核进度。',rules:'维护生活习惯评估规则与版本，让每次计算依据清晰可查。',assessments:'查看健康评级、风险提示和规则版本，可在详情中查阅原始问卷。',banners:'管理学生首页的活动入口和登录页的公开轮播海报。',audit:'按操作人、操作类型或详情查找记录，核对操作时间与处理结果。'}
watch(currentPage,()=>{clinicKind.value='campus';page.value=1;search.value='';filterRole.value='';statusFilter.value=''})
watch([search,filterRole,statusFilter],()=>page.value=1)
// 【前端】【后台管理】各资源的列表字段和表单配置，实际写入由 editEntity 发起。
const config=computed(()=>({
 // 【前端】【医生管理】管理员表格复用 users 数据。rows 只取角色为医生的账号，value 计算开放排班和待处理预约。
 doctors:{key:'users',singular:'医生',columns:[['name','医生'],['hospitalId','接诊科室'],['externalHospitalId','聘用来源'],['department','科室 / 所属单位'],['assigned','开放排班'],['pending','待处理预约'],['enabled','状态']]},
 // 【前端】【人员与账号】展示各角色共用的账号列，新增和编辑由 editEntity 组装字段。
 users:{key:'users',singular:'账号',prefix:'U',columns:[['name','姓名'],['number','学号 / 工号'],['role','角色'],['department','班级 / 所属单位'],['phone','联系方式'],['enabled','账号状态']]},
 hospitals:{key:'hospitals',singular:clinicKind.value==='external'?'院外机构':'科室',prefix:'H',columns:[['name','科室 / 机构名称'],['address','服务地址'],['phone','联系电话'],['hours','服务时间'],['enabled','状态']]},
 // 【前端】【体检类型】维护项目名称、预计时长和说明，关联排班可在 SchedulePreview 中查看。
 types:{key:'examTypes',singular:'体检类型',prefix:'E',columns:[['name','类型名称'],['description','项目说明'],['duration','预计时长（分钟）'],['preparation','检查准备'],['serviceFlow','到场流程'],['enabled','状态']]},
 schedules:{key:'schedules',singular:'排班',prefix:'SC',columns:[['hospitalId','校内科室'],['typeId','体检类型'],['doctorId','负责医生'],['checkinLocation','报到地点'],['date','体检日期'],['time','开放时段'],['capacity','总名额'],['reserved','已占名额'],['status','状态']]},
 rules:{key:'rules',singular:'评估规则',prefix:'R',columns:[['name','规则名称'],['type','规则类型'],['version','版本'],['description','规则说明'],['appliesTo','适用范围'],['sourceNote','依据与来源'],['reviewSteps','复核步骤'],['revisionNote','变更说明'],['enabled','状态']]},
 // 【前端】【预约管理】按预约编号、学生和排班展示预约，详情由 selectedAppointment 定位。
 appointments:{key:'appointments',singular:'预约',columns:[['appointmentNumber','预约编号'],['studentId','学生'],['scheduleId','体检安排'],['createdAt','提交时间'],['status','预约状态']]},
 // 【前端】【问诊管理】管理员查看问诊状态与学生结束后的复核结果，详情保留原始消息。
 consultations:{key:'consultations',singular:'问诊',columns:[['subject','问诊标题'],['studentId','学生'],['doctorId','负责医生'],['createdAt','发起时间'],['status','状态'],['closureDecision','学生结束后复核']]},
 // 【前端】【评级与风险记录】列表和导出共用这些字段，从 selectedAssessment 查看评估依据和原始问卷。
 assessments:{key:'assessments',singular:'评估记录',columns:[['studentId','学生'],['date','评估日期'],['score','参考分值'],['level','评估结果'],['rule','规则版本']]},
 // 【前端】 【操作日志】表格和 CSV 共用操作时间、操作人、类型、详情与结果列。
 audit:{key:'logs',singular:'操作日志',columns:[['at','操作时间'],['operator','操作人'],['action','操作类型'],['detail','操作详情'],['result','处理结果']]}
}[currentPage.value]))
const rows=computed(()=>{const c=config.value;if(!c)return[]
 // 【前端】【操作日志】按当前表格的可见列搜索操作人、操作详情和处理结果。
 if(currentPage.value==='audit'){
  const keyword=search.value.trim().toLowerCase()
  return state.logs.filter(log=>c.columns.some(([key])=>String(log[key]??'').toLowerCase().includes(keyword)))
 }
 return state[c.key].filter(x=>(currentPage.value!=='doctors'||x.role==='医生')&&(!routeQuery.value.doctor||x.doctorId===routeQuery.value.doctor)&&(!routeQuery.value.type||x.typeId===routeQuery.value.type)&&(!routeQuery.value.hospital||x.hospitalId===routeQuery.value.hospital||currentPage.value==='doctors'&&x.externalHospitalId===routeQuery.value.hospital)&&(!routeQuery.value.schedule||x.scheduleId===routeQuery.value.schedule)&&(!search.value||Object.values(x).filter(v=>typeof v!=='object').join(' ').includes(search.value)||userName(x.studentId).includes(search.value)||currentPage.value==='doctors'&&[x.hospitalId,x.externalHospitalId].some(id=>id&&hospitalName(id).includes(search.value)))&&(!filterRole.value||x.role===filterRole.value)&&(!statusFilter.value||x.status===statusFilter.value))})
const currentRows=computed(()=>rows.value.slice((page.value-1)*6,page.value*6))
const editable=computed(()=>['users','doctors','hospitals','types','schedules','rules'].includes(currentPage.value))
// 【前端】 【问卷管理】按标题、编号和审核医生筛选问卷，编辑后按问卷编号恢复所在页。
const surveys=computed(()=>state.surveys.filter(x=>(!search.value||[x.title,x.id,userName(x.reviewerId)].some(v=>v.toLowerCase().includes(search.value.trim().toLowerCase())))&&(!statusFilter.value||x.status===statusFilter.value)))
const pendingReview=computed(()=>state.submissions.filter(x=>!x.isSimulated&&x.status==='待审核'))
const selectedAppointment=computed(()=>state.appointments.find(a=>a.id===routeQuery.value.appointment))
function legacyOrigin(row){
 return row?.role==='医生'&&state.hospitals.find(h=>h.id===row.hospitalId&&h.kind==='external')
}
function value(row,k){
 if(k==='closureDecision')return row.studentEndedAt?(row.closureDecision||'待复核'):'—'
 if(k==='doctorId'&&currentPage.value==='consultations')return row.doctorId?userName(row.doctorId):row.closureReviewerId?userName(row.closureReviewerId)+'（复核）':'未分配'
 if(k==='status'&&currentPage.value==='appointments'&&row.status==='已确认')return row.arrivedAt?'已到场':row.checkedInAt?'已报到':row.status
 if(k==='hospitalId'&&legacyOrigin(row))return '待分配校内科室'
 if(k==='externalHospitalId'){
  const id=row[k]||legacyOrigin(row)?.id
  return id?'外聘 · '+hospitalName(id):'校内'
 }
 if(k==='assigned')return state.schedules.filter(s=>(s.doctorId===row.id||s.team?.members.some(m=>m.doctorId===row.id))&&s.status==='开放'&&!scheduleEnded(s,state.serverDate||DEMO_DAY,state.serverTime)).length+' 个';if(k==='pending')return state.appointments.filter(a=>['待确认','已确认'].includes(a.status)&&scheduleFor(a.scheduleId)?.doctorId===row.id).length+' 项';if(k==='checkinLocation')return row.checkinLocation||state.hospitals.find(h=>h.id===row.hospitalId)?.address||'待完善';if(k==='doctorId')return row[k]?userName(row[k]):'院内协作（未指定）';if(k==='studentId')return userName(row[k]);if(k==='subject')return row.isSimulated?'预置问诊 · '+row[k]:row[k];if(k==='hospitalId')return hospitalName(row[k]);if(k==='typeId')return typeName(row[k]);if(k==='time')return `${row.start}–${row.end}`;if(k==='scheduleId'){const s=scheduleFor(row[k]);return s?`${s.date} ${s.start}`:'—'}if(k==='version')return 'V'+row[k];return row[k]??'—'}
// 【前端】【体检排班】管理员通用编辑入口，根据资源类型组装字段、关联医生与排班分工。
function editEntity(row){const c=config.value;let fields=[],values={...row};const enabled={key:'enabledValue',label:'状态',type:'select',options:['启用','停用'],required:true};values.enabledValue=row?.enabled===false?'停用':'启用';
 // 【前端】 【人员与账号】首次创建时指定账号角色，编辑已有人员时保留原角色。
 if(['users','doctors'].includes(currentPage.value)){fields=[{key:'name',label:'姓名',required:true},{key:'number',label:'学号 / 工号',required:true},{key:'role',label:'角色',type:'select',options:['学生','医生','管理员'],required:true},{key:'department',label:'班级 / 所属单位',required:true},{key:'phone',label:'联系方式',required:true},enabled];values.role||=currentPage.value==='doctors'?'医生':'学生';if(row||currentPage.value==='doctors')fields=fields.filter(f=>f.key!=='role')}
 // 【前端】 【校医院科室】校内科室与院外机构共用编辑表单，由 kind 区分用途。
 if(currentPage.value==='hospitals')fields=[{key:'kind',label:'机构用途',type:'select',options:[{value:'campus',label:'校内科室'},{value:'external',label:'院外协作机构'}],required:true},{key:'description',label:'服务说明',type:'textarea',wide:true,maxlength:1000},{key:'name',label:'科室 / 机构名称',required:true,wide:true},{key:'address',label:'服务地址',required:true,wide:true},{key:'phone',label:'联系电话',required:true},{key:'hours',label:'服务时间',required:true},enabled]
 // 【前端】 【体检类型】设置体检时长和项目说明，保存时将 types 交给 saveEntity。
 if(currentPage.value==='types')fields=[{key:'name',label:'体检类型名称',required:true},{key:'duration',label:'预计时长（分钟）',type:'number',required:true,min:5,max:300},{key:'description',label:'体检项目说明',type:'textarea',required:true,wide:true},{key:'preparation',label:'检查准备要求',type:'textarea',required:true,wide:true},{key:'serviceFlow',label:'到场流程（每行一步）',type:'textarea',required:true,wide:true,rows:5,maxlength:2000},enabled];if(currentPage.value==='types')values.serviceFlow||='提交预约并等待确认\n按预约时间到报到地点核验身份\n按照现场指引完成检查\n医生审核归档后，在健康档案查看结果'
 // 【前端】 【体检排班】根据所选科室筛选负责医生，再配置日期、时段、容量和分项人员。
 if(currentPage.value==='schedules'){fields=[{key:'hospitalId',label:'校内科室',type:'select',options:state.hospitals.filter(x=>x.enabled&&x.kind==='campus'||x.id===row?.hospitalId).map(x=>({value:x.id,label:x.name})),required:true},{key:'typeId',label:'体检类型',type:'select',options:state.examTypes.filter(x=>x.enabled||x.id===row?.typeId).map(x=>({value:x.id,label:x.name})),required:true},{key:'date',label:'体检日期',type:'date',required:true},{key:'capacity',label:'总名额',type:'number',required:true,min:Math.max(1,row?.reserved||0),max:500},{key:'start',label:'开始时间',type:'time',required:true},{key:'end',label:'结束时间',type:'time',required:true},{key:'status',label:'开放状态',type:'select',options:['开放','关闭'],required:true}];values={date:dateAfter(3),start:'08:30',end:'11:30',capacity:30,status:'开放',hospitalId:'H001',typeId:'E001',...values}}
 if(currentPage.value==='schedules'){values.team=row?.team?JSON.parse(JSON.stringify(row.team)):null;fields.push({key:'doctorId',label:'负责医生',type:'select',options:v=>state.users.filter(u=>u.role==='医生'&&u.enabled&&u.hospitalId===v.hospitalId).map(u=>({value:u.id,label:u.name+' · '+(u.externalHospitalId?'外聘 · '+hospitalName(u.externalHospitalId):u.department)})),required:v=>v.status==='开放'||!!v.team},{key:'team',type:'examTeam'},{key:'checkinLocation',label:'具体报到地点（留空使用医院地址）',wide:true,maxlength:240},{key:'notes',label:'到场补充说明',type:'textarea',wide:true,maxlength:1000});values.doctorId||=routeQuery.value.doctor||'';if(!row&&values.doctorId)values.hospitalId=state.users.find(u=>u.id===values.doctorId)?.hospitalId||values.hospitalId;if(routeQuery.value.type&&!row)values.typeId=routeQuery.value.type}
 // 【前端】 【医生管理】新增和编辑医生时分别选择校内接诊科室和外聘来源，保存及启停都提交到 users。
 if(['users','doctors'].includes(currentPage.value)){
  const departments=state.hospitals.filter(h=>h.enabled&&h.kind==='campus')
  const previous=legacyOrigin(row)
  if(previous){
   values.hospitalId=''
   values.externalHospitalId=previous.id
  }
  fields.push({key:'hospitalId',label:'医生所属科室',type:'select',visible:v=>v.role==='医生',required:true,wide:true,
   options:departments.map(h=>({value:h.id,label:h.name})),hint:!departments.length?'请先在科室管理中启用校内科室。':previous?'原机构为院外医院，请为医生分配校内接诊科室。':''})
  const origin=state.hospitals.find(h=>h.id===routeQuery.value.hospital&&h.enabled)
  values.hospitalId||=!row&&origin?.kind==='campus'?origin.id:''
  const partners=state.hospitals.filter(h=>h.kind==='external'&&(h.enabled||h.id===values.externalHospitalId))
  fields.push({key:'externalHospitalId',label:'所属院外机构',type:'select',visible:v=>v.role==='医生',wide:true,
    options:[{value:'internal',label:'校内医生（不关联院外机构）'},...partners.map(h=>({value:h.id,label:h.name+(h.enabled?'':'（已停用，请重新选择）')}))],
    hint:'外聘医生请选择来源医院。排班、报到和接诊权限仍以校内科室为准。'})
  values.externalHospitalId||=!row&&origin?.kind==='external'?origin.id:'internal'
  if(!row)fields.push({key:'initialPassword',label:'初始密码',type:'password',required:true,wide:true,maxlength:72,placeholder:'至少 10 位，包含字母和数字'})
 }
 if(currentPage.value==='hospitals')values.kind||=clinicKind.value
 openForm({title:`${row?'编辑':'新增'}${c.singular}`,description:currentPage.value==='schedules'?'同一医生的排班时间不能重叠，前一场结束后可立即安排下一场。已有预约的排班只能调整容量或关闭；需要更改医生或地点时，请关闭原时段并另建排班。':['users','doctors'].includes(currentPage.value)?(row?'账号角色已确定，可更新个人资料和启用状态。':'请为新账号单独设置初始密码，首次登录时须修改。'):'资料保存到项目数据库，历史业务引用会保留。',fields,values,onSubmit:async v=>{const data={...v,enabled:v.enabledValue==='启用'};delete data.enabledValue;if(['users','doctors'].includes(currentPage.value))data.externalHospitalId=data.role==='医生'&&data.externalHospitalId!=='internal'?data.externalHospitalId:'';await saveEntity(currentPage.value==='doctors'?'users':currentPage.value,row,data)}})
}
function toggle(row){confirmAction(row.enabled?'停用确认':'启用确认','状态变更将保存到数据库；已产生的历史记录会保留。',()=>toggleEntity(currentPage.value==='doctors'?'users':currentPage.value,row),row.enabled?'确认停用':'确认启用')}
// 【前端】 【预约管理】确认、拒绝和取消预约前核对当前记录，写入后刷新余号。
function confirmAppointment(a){confirmAction('确认体检预约',`${userName(a.studentId)} · ${a.appointmentNumber}。确认前请核对排班安排。`,()=>confirmAppointmentApi(a),'确认预约')}
function cancel(a){openForm({title:a.status==='待确认'?'拒绝预约':'取消预约',description:'操作后释放本次预约占用的名额，历史记录保留。',fields:[{key:'reason',label:'处理原因',type:'textarea',required:true,wide:true}],submitText:'确认处理',onSubmit:v=>a.status==='待确认'?appointmentAction(a,'reject',v.reason):cancelAppointment(a,v.reason)})}
// 【前端】【导出】按当前筛选结果和可见列生成 CSV，完整业务 JSON 由数据与备份页导出。
function exportCsv(){const c=config.value;if(!c)return;const quote=v=>'"'+(/^[\s]*[=+@-]/.test(String(v??''))?"'"+String(v??''):String(v??'')).replaceAll('"','""')+'"';const csv='\uFEFF'+[c.columns.map(x=>quote(x[1])).join(','),...rows.value.map(r=>c.columns.map(([k])=>quote(k==='enabled'?(r.enabled?'启用':'停用'):value(r,k))).join(','))].join('\r\n');const url=URL.createObjectURL(new Blob([csv],{type:'text/csv;charset=utf-8'}));const a=document.createElement('a');a.href=url;a.download=titles[currentPage.value]+'_'+DEMO_DAY+'.csv';a.click();URL.revokeObjectURL(url);notify('筛选结果已导出为 CSV。')}
// 【前端】功能模块 · 健康问卷创建与编辑功能实现
// 【前端】【健康问卷】进入设计器，保存问卷版本后可发布、关闭或查看回收结果。
// 【前端】【问卷管理】新建、编辑或复制问卷，交给 SurveyDesigner 编排题目，发布后冻结版本。
function surveyEdit(source,clone=false){
 const start=state.serverDate||DEMO_DAY
 const copy=source?JSON.parse(JSON.stringify(source)):{
   id:null,title:'',description:'',version:1,status:'草稿',start,end:dateAfter(20),
   reviewerId:state.users.find(u=>u.role==='医生'&&u.enabled)?.id||'',
   assessmentEnabled:false,assessmentMethod:'legacy',questions:[]
 }
 if(clone){
   copy.seriesCode=source.seriesCode||source.id
   copy.id=null
   copy.version=Math.max(...state.surveys.filter(x=>(x.seriesCode||x.id)===copy.seriesCode).map(x=>x.version))+1
   copy.status='草稿'
   if(copy.end<start){copy.start=start;copy.end=dateAfter(20)}
 }
 editor.value=copy
 nextTick(()=>window.scrollTo(0,0))
}
async function surveySaved(id){
 editor.value=null
 statusFilter.value=search.value=answersSurvey.value=''
 await nextTick()
 const index=surveys.value.findIndex(s=>s.id===id)
 page.value=Math.max(1,Math.floor(index/6)+1)
 await nextTick()
 document.querySelector('[data-saved-survey="'+id+'"]')?.scrollIntoView({block:'center'})
}
function publishSurvey(s){confirmAction('发布问卷',`发布《${s.title}》V${s.version}后题目冻结，同系列旧版本停止接收新回答。`,()=>publishSurveyApi(s),'确认发布')}
function closeSurvey(s){confirmAction('关闭问卷','停止接收新的回答，保留已有答案与审核历史。',()=>closeSurveyApi(s),'确认关闭')}
// 【前端】【账号权限】管理员从人员列表发起密码重置。
// 【前端】【重置密码】管理员设置新初始密码，下次登录时该用户需修改密码。
function passwordReset(user){openForm({title:'重置账号密码',description:`为 ${user.name} 设置新的初始密码，下次登录时需要修改。`,fields:[{key:'password',label:'新初始密码',type:'password',required:true,wide:true,maxlength:72}],onSubmit:v=>resetUserPassword(user,v.password)})}
// 【前端】【问卷回答】按问卷编号切换至回收结果，答卷详情使用提交时的快照。
function viewAnswers(s){answersSurvey.value=s.id;nextTick(()=>document.querySelector('.survey-responses')?.scrollIntoView({block:'start'}))}
function closeAnswers(){answersSurvey.value='';window.scrollTo(0,0)}
function useLifestyleTemplate(){const source=state.surveys.find(s=>s.id==='CHLIFE_V3');if(!source){notify('问卷模板尚未载入，请刷新后重试。');return}surveyEdit(source,true);editor.value.seriesCode='';editor.value.version=1;editor.value.title='校园生活习惯自评（新问卷）';editor.value.start=state.serverDate||DEMO_DAY;editor.value.end=dateAfter(20)}
// 【前端】 【问诊管理】根据链接中的 consultation 打开会话详情，同时展示复核意见和归档情况。
const selectedConsultation=computed(()=>state.consultations.find(c=>c.id===routeQuery.value.consultation))
// 【前端】 【评级与风险记录】根据评估编号查找记录，详情可追溯到提交时的问卷。
const selectedAssessment=computed(()=>state.assessments.find(a=>a.id===routeQuery.value.assessment))
const consultationTitle=consultation=>consultation?.isSimulated?'预置问诊 · '+consultation.subject:consultation?.subject||''
watch([currentPage,routeQuery],()=>{if(currentPage.value!=='surveys'){answersSurvey.value='';return}if(routeQuery.value.submission){const submission=state.submissions.find(s=>s.id===routeQuery.value.submission);if(submission){answersSurvey.value=submission.surveyId;nextTick(()=>document.querySelector('.survey-responses')?.scrollIntoView({block:'start'}))}}})
</script>
<template>
 <div v-if="editor" v-show="currentPage==='surveys'"><SurveyDesigner :visible="currentPage==='surveys'" :survey="editor" @exit="editor=null" @saved="surveySaved"/></div>
 <div v-if="currentPage!=='surveys'||!editor" class="page-heading"><div><h1>{{titles[currentPage]}}</h1><p>{{descriptions[currentPage]}}</p></div><div class="heading-actions"><span v-if="currentPage==='overview'" class="date-pill"><UiIcon name="calendar" :size="16"/>今天 · {{demoDateLabel}}</span><template v-if="config"><button class="btn" @click="exportCsv"><UiIcon name="download" :size="15"/>{{['schedules','hospitals'].includes(currentPage)?'导出全部':'导出'}}</button><button v-if="editable" class="btn btn-primary" @click="currentPage==='rules'?ruleManager.create():editEntity()"><UiIcon name="plus" :size="20"/>新增{{config.singular}}</button></template><button v-if="currentPage==='surveys'&&!editor" class="btn" @click="useLifestyleTemplate">使用四维问卷模板</button><button v-if="currentPage==='surveys'&&!editor" class="btn btn-primary" @click="surveyEdit()"><UiIcon name="plus" :size="20"/>新建问卷</button></div></div>
 <CampusOverview v-if="currentPage==='overview'"/>
 <ClinicDepartments v-else-if="currentPage==='hospitals'" v-model:kind="clinicKind" @edit="editEntity($event)" @toggle="toggle"/>
 <ScheduleManager v-else-if="currentPage==='schedules'" @edit="editEntity($event)"/>
 <RiskReviews v-else-if="currentPage==='predictions'"/>
 <AssessmentRules v-else-if="currentPage==='rules'" ref="ruleManager"/>
 <StudentDossier v-else-if="currentPage==='records'"/>
 <template v-else-if="config"><div v-if="['doctors','types','schedules'].includes(currentPage)" class="service-setup"><UiIcon name="hospital" :size="22"/><p><strong>医生与体检服务相互关联</strong>先指定校内接诊科室，再为体检项目安排医生和报到地点。外聘医生可另选所属院外机构，已有预约保留原安排。</p><button v-if="currentPage!=='doctors'" class="btn btn-small" @click="navigate('doctors')">医生管理</button><button v-else class="btn btn-small" @click="navigate('types')">配置体检类型</button></div><div v-if="currentPage==='doctors'&&routeQuery.hospital||currentPage==='schedules'&&(routeQuery.doctor||routeQuery.type||routeQuery.hospital)||currentPage==='appointments'&&routeQuery.schedule" class="notice"><UiIcon name="info" :size="16"/><p>正在查看关联{{currentPage==='doctors'?'医生':currentPage==='schedules'?'排班':'预约'}}：{{routeQuery.doctor?userName(routeQuery.doctor):routeQuery.type?typeName(routeQuery.type):routeQuery.hospital?hospitalName(routeQuery.hospital):routeQuery.schedule}}</p><TableAction @click="navigate(currentPage)" icon="chevron" tone="neutral">查看全部</TableAction></div><section class="panel"><div class="filters"><label class="filter-field grow">搜索{{config.singular}}<div class="search-input"><UiIcon name="search" :size="16"/><input v-model="search" :placeholder="currentPage==='users'?'输入姓名、学号或工号':currentPage==='doctors'?'输入医生姓名、接诊科室或来源医院':currentPage==='audit'?'输入操作人、操作类型或详情关键词':'输入名称、编号或关键词'" :aria-label="'搜索'+config.singular"/></div></label><label v-if="currentPage==='users'" class="filter-field">账号角色<select v-model="filterRole"><option value="">全部角色</option><option v-for="r in ['学生','医生','管理员']" :key="r">{{r}}</option></select></label><label v-if="['appointments','consultations','schedules'].includes(currentPage)" class="filter-field">状态<select v-model="statusFilter"><option value="">全部状态</option><option v-for="s in currentPage==='appointments'?['待确认','已确认','已完成','已取消','已拒绝','未到检','已过期','已改期']:currentPage==='consultations'?['待接诊','进行中','已结束','已撤销']:['开放','关闭']" :key="s">{{s}}</option></select></label><button class="btn" @click="search='';filterRole='';statusFilter='';navigate(currentPage)">重置</button></div><div class="table-wrap"><table :class="{'audit-table':currentPage==='audit'}"><thead><tr><th v-for="c in config.columns" :key="c[0]">{{c[1]}}</th><th v-if="editable||['appointments','consultations','assessments'].includes(currentPage)">操作</th></tr></thead><tbody><tr v-for="r in currentRows" :key="r.id"><td v-for="(c,i) in config.columns" :key="c[0]"><div v-if="['users','doctors'].includes(currentPage)&&c[0]==='name'" class="table-person"><span class="avatar" :class="r.role==='医生'?'doctor':r.role==='管理员'?'admin':'student'">{{r.name.slice(0,1)}}</span><strong>{{r.name}}</strong></div><span v-else-if="c[0]==='role'" class="role-pill" :class="r.role==='学生'?'student':r.role==='管理员'?'admin':'doctor'">{{r.role}}</span><StatusTag v-else-if="c[0]==='enabled'" :value="r.enabled?'启用':'停用'"/><StatusTag v-else-if="c[0]==='status'||c[0]==='result'" :value="value(r,c[0])"/><template v-else><strong v-if="i===0">{{value(r,c[0])}}</strong><template v-else>{{value(r,c[0])}}</template><small v-if="i===0&&['users','hospitals','types','rules'].includes(currentPage)">{{r.id}}</small><small v-if="c[0]==='scheduleId'">{{hospitalName(scheduleFor(r.scheduleId)?.hospitalId)}}</small></template></td><td v-if="editable" class="table-actions"><TableAction v-if="currentPage==='users'&&state.authorizedStudentIds.includes(r.id)" @click="navigate('records',{student:r.id})" icon="folder">查看档案</TableAction><TableAction v-if="currentPage==='doctors'" @click="navigate('schedules',{doctor:r.id})" icon="calendar">查看排班</TableAction><SchedulePreview v-if="currentPage==='types'" :exam="r"/><TableAction v-if="currentPage==='hospitals'" @click="navigate('schedules',{hospital:r.id})" icon="calendar">查看排班</TableAction><TableAction v-if="currentPage==='schedules'" @click="navigate('appointments',{schedule:r.id})" icon="calendar">查看预约</TableAction><TableAction @click="editEntity(r)" icon="edit" tone="neutral">编辑</TableAction><TableAction v-if="['users','doctors'].includes(currentPage)&&r.id!==currentUser.id" @click="passwordReset(r)" icon="key" tone="neutral">重置密码</TableAction><TableAction v-if="currentPage!=='schedules'&&!['pending','rejected'].includes(r.registrationStatus)" @click="toggle(r)" :icon="r.enabled?'close':'check'" :tone="r.enabled?'danger':'neutral'">{{r.enabled?'停用':'启用'}}</TableAction></td><td v-else-if="currentPage==='appointments'"><div class="table-actions"><TableAction @click="navigate('appointments',{...routeQuery,appointment:r.id})" icon="log">服务详情</TableAction><TableAction v-if="r.status==='待确认'" @click="confirmAppointment(r)" icon="check">确认</TableAction><TableAction v-if="!r.arrivedAt&&['待确认','已确认'].includes(r.status)" @click="cancel(r)" icon="close" tone="danger">{{r.status==='待确认'?'拒绝':'取消'}}</TableAction><span v-else class="muted">历史记录</span></div></td><td v-else-if="currentPage==='consultations'"><TableAction @click="navigate('consultations',{consultation:r.id})" icon="chat">查看详情</TableAction></td><td v-else-if="currentPage==='assessments'"><div class="table-actions"><TableAction @click="navigate('assessments',{assessment:r.id})" icon="log">查看详情</TableAction><TableAction @click="navigate('records',{student:r.studentId})" icon="folder">学生档案</TableAction></div></td></tr></tbody></table><div v-if="!rows.length" class="empty-state"><UiIcon name="search" :size="36"/><h3>暂无符合条件的记录</h3><p>调整筛选条件，或新增需要维护的基础资料。</p></div></div><DataPager v-model:page="page" :total="rows.length"/></section><div class="notice"><UiIcon name="shield" :size="16"/><p>{{currentPage==='audit'?'历史日志优先使用当时的记录，部分名称按现有资料显示。操作详情不展示密码、问诊正文或问卷答案。':'基础资料与历史业务关联，停用或关闭不会删除已有记录。'}}</p></div></template>
 <template v-else-if="currentPage==='surveys'"><template v-if="!editor"><div class="stats-grid"><div v-for="s in [{label:'问卷总数',n:state.surveys.length,icon:'clipboard',color:''},{label:'已发布',n:state.surveys.filter(x=>x.status==='已发布').length,icon:'check',color:'blue'},{label:'草稿待完善',n:state.surveys.filter(x=>x.status==='草稿').length,icon:'edit',color:'amber'},{label:'待审核回答',n:pendingReview.length,icon:'clock',color:'purple'}]" :key="s.label" class="panel stat"><div><p class="stat-label">{{s.label}}</p><strong class="stat-value">{{String(s.n).padStart(2,'0')}}<small>份</small></strong></div><span class="soft-icon" :class="s.color"><UiIcon :name="s.icon" :size="22"/></span></div></div><section class="panel"><div class="filters"><label class="filter-field grow">问卷名称<div class="search-input"><UiIcon name="search" :size="16"/><input v-model="search" placeholder="搜索名称、编号或审核医生" aria-label="搜索问卷"/></div></label><label class="filter-field">发布状态<select v-model="statusFilter"><option value="">全部状态</option><option v-for="s in ['草稿','已发布','已关闭']" :key="s">{{s}}</option></select></label><span class="table-count">共 {{surveys.length}} 份问卷</span><button class="btn" @click="search='';statusFilter=''">重置</button></div><div class="table-wrap"><table><thead><tr><th>问卷名称</th><th>版本 / 题目</th><th>填写时间</th><th>审核医生</th><th>状态</th><th>提交数</th><th>操作</th></tr></thead><tbody><tr v-for="s in surveys.slice((page-1)*6,page*6)" :key="s.id" :data-saved-survey="s.id"><td><div class="hospital-cell"><span class="hospital-mini" style="background:#f1f4f9;color:#9dabc2"><UiIcon name="clipboard" :size="17"/></span><div><strong>{{s.title}}</strong><small>{{s.id}}</small></div></div></td><td>V{{s.version}}<small>{{s.questions.length}} 道题目</small></td><td>{{s.start}}<small>至 {{s.end}}</small></td><td>{{userName(s.reviewerId)}}</td><td><StatusTag :value="s.status"/></td><td>{{state.submissions.filter(x=>x.surveyId===s.id).length}} 份<small v-if="state.submissions.some(x=>x.surveyId===s.id&&x.isSimulated)">含 {{state.submissions.filter(x=>x.surveyId===s.id&&x.isSimulated).length}} 份预置记录</small></td><td><div class="table-actions"><template v-if="s.status==='草稿'"><TableAction @click="surveyEdit(s)" icon="edit" tone="neutral">编辑</TableAction><TableAction @click="publishSurvey(s)" icon="check">发布</TableAction></template><template v-else><TableAction @click="viewAnswers(s)" icon="clipboard">查看回答</TableAction><TableAction @click="surveyEdit(s,true)" icon="plus" tone="neutral">新版本</TableAction><TableAction v-if="s.status==='已发布'" @click="closeSurvey(s)" icon="close" tone="danger">关闭</TableAction></template></div></td></tr></tbody></table><div v-if="!surveys.length" class="empty-state"><UiIcon name="clipboard" :size="36"/><h3>暂无符合条件的问卷</h3><p>可以调整筛选条件或新建问卷。</p></div></div><DataPager v-model:page="page" :total="surveys.length"/></section><SurveyResponses v-if="answersSurvey" :survey-id="answersSurvey" class="section-gap" @close="closeAnswers"/><div class="notice"><UiIcon name="info" :size="16"/><p><strong>版本管理说明：</strong>问卷发布后题目与选项冻结。如需调整，请创建新版本；历史答案与评估继续关联提交时的版本，避免覆盖已产生的结果。</p></div><section class="panel"><div class="panel-head"><h2>问卷处理流程</h2><span class="table-count">从编排到结果，每一步均有记录</span></div><div class="panel-body" style="display:flex;gap:10px;justify-content:space-between;color:#8a9f98;font-size:12px;flex-wrap:wrap"><span>编排题目 · 保存草稿</span><UiIcon name="chevron" :size="15"/><span>核对版本 · 发布问卷</span><UiIcon name="chevron" :size="15"/><span>学生填写 · 医生审核</span><UiIcon name="chevron" :size="15"/><span>生成评估 · 保留历史</span></div></section></template></template>
 <PosterManager v-else-if="currentPage==='banners'"/>
 <RecordDrawer v-if="currentPage==='consultations'&&selectedConsultation" :title="consultationTitle(selectedConsultation)" :subtitle="userName(selectedConsultation.studentId)+' · '+userName(selectedConsultation.doctorId||selectedConsultation.closureReviewerId)" @close="navigate('consultations')"><div class="dossier-note"><ConsultationClosure v-if="selectedConsultation.studentEndedAt" :visit="selectedConsultation"/><span v-if="selectedConsultation.isSimulated" class="simulation-pill">预置记录</span><div v-for="(m,i) in selectedConsultation.messages" :key="i" class="dossier-message"><strong>{{m.sender}}<small>{{m.at}}</small></strong><AiReplyText v-if="m.sender==='AI助手'" :text="m.content"/><p v-else>{{m.content}}</p></div><p v-if="selectedConsultation.isSimulated" class="front-note">预置问诊不代表本人健康情况。</p><template v-if="!selectedConsultation.studentEndedAt"><h3>归档摘要</h3><p>{{selectedConsultation.summary||'本次问诊尚未归档。'}}</p></template></div><template #actions><button class="btn" @click="navigate('consultations')">关闭详情</button><button class="btn btn-primary" @click="navigate('records',{student:selectedConsultation.studentId})">查看学生完整档案</button></template></RecordDrawer>
 <RecordDrawer v-if="currentPage==='appointments'&&selectedAppointment" title="体检预约详情" :subtitle="userName(selectedAppointment.studentId)" @close="navigate('appointments',{schedule:routeQuery.schedule})"><CheckupGuide :appointment="selectedAppointment"/><template #actions><button class="btn btn-primary" @click="navigate('records',{student:selectedAppointment.studentId})">查看学生完整档案</button></template></RecordDrawer>
 <RecordDrawer v-if="currentPage==='assessments'&&selectedAssessment" title="健康评估详情" :subtitle="userName(selectedAssessment.studentId)" @close="navigate('assessments')"><AssessmentDetail :assessment="selectedAssessment"/><template #actions><button class="btn" @click="navigate('surveys',{submission:selectedAssessment.submissionId})">查看原始问卷</button><button class="btn btn-primary" @click="navigate('records',{student:selectedAssessment.studentId})">查看学生完整档案</button></template></RecordDrawer>
</template>
<style scoped>
.audit-table { min-width:760px; table-layout:fixed }
.audit-table th:first-child { width:19% }
.audit-table th:nth-child(2) { width:15% }
.audit-table th:nth-child(3) { width:19% }
.audit-table th:last-child { width:12% }
.audit-table td { overflow-wrap:anywhere; white-space:normal }
.audit-table td:nth-child(4) { color:#2a4668; line-height:1.75 }
</style>
