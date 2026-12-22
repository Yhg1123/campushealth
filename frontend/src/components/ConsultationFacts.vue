<script setup>
// 【前端】【在线问诊】录入归档时由医生确认的问诊要点，供病历正文使用。
import { nextTick, useId } from 'vue'

const props = defineProps({field: {type: Object, required: true}, disabled: Boolean})
const facts = defineModel({type: Object, required: true})
const id = useId()

async function choose(group, choice) {
  const next = {...facts.value}
  if (next[group.key]?.choice === choice) delete next[group.key]
  else next[group.key] = {choice, detail:''}
  facts.value = next
  if (next[group.key] && choice === group.expand) {
    await nextTick()
    document.getElementById(id + group.key)?.focus()
  }
}
</script>

<template>
  <div class="consultation-facts wide">
    <div class="facts-heading">
      <strong>问诊情况</strong>
      <span>选填，仅记录已选项，再点可取消</span>
    </div>
    <div class="fact-grid">
      <div v-for="g in props.field.groups" :key="g.key" class="fact-row" :class="g.key">
        <span :id="id + g.key + '-label'">{{g.label}}</span>
        <div class="choices" role="group" :aria-labelledby="id + g.key + '-label'">
          <button v-for="choice in g.choices" :key="choice" type="button" :disabled="disabled"
            :aria-pressed="facts[g.key]?.choice === choice" @click="choose(g, choice)">{{choice}}</button>
        </div>
      </div>
    </div>
    <template v-for="g in props.field.groups" :key="g.key">
      <label v-if="g.expand && facts[g.key]?.choice === g.expand" class="field fact-detail">
        <span>{{g.detail}}<b class="required" aria-hidden="true"> *</b></span>
        <input :id="id + g.key" v-model="facts[g.key].detail" :placeholder="g.example"
          :disabled="disabled" :maxlength="g.limit" required pattern=".*\S.*" :title="'请填写' + g.detail"
          @keydown.enter.prevent />
      </label>
    </template>
  </div>
</template>

<style scoped>
.consultation-facts {grid-column:1/-1;min-width:0;color:#405673;font-size:13px;line-height:1.5}
.facts-heading {display:flex;align-items:center;flex-wrap:wrap;gap:4px 10px;margin-bottom:12px}
.facts-heading strong {font-size:15px;color:#223856}
.facts-heading span {font-size:12px;color:#62738c}
.fact-grid {display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px 16px}
.fact-row {display:grid;gap:6px;min-width:0}
.duration,.change {grid-column:1/-1;grid-template-columns:72px 1fr;align-items:center}
.choices {display:flex;gap:5px}
.choices button {flex:1 1 0;min-width:0;min-height:35px;padding:5px 1px;border-radius:7px;
  background:#fff;border:1px solid #d8e2ef;color:#415875;font-size:13px;line-height:1.4}
.choices button[aria-pressed=true] {background:#eaf2ff;color:#154fc9;border-color:#5285ef;font-weight:600}
.choices button:focus-visible {outline:2px solid #2964d7;outline-offset:2px}
.fact-detail {margin-top:12px}
@media (hover:hover) {
  .choices button:enabled:hover {border-color:#719bf0;background:#f1f6ff}
}
@media (max-width:680px) {
  .fact-grid {grid-template-columns:1fr;gap:10px}
  .fact-row {grid-template-columns:72px 1fr;align-items:center}
  .duration,.change {grid-template-columns:1fr}
  .duration .choices {display:grid;grid-template-columns:repeat(3,minmax(0,1fr))}
  .change .choices button:nth-child(2) {flex-grow:1.65}
  .choices button {min-height:42px}
  .modal .fact-detail input {font-size:16px}
}
</style>
