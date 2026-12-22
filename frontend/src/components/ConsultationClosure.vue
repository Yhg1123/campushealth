<script setup>
// 【前端】【问诊复核】三端共享学生结束时间、医生复核意见，不将 AI 输出或学生操作写成病历。
import {userName} from '../store'
defineProps({visit:Object})
</script>
<template>
 <section class="closure-result" :class="{followup:visit.closureDecision==='建议复诊'}" aria-label="问诊复核结果" role="status">
  <strong>学生已结束问诊 · {{visit.closureDecision||'待医生复核'}}</strong>
  <small>{{visit.studentEndedAt}} 结束<span v-if="visit.closureReviewedAt"> · {{userName(visit.closureReviewerId)}} 医生于 {{visit.closureReviewedAt}} 复核</span></small>
  <p v-if="visit.closureNote">{{visit.closureNote}}</p>
  <p v-else-if="!visit.closureDecision">对话已保留，医生复核后会在这里反馈是否建议复诊。</p>
 </section>
</template>
<style scoped>
.closure-result{border:1px solid #d3e6f6;background:#f3f9ff;border-radius:12px;padding:13px 16px;margin:14px 0;color:#204e7a;text-align:left;font-size:14px;line-height:1.65;overflow-wrap:anywhere}
.closure-result.followup{border-color:#f1d5ad;background:#fffaed;color:#824012}
.closure-result small{display:block;font-size:12px;margin-top:3px}
.closure-result p{white-space:pre-wrap;margin:6px 0 0;color:inherit;font-size:14px}
</style>
