<script setup>
// 【前端】【体检登记】展示各检查项目的所见与测量结果，区分有记录和未填写的项目。
import {computed} from 'vue'
const props = defineProps({values:{type:Object,required:true},compact:Boolean})
const basic = computed(() => [
  ['height','身高','cm'],['weight','体重','kg'],['systolic','收缩压','mmHg'],['diastolic','舒张压','mmHg']
].filter(([key]) => props.values[key] != null))
const groups = computed(() => {
  const sections = new Map()
  for (const item of props.values.findings || []) {
    if (!sections.has(item.group)) sections.set(item.group, [])
    sections.get(item.group).push(item)
  }
  return sections
})
</script>

<template>
  <div class="exam-findings" :class="{compact}">
    <div v-if="basic.length" class="metric-grid">
      <div v-for="[key,label,unit] in basic" :key="key" class="metric">
        <span>{{label}}</span> <strong>{{values[key]}}</strong> <small>{{unit}}</small>
      </div>
    </div>
    <section v-for="[group,items] in groups" :key="group">
      <strong>{{group}}</strong>
      <dl>
        <div v-for="item in items" :key="item.key">
          <dt>{{item.label}}</dt><dd>{{item.value}} {{item.unit}}</dd>
        </div>
      </dl>
    </section>
    <section v-if="values.contributors?.length" class="contributors">
      <strong>{{values.teamName}} · 分项登记</strong>
      <dl>
        <div v-for="m in values.contributors" :key="m.doctorId">
          <dt>{{m.name}}<br/><small>{{m.date}}</small></dt>
          <dd>{{m.labels.join('、')}}<br v-if="m.note"/>{{m.note}}</dd>
        </div>
      </dl>
    </section>
  </div>
</template>

<style scoped>
.exam-findings {font-size:13px;line-height:1.65;color:#344a65;overflow-wrap:anywhere}
.exam-findings section {margin-top:12px;padding:12px 14px;border-radius:8px;background:#f5f8fc}
.exam-findings dl {margin:5px 0 0}
.exam-findings dl div {display:grid;grid-template-columns:minmax(80px,25%) 1fr;gap:10px;padding:4px 0}
.exam-findings dt {color:#576d89}
.exam-findings dd {margin:0;white-space:pre-wrap}
.compact {margin:0 16px 12px}
.compact .metric-grid {display:flex;flex-wrap:wrap;gap:6px 16px}
.compact .metric {padding:0;border:0;background:transparent}
.compact .metric :is(strong,small,span) {color:inherit;font-size:inherit;display:inline;margin:0}
.compact section {margin-top:6px;padding:6px 0;background:none}
</style>
