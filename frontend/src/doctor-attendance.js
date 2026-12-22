// 【前端】【医生签到】根据班次、日期和医生状态整理在岗信息与可用时间。
import {computed} from 'vue'
import {state,currentUser,openForm,checkInDoctor,updateDoctorAttendance} from './store'

// 【前端】功能模块 · 工作台、侧栏和手机端共用同一班次与签到表单。
export const currentShift=computed(()=>state.doctorAttendance?.current)
export const offDutyLabel=computed(()=>{
 const last=state.doctorAttendance?.history?.[0]
 if(!last?.checkedInAt.startsWith(state.serverDate))return '未签到'
 return last.status==='已签退'?'已签退':'时段已结束'
})
export const receivingOnline=computed(()=>Boolean(currentShift.value &&
 state.doctorPresence?.attendanceId===currentShift.value.id && state.doctorPresence.online))

const visitPhrases=[
 {label:'按时到诊',text:'请按已确认的预约时间到诊。'},
 {label:'前台报到',text:'到达后请先到前台报到。'},
 {label:'出示预约',text:'请出示“我的预约”中的预约编号。'},
 {label:'携带证件',text:'请携带学生证或校园卡。'},
 {label:'等候叫号',text:'请在候诊区等候叫号。'},
 {label:'携带报告',text:'复诊时请带上相关检查报告。'}
]
export function editAttendance(){
 const s=currentShift.value,own=state.schedules.find(s=>s.doctorId===currentUser.value.id&&s.date===state.serverDate&&s.end>(state.serverTime||'')&&s.status==='开放')
 const hour=Number((state.serverTime||'08:00').slice(0,2));const endTime=s?.expectedEndAt.slice(11,16)||(own?.end>(state.serverTime||'')?own.end:hour<17?'17:30':'23:59')
 openForm({
  title:s?'更新接诊安排':'医生签到',
  description:s?'学生可在“找医生”查看接诊安排。到时自动下线，也可提前签退。':'签到后自动开启在线接诊，学生可在“找医生”查看接诊时间和地点。',
  fields:[
   {key:'location',label:'接诊地点',required:true,wide:true,maxlength:240,placeholder:'请填写楼栋、楼层与诊室，便于学生寻找'},
   {key:'endTime',label:'预计接诊结束时间',type:'time',required:true,wide:true},
   {key:'note',label:'接诊说明',type:'textarea',wide:true,maxlength:300,rows:3,phrases:visitPhrases,
    placeholder:'可选用常用语或直接填写，请勿填写学生个人信息'}
  ],
  values:{location:s?.location||own?.checkinLocation||'',endTime,note:s?.note||''},
  submitText:s?'保存接诊安排':'确认签到',
  onSubmit:v=>s?updateDoctorAttendance(s,v):checkInDoctor(v)
 })
}
