<script setup>
import {computed} from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import {state,userName,role,navigate} from '../store'
// 检查入口 · 问卷操作体验与审核流程优化
const props=defineProps({submission:{type:Object,required:true}})
const assessment=computed(()=>state.assessments.find(a=>a.submissionId===props.submission.id))
const title=computed(()=>String(props.submission.surveySnapshot?.title||state.surveys.find(s=>s.id===props.submission.surveyId)?.title||'历史问卷').replace(/\s*[（(]模拟[)）]/g,''))
const comment=computed(()=>props.submission.isSimulated?'系统整理的问卷案例资料，未经过医生审核。':props.submission.comment||'等待指定医生核对。')
const cleanAnswer=value=>String(value||'').replace(/^课程模拟回答：\s*/,'').replace(/；不代表组员实际情况。$/,'')
const answer=q=>{const a=props.submission.answers?.[q.id];return Array.isArray(a)?a.map(cleanAnswer).join('、')||'未填写（选填）':a?cleanAnswer(a):'未填写'}
</script>
<template>
 <section class="panel submission-detail" aria-label="问卷回答详情">
  <div class="panel-head"><div><h2>{{title}}</h2><p>{{submission.id}} · V{{submission.version}} · {{submission.createdAt}}</p></div><StatusTag :value="submission.isSimulated&&submission.status==='模拟已归档'?'已归档':submission.status"/></div>
  <div v-if="submission.isSimulated" class="simulation-banner"><UiIcon name="info" :size="18"/><p><strong>系统预置问卷案例</strong>这份资料尚无医生审核记录，不代表学生真实健康情况。</p></div>
  <div class="panel-body"><div class="submission-meta"><span>{{submission.isSimulated?'记录来源：系统案例资料':'审核医生：'+userName(submission.reviewerId)}}</span><span v-if="submission.reviewedAt">{{submission.isSimulated?'归档时间':'审核时间'}}：{{submission.reviewedAt}}</span><span v-if="submission.surveySnapshot?.assessmentEnabled===false">服务反馈问卷 · 不生成健康评估</span></div>
   <div v-for="(q,i) in submission.questionSnapshot||[]" :key="q.id" class="answer-item"><div><span>{{String(i+1).padStart(2,'0')}}</span><h3>{{q.title}}</h3></div><p>{{answer(q)}}</p></div>
   <p v-if="!submission.questionSnapshot?.length" class="front-note">这条历史记录未保存题目快照，可查看保留的审核说明。</p>
   <div class="review-comment"><h3>{{submission.isSimulated?'案例说明':'审核说明'}}</h3><p>{{comment}}</p></div>
   <div v-if="assessment?.dimensions?.length" class="submission-dimensions"><div v-for="d in assessment.dimensions" :key="d.id"><span>{{d.label}}</span><strong>{{d.score??'—'}}<small>/100</small></strong><p>{{d.level}}</p></div></div>
   <button v-if="assessment&&role==='student'" class="btn btn-primary" @click="navigate('assessments',{assessment:assessment.id})">查看这次评估<UiIcon name="arrow" :size="16"/></button>
  </div>
 </section>
</template>
