<script setup>
import ExamFindings from './ExamFindings.vue'
import { ref,computed,watch } from 'vue'
import ReportConsultation from './ReportConsultation.vue'
import UiIcon from './UiIcon.vue'
import TableAction from './TableAction.vue'
import StatusTag from './StatusTag.vue'
import {state,role,userName,currentUser,routeQuery,navigate,replacePageQuery} from '../store'
defineEmits(['consultReport'])
const types=['全部记录','体检结果','健康问诊','问卷评估','问卷反馈','转诊建议']
const detail=ref(null)
const authorized=computed(()=>state.users.filter(x=>x.role==='学生'&&state.authorizedStudentIds.includes(x.id)))
const canRead=id=>role.value==='student'?id===currentUser.value.id:authorized.value.some(u=>u.id===id)
const source=computed(()=>routeQuery.value.source)
const linkedRecord=computed(()=>source.value&&state.records.find(r=>r.sourceId===source.value&&canRead(r.studentId)))
const studentId=computed(()=>{
 if(role.value==='student')return currentUser.value.id
 if(linkedRecord.value)return linkedRecord.value.studentId
 const requested=routeQuery.value.student
 return requested ? (canRead(requested)?requested:'') : authorized.value[0]?.id||''
})
const selectedType=computed(()=>!source.value&&types.includes(routeQuery.value.type)?routeQuery.value.type:types[0])
// 功能模块 · 体检结果录入与健康档案管理开发
const records=computed(()=>!studentId.value?[]:state.records.filter(x=>x.studentId===studentId.value&&
 (!source.value||x.sourceId===source.value)&&(selectedType.value===types[0]||x.type===selectedType.value)).sort((a,b)=>b.date.localeCompare(a.date)))
// 仅在进入关联记录时展开，刷新工作台时保留用户主动收起的状态。
watch([source,studentId,selectedType,()=>linkedRecord.value?.id],()=>{detail.value=linkedRecord.value||null},{immediate:true})
function filterRecords(type,student=studentId.value){
 replacePageQuery('records',{student:role.value==='student'?'':student,type:type===types[0]?'':type})
}
function hasConversation(r,id=r.sourceId){
 return state.consultations.some(c=>c.id===id&&c.studentId===r.studentId&&(role.value==='student'||c.doctorId===currentUser.value.id))
}
function hasAppointment(r,id=r.sourceId){
 return state.appointments.some(a=>a.id===id&&a.studentId===r.studentId)
}
const selectedUser=computed(()=>state.users.find(x=>x.id===studentId.value))
const isPresetRecord=record=>record?.operator?.includes('模拟')||record?.operator?.includes('测试账号')||record?.title?.includes('模拟')||record?.summary?.includes('模拟')||record?.title?.includes('测试数据')||record?.summary?.includes('测试数据')||record?.title?.startsWith('案例资料 · ')||record?.summary?.startsWith('系统整理的案例资料：')
const cleanCaseText=value=>String(value||'').replace(/^课程模拟回答：\s*/,'').replace(/；不代表组员实际情况。$/,'').replace(/^课程模拟情景：\s*/,'').replace(/^课程模拟 · AI候诊示例（预置内容）\s*/,'').replace(/^课程模拟交接示例（预置内容，非实时AI生成）\s*/,'').replace(/^课程模拟记录，非真实诊疗。\s*/,'系统整理的案例记录，不作为本人健康档案。 ').replace(/^模拟咨询与归档记录，供查看完整服务历程，不代表真实病历。/,'系统整理的问诊案例资料，不作为本人健康档案。').replace(/^课程测试数据：\s*/,'系统整理的案例资料：').replace(/^沟通主题：课程模拟 · /,'沟通主题：')
const recordTitle=record=>String(record?.title||'').replace(/^(?:课程模拟\s*·\s*|案例资料\s*·\s*|测试数据\s*·\s*)/,'').replace(/\s*[（(]模拟[)）]/g,'')
function recordSummary(record){if(!isPresetRecord(record))return record?.summary||'';if(record.type==='转诊建议')return'归档问诊关联的就诊建议流程参考；是否转诊及具体安排应由医生结合本人实际情况确认。';if(record.type==='问卷评估')return'系统整理的生活习惯评估案例，用于查看维度评分与建议；不代表本人真实健康评估。';return cleanCaseText(record.summary)}
const examReview=r=>r.type==='体检结果'&&state.riskReviews.find(item=>item.appointmentId===r.sourceId)
const recordOperator=record=>isPresetRecord(record)?'案例资料':record.operator
</script>
<template>
 <div v-if="routeQuery.source" class="service-setup"><UiIcon name="folder" :size="20"/><p><strong>{{linkedRecord?'正在查看关联健康记录':'未找到可查看的关联记录'}}</strong>{{linkedRecord?'来源编号：'+source:'记录可能已更新或不在授权范围内。'}}</p><button class="btn btn-small" @click="navigate('records',role==='student'?{}:{student:studentId})">查看全部记录</button></div><div class="two-column"><section class="panel"><div class="panel-head"><div><h2>{{role==='student'?'我的健康记录':'学生健康记录'}}</h2><p>按时间汇集体检、问诊与问卷评估，保留每一条记录的来源。</p></div><StatusTag value="已归档"/></div><div class="filters"><label v-if="role!=='student'" class="filter-field">选择学生<select  :value="studentId" @change="filterRecords(types[0],$event.target.value)"><option v-for="s in authorized" :key="s.id" :value="s.id">{{s.name}} · {{s.number}}</option></select></label><div class="record-filter"><button v-for="t in types" :key="t" class="pill-button" :class="{active:selectedType===t}" @click="filterRecords(t)">{{t}}</button></div></div><div v-if="records.length" class="timeline"><article v-for="r in records" :key="r.id" class="timeline-item"><div class="timeline-date">{{r.date}} <span style="margin-left:12px">{{r.type}}</span></div><div class="timeline-title"><h3>{{recordTitle(r)}}</h3><TableAction @click="detail=detail?.id===r.id?null:r" :icon="detail?.id===r.id?'down':'log'" :aria-expanded="detail?.id===r.id">{{detail?.id===r.id?'收起详情':'查看详情'}}</TableAction></div><p style="white-space:pre-line;overflow-wrap:anywhere">{{recordSummary(r)}}</p><small>记录人：{{recordOperator(r)}}　来源编号：{{r.sourceId}}</small><div v-if="detail?.id===r.id" class="section-gap"><button v-if="r.type==='健康问诊'&&hasConversation(r)" class="link-button" @click="navigate('consultations',{consultation:r.sourceId})">查看问诊记录</button>
 <button v-if="r.type==='问卷反馈'&&role==='student'&&state.submissions.some(s=>s.id===r.sourceId)" class="link-button" @click="navigate('surveys',{submission:r.sourceId})">查看我的回答</button>
 <button v-if="examReview(r)" class="link-button" @click="navigate('predictions',{review:examReview(r).id})">{{role==='doctor'?'查看风险复核':'查看病情预测'}} · {{examReview(r).status}}</button>
 <button v-if="r.type==='体检结果'&&hasAppointment(r)" class="link-button" @click="navigate(role==='doctor'?'results':'appointments',{appointment:r.sourceId})">查看关联体检安排</button><button v-if="r.type==='问卷评估'&&role==='student'&&state.assessments.some(a=>a.submissionId===r.sourceId)" class="link-button" @click="navigate('assessments',{assessment:state.assessments.find(a=>a.submissionId===r.sourceId).id})">查看关联问卷评估</button><ExamFindings v-if="r.values&&!r.values.referral" :values="r.values"/><div v-else-if="r.values?.referral" class="dossier-note"><span v-if="r.values.isSimulated" class="simulation-pill">案例资料</span><h3>{{r.values.hospital?.name}}</h3><p>{{r.values.hospital?.address}}</p><h3>后续就诊安排</h3><p>{{cleanCaseText(r.values.instructions)}}</p><TableAction v-if="r.values.sourceType==='consultation'?hasConversation(r,r.values.sourceId):hasAppointment(r,r.values.sourceId)" @click="navigate(r.values.sourceType==='consultation'?'consultations':role==='doctor'?'results':'appointments',r.values.sourceType==='consultation'?{consultation:r.values.sourceId}:{appointment:r.values.sourceId})" icon="arrow" tone="neutral">查看来源服务</TableAction></div><p v-else>记录属于 {{userName(r.studentId)}}，保留原始业务编号以便追溯。{{r.type==='问卷评估'?'评估结果仅作生活习惯参考，具体内容请到评级与风险提示页面查看。':r.type==='健康问诊'?'问诊结束后记录只读，修订应保留操作说明。':'问卷反馈仅记录回答和审核意见。'}}</p>
 <ReportConsultation v-if="role==='student'&&r.type==='体检结果'" :record="r" @consult="$emit('consultReport',r)"/>
 </div></article></div><div v-else class="empty-state"><UiIcon name="folder" :size="39"/><h3>暂无对应健康记录</h3><p>完成体检、问诊或问卷审核后，记录会汇集在这里。</p></div></section>
 <aside><section class="panel profile-card"><div class="avatar">{{role==='student'?state.profile.name.slice(0,1):selectedUser?.name.slice(0,1)}}</div><h2>{{role==='student'?state.profile.name:selectedUser?.name}}</h2><p>{{role==='student'?state.profile.studentNo:selectedUser?.number}}</p><div class="profile-info"><div class="info-line"><span>班级</span><strong>{{role==='student'?state.profile.className:selectedUser?.department}}</strong></div><div class="info-line"><span>档案记录</span><strong>{{records.length}} 条</strong></div><div class="info-line"><span>档案状态</span><StatusTag value="已归档"/></div></div></section><section class="panel section-gap"><div class="panel-head"><h2>档案使用说明</h2><UiIcon name="shield" :size="18" class="text-teal"/></div><div class="panel-body"><p class="front-note">{{role==='student'?'你可以查看本人的健康记录。体检与病历信息由有权限的医生录入。':'仅展示当前角色授权范围内的学生记录。记录的来源编号、录入人和时间均予以保留。'}}</p><p class="front-note" style="margin-top:14px">本页包含系统整理的案例资料，用于展示档案与服务流程；不代表本人的实际健康情况。</p></div></section></aside></div>
</template>
