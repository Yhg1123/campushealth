// 【前端】【工作台】保存当前角色的界面状态，协调导航、接口写入和服务端数据刷新。
import {reactive,ref,computed,watch} from 'vue'
import {api,setCsrfToken} from './api.mjs'
import {formatWorkspaceCopy} from './preset-copy.mjs'

const dayText=()=>{const d=new Date();return [d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-')}
export const DEMO_DAY=dayText()
export const dateAfter=n=>{const d=new Date(DEMO_DAY+'T12:00:00');d.setDate(d.getDate()+n);return [d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-')}
export const demoDateLabel=new Intl.DateTimeFormat('zh-CN',{year:'numeric',month:'long',day:'numeric',weekday:'long'}).format(new Date())
const empty=()=>({profile:{id:'',name:'',studentNo:'',className:'',phone:'',gender:'未填写',birth:'',allergy:'',emergency:'',medicalHistory:'',currentConcern:''},users:[],hospitals:[],examTypes:[],schedules:[],appointments:[],consultations:[],healthFollowups:[],records:[],surveys:[],submissions:[],assessments:[],riskReviews:[],rules:[],banners:[],loginBanners:[],logs:[],authorizedStudentIds:[],referrals:[],doctorPresence:null,doctorAttendance:null,doctorAvailability:[]})
export const state=reactive(empty()),currentUser=ref(null),role=ref(''),authReady=ref(false),currentPage=ref('login'),routeQuery=ref({}),dataRevision=ref(0),aiStatus=reactive({configured:false,model:'',provider:'DeepSeek'})
export const storageStatus=reactive({error:'',lastSaved:'',blocked:false}),pendingRequests=ref(0)
export const roleNames={student:'高校学生',doctor:'医生',admin:'管理员'}
export const roleDisplay=reactive({student:'',doctor:'',admin:''})
// 【前端】功能模块 · 学生端、医生端与管理员端工作台开发
export const menus={
 student:[['overview','健康首页','grid'],['doctors','找医生','hospital'],['appointments','体检预约','calendar'],['consultations','健康问诊','chat'],['records','健康档案','folder'],['surveys','健康问卷','clipboard'],['assessments','评级与风险提示','chart'],['predictions','病情预测','shield'],['profile','个人资料','user']],
 doctor:[['overview','医生工作台','grid'],['attendance','签到与签退','clock'],['consultations','问诊处理','chat'],['review','问卷审核','clipboard'],['predictions','风险复核','shield'],['appointments','体检预约','calendar'],['results','体检结果录入','pulse'],['records','授权健康档案','folder']],
 admin:[['overview','管理概览','grid'],['users','人员与账号','users'],['doctors','医生管理','hospital'],['hospitals','校医院科室','hospital'],['types','体检类型','pulse'],['schedules','体检排班','calendar'],['appointments','预约管理','calendar'],['consultations','问诊管理','chat'],['records','健康档案','folder'],['surveys','问卷管理','clipboard'],['rules','评估规则','settings'],['assessments','评级与风险记录','chart'],['predictions','病情预测管理','shield'],['banners','活动与海报','image'],['audit','操作日志','log']]
}
export const toast=ref('');let timer,epoch=0,refreshing
export function notify(text){toast.value=text;clearTimeout(timer);timer=setTimeout(()=>toast.value='',4200)}
// “我的”供学生与医生的手机导航使用，独立直达链接也能在刷新和横屏时恢复。
// 【前端】【页面导航】按当前角色检查目标页面，保持浏览器地址与菜单一致。
function canOpenPage(page){
 return (page==='account'&&['student','doctor'].includes(role.value))||menus[role.value]?.some(item=>item[0]===page)
}
export function navigate(page='overview',query={}){if(!canOpenPage(page)){page='overview';query={}}const params=new URLSearchParams(Object.entries(query).filter(([,v])=>v!=null&&v!==''));routeQuery.value=Object.fromEntries(params);location.hash=`/${role.value}/${page}${params.size?'?'+params:''}`;currentPage.value=page;window.scrollTo(0,0)}
// 筛选和选择时段只更新本页地址，浏览器返回时不逐个撤销筛选。
export function replacePageQuery(page,query){
 if(currentPage.value!==page||!role.value)return
 const params=new URLSearchParams(Object.entries(query).filter(([,v])=>v!=null&&v!==''))
 const hash=`#/${role.value}/${page}${params.size?'?'+params:''}`
 if(location.hash===hash)return
 history.replaceState(history.state,'',hash)
 routeQuery.value=Object.fromEntries(params)
}
export function syncRoute(){if(!role.value){currentPage.value='login';return}const[path,query='']=location.hash.replace(/^#\/?/,'').split('?');const[r,p]=path.split('/');const parsed=Object.fromEntries(new URLSearchParams(query));if(JSON.stringify(parsed)!==JSON.stringify(routeQuery.value))routeQuery.value=parsed;if(r!==role.value||!canOpenPage(p)){navigate();return}currentPage.value=p}
window.addEventListener('hashchange',syncRoute)
// 【前端】【工作台】合并服务端响应并刷新可见资料，登录和写入后共用这里的读取逻辑。
function merge(data){
 formatWorkspaceCopy(data)
 for(const[key,value]of Object.entries(data)){if(key==='currentUser'){currentUser.value=value;role.value=value.role;roleDisplay[value.role]=value.name;continue}if(Array.isArray(value)&&value.every(x=>x&&typeof x==='object'&&x.id!==undefined)){const prior=new Map((state[key]||[]).map(x=>[x.id,x]));state[key]=value.map(item=>{const existing=prior.get(item.id);return existing?Object.assign(existing,item):item})}else if(key==='profile')Object.assign(state.profile,value);else state[key]=value}storageStatus.error='';storageStatus.lastSaved=new Date().toLocaleTimeString('zh-CN',{hour12:false});syncRoute()}
// 【前端】 【工作台】读取 /api/workspace，在会话未切换时合并最新数据。
export async function refreshWorkspace(){if(refreshing)return refreshing;const generation=epoch;refreshing=(async()=>{try{const data=await api('/workspace');if(generation===epoch&&role.value)merge(data);return data}catch(error){if(error.status!==401)storageStatus.error=error.message;throw error}finally{refreshing=null}})();return refreshing}
// 【前端】【账号权限】登录、注册、退出及页面刷新后的身份恢复。
// 【前端】 【登录】登录后读取本角色的工作台数据与 AI 服务状态。
export async function loginAccount(username,password){epoch++;const result=await api('/auth/login',{method:'POST',body:{username,password}});setCsrfToken(result.csrfToken);merge(await api('/workspace'));Object.assign(aiStatus,await api('/ai/status'));dataRevision.value++;navigate();return result.user}
// 【前端】 【注册】学生注册后加载当前用户的工作台。
export async function registerAccount(values){epoch++;const result=await api('/auth/register',{method:'POST',body:values});setCsrfToken(result.csrfToken);merge(await api('/workspace'));Object.assign(aiStatus,await api('/ai/status'));dataRevision.value++;navigate();return result.user}
function clearSession(){epoch++;setCsrfToken('');currentUser.value=null;role.value='';Object.assign(state,empty());currentPage.value='login';routeQuery.value={};location.hash='/login';modal.open=false;dataRevision.value++}
window.addEventListener('campus-auth-expired',()=>{if(role.value){clearSession();notify('登录已过期，请重新登录。')}})
// 【前端】 【退出登录】退出时请求服务器注销当前会话，再清空页面状态。
export async function logout(){try{await api('/auth/logout',{method:'POST'});clearSession()}catch(error){notify(error.message)}}
// 【前端】 【账号权限】页面刷新后向服务器确认身份和可见数据。
export async function bootstrap(){try{const result=await api('/auth/me');setCsrfToken(result.csrfToken);merge(await api('/workspace'));Object.assign(aiStatus,await api('/ai/status'));dataRevision.value++}catch(error){if(error.status!==401)storageStatus.error=error.message}finally{authReady.value=true}}
export function setRole(){notify('请退出当前账号，再登录其他身份。')}
export async function retryPersistence(){try{await(role.value?refreshWorkspace():bootstrap());notify('已重新连接服务器。')}catch(error){notify(error.message)}}
export const modal=reactive({open:false,title:'',description:'',fields:[],values:{},error:'',submitText:'保存',onSubmit:null,busy:false})
export const visibleModalFields=computed(()=>modal.fields.filter(f=>!f.visible||f.visible(modal.values)))
export function openForm({title,description='',fields=[],values={},submitText='保存',onSubmit}){toast.value='';Object.assign(modal,{open:true,title,description,fields,values:{...values},error:'',submitText,onSubmit})}
export function closeModal(){if(!modal.busy)modal.open=false}
export async function submitModal(){if(modal.busy)return;for(const f of visibleModalFields.value){const value=modal.values[f.key];if((typeof f.required==='function'?f.required(modal.values):f.required)&&!String(value??'').trim()){modal.error=`请填写${f.label}`;return}if(f.type==='number'&&value!==''&&value!=null&&(!Number.isFinite(Number(value))||(f.min!=null&&Number(value)<Number(f.min))||(f.max!=null&&Number(value)>Number(f.max)))){modal.error=`${f.label}超出允许范围`;return}}
 modal.busy=true;try{const result=await modal.onSubmit?.(modal.values);if(result!==false)modal.open=false}catch(error){modal.error=error.message;if(error.status===409)await refreshWorkspace().catch(()=>{})}finally{modal.busy=false}}
export function confirmAction(title,description,action,submitText='确认'){openForm({title,description,submitText,onSubmit:action})}
export const userName=id=>state.users.find(x=>x.id===id)?.name||'未分配'
export const hospitalName=id=>state.hospitals.find(x=>x.id===id)?.name||'医院未分配'
export const typeName=id=>state.examTypes.find(x=>x.id===id)?.name||'体检项目'
export const scheduleFor=id=>state.schedules.find(x=>x.id===id)
export const uniqueId=prefix=>prefix+crypto.randomUUID().replaceAll('-','').slice(0,20)
export const nowText=()=>`${dayText()} ${new Date().toLocaleTimeString('zh-CN',{hour12:false}).slice(0,5)}`
export function log(){}
// 【前端】【接口请求】统一处理业务写入后的成功提示和工作台重读。
export async function mutation(path,body,method='POST'){
 const generation=epoch
 pendingRequests.value++
 try{
  const result=await api(path,{method,body})
  // 写入前已发出的轮询可能仍包含旧班次，等它完成后再读取本次提交的结果。
  if(refreshing)await refreshing.catch(()=>{})
  if(generation===epoch)await refreshWorkspace()
  return result
 }finally{pendingRequests.value--}
}
// 【前端】【体检预约】创建预约、取消和改期，学生选时段的入口见 AppointmentBooking。
export async function bookSchedule(id){const result=await mutation('/appointments',{scheduleId:id});notify('预约已提交，等待负责医生或管理员确认。');return state.appointments.find(a=>a.id===result.id)}
// 【前端】【取消预约】按预约编号提交取消原因和版本，服务端校验状态并释放名额。
export async function cancelAppointment(ap,reason){await mutation(`/appointments/${ap.id}/cancel`,{reason,version:ap.version});notify('预约已取消，名额已释放。')}
export async function rescheduleAppointment(ap,slot){
 const result=await mutation('/appointments/'+ap.id+'/reschedule',{version:ap.version,scheduleId:slot.id,scheduleVersion:slot.version})
 notify('改期成功，请等待新预约确认。')
 return result
}
export async function appointmentAction(ap,action,reason){
 const messages={reject:'已拒绝预约，名额已释放。',arrive:'已核验到场，可以录入体检结果。','check-in':'报到成功，请等候现场医生核验。'}
 await mutation('/appointments/'+ap.id+'/'+action,{version:ap.version,reason})
 if(messages[action])notify(messages[action])
}
export async function confirmAppointmentApi(ap){await mutation(`/appointments/${ap.id}/confirm`,{version:ap.version});notify('预约已确认。')}
// 【前端】【在线问诊】发起、接诊、发送、结束与撤回会话。
// 【前端】 【健康问诊】携带主题、问题和可选的体检报告发起问诊。
export async function createConsultation(values){const result=await mutation('/consultations',values);notify('问诊已提交。');return state.consultations.find(c=>c.id===result.id)}
// 【前端】 【问诊处理】接诊、发送消息和结束归档都使用同一个问诊编号。
export async function acceptConsultation(c){await mutation(`/consultations/${c.id}/accept`);notify('接诊成功。')}
export async function sendMessage(c,content){await mutation(`/consultations/${c.id}/messages`,{content})}
export async function endConsultation(c,summary){await mutation(`/consultations/${c.id}/close`,{summary});notify('问诊已结束，病历已归档。')}
// 【前端】【问诊复核】学生确认结束时携带所见版本，医生独立提交复诊意见。
export async function closeAsStudent(c){
 await mutation('/consultations/'+c.id+'/student-close',{version:c.version})
 notify('问诊已结束，等待医生复核。')
}
// 【前端】 【问诊复核】将医生选择的复诊结论同步到原问诊。
export async function reviewClosedVisit(c,values){
 await mutation('/consultations/'+c.id+'/closure-review',values)
 notify('复核已完成，学生可以查看你的意见。')
}
export async function withdrawConsultation(c){await mutation(`/consultations/${c.id}/withdraw`);notify('问诊已撤销。')}
// 【前端】【健康问卷】学生提交回答，医生对指定答卷给出审核意见。
// 【前端】 【健康问卷】学生提交该版本的答案，审核由 reviewSubmissionApi 发起。
export async function submitSurveyApi(s,answers){await mutation(`/surveys/${s.id}/submissions`,{version:s.version,answers});notify('问卷已保存，等待审核。')}
export async function reviewSubmissionApi(s,approve,comment){await mutation(`/submissions/${s.id}/review`,{approve,comment});notify(approve?'审核通过，评估与档案已生成。':'问卷已退回。')}
// 【前端】【体检登记】提交正式结果，分项草稿由 ExamEntry 单独保存。
// 【前端】 【体检登记】使用预约编号提交最终报告。
export async function saveExamResult(ap,values){await mutation(`/appointments/${ap.id}/result`,{...values,version:ap.version});notify('体检结果与健康档案已保存。')}
// 【前端】【院外转诊】选择机构并将转诊意见附到原问诊。
export async function createReferral(values){await mutation('/referrals',values);notify('转诊建议已保存到学生档案。')}
// 【前端】 【院外转诊】根据已归档会话选择院外机构，收集转诊原因与后续安排。
export function referralForm(sourceId){
 const options=state.hospitals.filter(h=>h.enabled&&h.kind==='external').map(h=>({value:h.id,label:h.name}))
 if(!options.length)return notify('暂无可用的院外机构，请联系管理员。')
 openForm({title:'院外转诊建议',description:'请依据已归档的问诊病历填写。建议将保存到学生健康档案，供学生自行联系院外机构。',values:{hospitalId:''},
  fields:[
   {key:'hospitalId',label:'建议就诊机构',type:'select',required:true,wide:true,options},
   {key:'reason',label:'转诊依据与原因',type:'textarea',required:true,wide:true,maxlength:1500},
   {key:'instructions',label:'后续就诊安排与准备',type:'textarea',required:true,wide:true,maxlength:1500}
  ],submitText:'保存转诊建议',onSubmit:v=>createReferral({...v,sourceType:'consultation',sourceId})})
}
// 【前端】【个人资料】单独保存性别，随后提供完整资料和个人跟进的保存入口。
export async function saveProfileGenderApi(gender){
 const generation=epoch
 pendingRequests.value++
 try{
  const saved=await api('/profile/gender',{method:'PUT',body:{gender}})
  // 先等选择前发出的工作区请求结束，避免旧资料覆盖刚保存的性别。
  if(refreshing)await refreshing.catch(()=>{})
  if(generation===epoch)state.profile.gender=saved.gender
 }finally{pendingRequests.value--}
}
export async function saveProfileApi(values){await mutation('/profile',values,'PUT');notify('个人资料已保存。')}
// 【前端】 【健康跟进】提交学生本人记录的变化趋势与说明。
export async function saveHealthFollowup(trend,note){await mutation('/health-followups',{trend,note});notify('健康变化记录已保存。')}
// 【前端】【医生签到】更新当前班次，联动医生在岗状态和接诊安排。
// 【前端】 【签到与签退】创建班次、修改接诊安排和签退后重新读取工作台状态。
export async function checkInDoctor(values){await mutation('/doctor-attendance/check-in',values);notify('签到成功，已开启在线接诊。')}
export async function updateDoctorAttendance(shift,values){await mutation('/doctor-attendance/'+shift.id,{...values,version:shift.version},'PUT');notify('接诊安排已更新。')}
export async function checkOutDoctor(shift){await mutation('/doctor-attendance/'+shift.id+'/check-out',{version:shift.version});notify('已签退，在线接诊已关闭。')}
// 【前端】【体检排班】排班和其他后台资源共用 saveEntity，由 kind 决定写入地址。
// 【前端】【医生管理】保存医生时 kind 为 users，AdminPages.editEntity 将 doctors 转为 users，实际地址为 /api/admin/users。
export async function saveEntity(kind,row,values){const result=await mutation(`/admin/${kind}${row?'/'+row.id:''}`,{...values,...(row?{version:values.version??row.version}:{})},row?'PUT':'POST');notify('资料已保存。');return result}
export async function toggleEntity(kind,row){await mutation(`/admin/${kind}/${row.id}/status`,{enabled:!row.enabled,version:row.version});notify('状态已更新。')}
// 【前端】【健康问卷】管理员保存草稿、发布新版本或停止收集。
export async function saveSurveyApi(values){const result=await mutation('/surveys',values);notify('问卷草稿已保存。');return result}
export async function publishSurveyApi(s){await mutation(`/surveys/${s.id}/publish`);notify('问卷已发布，历史版本已保留。')}
export async function closeSurveyApi(s){await mutation(`/surveys/${s.id}/close`);notify('问卷已关闭。')}
// 【前端】【智能候诊】生成医生交接草稿或请求解读指定评估。
// 【前端】【健康食谱】提交本次偏好，不更新工作台或健康档案。
export async function generateMealPlan(body){return api('/ai/recipes',{method:'POST',body,timeout:60000})}
export async function generateAiDraft(c){return api(`/ai/consultations/${c.id}/draft`,{method:'POST',timeout:60000})}
export async function explainAssessment(a){return api(`/ai/assessments/${a.id}/explanation`,{method:'POST',timeout:60000})}
// 【前端】 【修改密码】密码变更后原登录状态失效。
export async function changePassword(values){await api('/auth/password',{method:'POST',body:values});clearSession();notify('密码已修改，请重新登录。')}
// 【前端】 【重置密码】管理员设置指定用户的初始密码，区别于本人修改密码。
export async function resetUserPassword(user,password){await mutation(`/admin/users/${user.id}/password`,{password});notify('密码已重置，该账号下次登录需要修改密码。')}
// 【前端】 【数据与备份】请求管理员业务导出接口，下载 JSON。
export async function exportDemoBackup(){try{const response=await api('/admin/export');const url=URL.createObjectURL(new Blob([JSON.stringify(response,null,2)],{type:'application/json;charset=utf-8'}));const a=document.createElement('a');a.href=url;a.download=`校园健康_业务数据_${dayText()}.json`;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);notify('业务数据已导出。')}catch(error){notify(error.message)}}
window.addEventListener('focus',()=>{if(role.value&&!modal.open&&!pendingRequests.value)refreshWorkspace().catch(()=>{})})
setInterval(()=>{if(role.value&&document.visibilityState==='visible'&&!modal.open&&!pendingRequests.value)refreshWorkspace().catch(()=>{})},8000)

// 【前端】【医生签到】通过心跳更新在线接诊状态，在班次结束时刷新工作台。
let presenceRequest
const dutyId=()=>state.doctorAttendance?.current?.id
// 【前端】 【医生签到】在当前班次内更新医生的在线接诊状态。
export async function heartbeatDoctor(available){
 const attendanceId=dutyId(),generation=epoch
 if(role.value!=='doctor'||currentUser.value?.mustChangePassword||!attendanceId)return
 const stillCurrent=()=>generation===epoch&&attendanceId===dutyId()
 if(presenceRequest){
  if(available===undefined)return presenceRequest
  await presenceRequest.catch(()=>{})
  if(!stillCurrent())return
 }
 const request=(async()=>{
  try{
   const body=available===undefined?{}:{available,attendanceId}
   const result=await api('/ai/doctor-presence',{method:'PUT',body})
   if(refreshing)await refreshing.catch(()=>{})
   if(!stillCurrent())return
   if(result.attendanceId!==attendanceId)await refreshWorkspace()
   else state.doctorPresence=result
   return result
  }catch(error){
   if(error.status===409&&stillCurrent())await refreshWorkspace().catch(()=>{})
   throw error
  }
 })()
 presenceRequest=request
 try{return await request}finally{if(presenceRequest===request)presenceRequest=undefined}
}
export async function configureAssistant(c,enabled){return mutation('/ai/consultations/'+c.id+'/assistant',{enabled},'PUT')}
export async function retryAssistant(c){return mutation('/ai/consultations/'+c.id+'/assistant/retry',{})}
watch(dutyId,id=>{if(id&&document.visibilityState==='visible')heartbeatDoctor().catch(()=>{})})
// 依据服务端时钟在结束时重读班次，不等待下一轮定时刷新。
watch(()=>state.doctorAttendance?.current?.expectedEndAt,(end,_,onCleanup)=>{
 if(!end)return
 const remaining=Date.parse(end.replace(' ','T')+':00+08:00')-Date.parse(state.serverDate+'T'+state.serverTime+'+08:00')
 if(!Number.isFinite(remaining))return
 const timer=setTimeout(()=>refreshWorkspace().catch(()=>{}),Math.max(0,remaining)+100)
 onCleanup(()=>clearTimeout(timer))
})
setInterval(()=>{if(document.visibilityState==='visible')heartbeatDoctor().catch(()=>{})},25000)
document.addEventListener('visibilitychange',()=>{if(document.visibilityState==='visible')heartbeatDoctor().catch(()=>{})})
