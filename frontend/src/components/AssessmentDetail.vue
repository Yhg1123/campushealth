<script setup>
// 【前端】【健康评估】展示单次评分依据、各维度结果与对应建议。
import {userName} from '../store'
import StatusTag from './StatusTag.vue'
defineProps({assessment:{type:Object,required:true}})
</script>
<template><div class="assessment-record-detail"><div class="dossier-result"><strong>{{assessment.score??'—'}}<small>/100</small></strong><div><h3>{{assessment.level}}</h3><p>{{assessment.date}} · {{assessment.rule}}</p></div><StatusTag :value="assessment.isSimulated?'预置记录':assessment.status"/></div><div v-if="assessment.isSimulated" class="simulation-banner"><p>系统预置评估记录，不代表学生真实健康情况。</p></div><div v-if="assessment.dimensions?.length" class="submission-dimensions"><div v-for="d in assessment.dimensions" :key="d.id"><span>{{d.label}}</span><strong>{{d.score??'—'}}<small>/100</small></strong><p>{{d.level}}</p></div></div><div class="dossier-note"><h3>评估依据</h3><p>{{assessment.explanation}}</p><p v-if="assessment.ruleSnapshot?.reminderRule">提示依据 · {{assessment.ruleSnapshot.reminderRule.name}} 第 {{assessment.ruleSnapshot.reminderRule.version}} 版</p>
<details v-if="assessment.ruleSnapshot?.evidence?.length"><summary>查看计分明细</summary><p v-for="q in assessment.ruleSnapshot.evidence" :key="q.questionId">{{assessment.questionSnapshot.find(item=>item.id===q.questionId)?.title}} · 选择第 {{q.position}} 项，共 {{q.optionCount}} 项</p></details>
<h3>生活习惯与健康提示</h3><p>{{assessment.risk||'暂无可用的风险提示'}}</p><small>依据问卷评估生成，仅供健康管理参考，不作为疾病诊断。</small><small>来源：{{assessment.isSimulated?'系统预置记录':'审核医生 '+userName(assessment.reviewerId)}}</small></div></div></template>
