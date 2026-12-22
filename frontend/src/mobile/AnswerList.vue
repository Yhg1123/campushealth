<script setup>
// 【前端】【健康问卷】手机端按列表展示问卷回答与提交记录。
import {state,userName,navigate} from '../store'
import UiIcon from '../components/UiIcon.vue'
import StatusTag from '../components/StatusTag.vue'
defineProps({items:Array,doctor:Boolean})
defineEmits(['open'])
const assessment=s=>state.assessments.find(a=>a.submissionId===s.id&&a.studentId===s.studentId)
</script>

<template>
 <div class="answer-list">
  <article v-for="s in items" :key="s.id">
   <button @click="$emit('open',s)">
    <span><b v-if="doctor">{{userName(s.studentId)}} · </b>{{s.surveySnapshot?.title||state.surveys.find(q=>q.id===s.surveyId)?.title||'历史问卷'}}</span>
    <StatusTag :value="s.status"/>
    <small>{{s.createdAt}} · 第 {{s.version}} 版{{s.isSimulated?' · 预置记录':''}}</small>
    <strong>{{doctor&&s.status==='待审核'?'审核答案':'查看回答'}}<UiIcon name="chevron" :size="14"/></strong>
   </button>
   <p v-if="s.comment&&!s.isSimulated">审核意见　{{s.comment}}</p>
   <button v-if="!doctor&&assessment(s)" class="answer-risk" @click="navigate('assessments',{assessment:assessment(s).id})">查看本次健康评级与风险提示<UiIcon name="arrow" :size="15"/></button>
  </article>
  <p v-if="!items.length" class="empty-state">{{doctor?'暂无符合条件的问卷':'你还没有提交过问卷'}}</p>
 </div>
</template>

<style scoped>
article {padding:14px 15px;border-bottom:1px solid #e8eef8}
article>button {width:100%;display:grid;grid-template-columns:minmax(0,1fr) auto;text-align:left;align-items:center;justify-items:start;gap:9px;font-size:14px;line-height:1.55;color:#1e385a;overflow-wrap:anywhere}
article>button>span:first-child {font-weight:600}
small,p {font-size:12px;color:#5b718c;overflow-wrap:anywhere}
article p {padding:10px;background:#f4f7fb;border-radius:10px;line-height:1.6;margin:9px 0 0}
strong,.answer-risk {display:flex;justify-content:flex-end;gap:4px;align-items:center;color:#245dc7;font-size:13px;font-weight:550}
.answer-risk {margin-top:4px;min-height:42px}
</style>
