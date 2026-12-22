<script setup>
// 【前端】【健康问卷】汇总问卷回收情况并查看提交记录。
import {computed,ref,watch} from 'vue'
import {state,userName,routeQuery} from '../store'
import StatusTag from './StatusTag.vue'
import SurveySubmissionDetail from './SurveySubmissionDetail.vue'
const props=defineProps({surveyId:String})
defineEmits(['close'])
const selectedId=ref(routeQuery.value.submission||''),kind=ref('all'),search=ref('')
const survey=computed(()=>state.surveys.find(s=>s.id===props.surveyId))
const submissions=computed(()=>state.submissions.filter(s=>s.surveyId===props.surveyId&&(kind.value==='all'||(kind.value==='simulated'?s.isSimulated:!s.isSimulated))&&(!search.value||[s.id,userName(s.studentId)].join(' ').includes(search.value))))
const selected=computed(()=>submissions.value.find(s=>s.id===selectedId.value)||submissions.value[0])
watch(()=>props.surveyId,()=>{selectedId.value=routeQuery.value.submission||'';kind.value='all';search.value=''})
</script>
<template>
 <section class="panel survey-responses" aria-label="问卷提交明细"><div class="panel-head"><div><h2>{{survey?.title}} · 回答明细</h2><p>可按提交来源筛选回答。</p></div><button class="btn btn-small" @click="$emit('close')">收起回答</button></div><div class="filters"><label class="filter-field grow">搜索提交或学生<input v-model="search" placeholder="输入姓名或提交编号"/></label><label class="filter-field">记录来源<select v-model="kind" aria-label="记录来源"><option value="all">全部记录</option><option value="real">本人真实填写</option><option value="simulated">预置记录</option></select></label></div><div class="responses-layout"><div class="responses-list"><button v-for="s in submissions" :key="s.id" :class="{selected:selected?.id===s.id}" @click="selectedId=s.id"><strong>{{userName(s.studentId)}}<span v-if="s.isSimulated" class="simulation-pill">预置记录</span></strong><span>{{s.createdAt}}</span><StatusTag :value="s.isSimulated&&s.status==='模拟已归档'?'已归档':s.status"/></button><p v-if="!submissions.length" class="empty-state">暂无符合条件的回答。</p></div><SurveySubmissionDetail v-if="selected" :submission="selected"/></div></section>
</template>
