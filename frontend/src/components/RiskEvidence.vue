<script setup>
// 【前端】【风险复核】展开复核依据，区分体检所见、测量变化和问卷维度。
import {navigate} from '../store'
defineProps({evidence:Object,student:Boolean})
const change=n=>n==null?'仅一次记录':n===0?'与上次相同':(n>0?'较上次 +':'较上次 ')+n
</script>

<template>
  <section class="review-info" :class="{attention:evidence.alerts.length}">
    <h3>{{evidence.alerts.length?'本次核对事项':'本次未触发专项提示'}}</h3>
    <ul v-if="evidence.alerts.length"><li v-for="item in evidence.alerts" :key="item">{{item}}</li></ul>
    <p>以下为生成任务时的资料，仅供健康管理参考。未命中规则也不能排除疾病。</p>
    <small v-for="gap in evidence.gaps" :key="gap">{{gap}}</small>
  </section>
  <section v-if="evidence.exam">
    <h3>体检指标变化</h3>
    <p>{{evidence.exam.title}} · {{evidence.exam.date}}</p>
    <p v-if="evidence.metrics.length">按实测日期比较同一指标。展开可查看历次读数，变化量不代表病情好转或加重。</p>
    <details class="review-metric" v-for="m in evidence.metrics" :key="m.label">
      <summary>{{m.label}} <strong>{{m.points[0].value}} {{m.points[0].unit}}</strong>
        <span>{{change(m.delta)}}</span><small>最近测量 {{m.points[0].date}}</small></summary>
      <div v-for="p in m.points" :key="p.appointmentId">
        <span>{{p.date}} · {{p.title}}</span><b>{{p.value}} {{p.unit}}</b>
      </div>
    </details>
    <details v-if="evidence.exam.findings.length" class="review-rule">
      <summary>本次分项结果 · {{evidence.exam.findings.length}} 项</summary>
      <p v-for="item in evidence.exam.findings" :key="item.key">{{item.label}}　{{item.value}} {{item.unit}}</p>
    </details>
    <button v-if="student" class="link-button" @click="navigate('records',{source:evidence.exam.id})">查看原体检报告 →</button>
  </section>
  <section v-if="evidence.survey">
    <h3>问卷与回答依据</h3>
    <p>{{evidence.survey.title}} V{{evidence.survey.version}} · {{evidence.survey.reviewedAt}} 审核</p>
    <p>{{evidence.survey.scoringRule}} · {{evidence.survey.score==null?'资料待补充':evidence.survey.score+' 分'}}</p>
    <details v-for="d in evidence.survey.dimensions" :key="d.id" class="review-rule">
      <summary>{{d.label}} · {{d.score??'—'}} 分</summary>
      <p v-for="q in d.evidence" :key="q.questionId">{{q.title}}　<strong>{{q.answer}}</strong>（{{q.score}} 分）</p>
    </details>
    <p v-for="q in evidence.survey.answers" :key="q.title">{{q.title}}　<strong>{{q.answer}}</strong>（第 {{q.position}} / {{q.optionCount}} 项）</p>
    <button v-if="student" class="link-button" @click="navigate('assessments',{assessment:evidence.survey.id})">查看问卷评估 →</button>
  </section>
  <section v-if="evidence.history"><h3>既往病史与用药 · 学生授权自述</h3><p>{{evidence.history}}</p></section>
</template>
