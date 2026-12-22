<script setup>
// 【前端】【在线问诊】支持选择常用语，再由医生编辑本次问诊的实际内容。
import {computed, nextTick, ref, useId} from 'vue'
import UiIcon from './UiIcon.vue'

const props = defineProps({field: {type: Object, required: true}, disabled: Boolean, prefix:{type:String,default:''}})
const value = defineModel({type: String, default: ''})
const inputId = useId()
const input = ref(null)
const limit = computed(() => props.field.maxlength || 1000)
const reserved = computed(() => props.prefix ? props.prefix.length + 1 : 0)
const available = computed(() => limit.value - reserved.value)

// 按整行识别常用语。医生改写过的句子作为手写内容保留。
const options = computed(() => {
  const lines = value.value.split('\n')
  const separator = value.value && !value.value.endsWith('\n') ? '\n' : ''
  return props.field.phrases.map(({label, text}) => {
    const index = lines.indexOf(text)
    const selected = index !== -1
    const next = selected
      ? lines.filter((_, i) => i !== index).join('\n')
      : value.value + separator + text
    return {label, text, selected, next, tooLong: !selected && next.length > available.value}
  })
})
async function toggle(option) {
  value.value = option.next
  if (!option.selected) {
    await nextTick()
    if (input.value) input.value.scrollTop = input.value.scrollHeight
  }
}
</script>

<template>
  <div class="field phrase-field" :class="{wide: field.wide}">
    <div class="phrase-heading">
      <label :for="inputId">{{field.label}}<b v-if="field.required" class="required" aria-hidden="true"> *</b></label>
      <span>{{field.phraseHint || '常用语可多选，再点取消'}}</span>
      <span class="count">{{value.length + reserved}} / {{limit}}</span>
    </div>
    <div class="phrases" role="group" :aria-label="field.phraseLabel || field.label+'常用语'">
      <button v-for="option in options" :key="option.text" type="button"
        :aria-pressed="option.selected" :disabled="disabled || option.tooLong"
        :title="option.text" @click="toggle(option)">
        <UiIcon :name="option.selected ? 'check' : 'plus'" :size="14"/>
        {{option.label}}
      </button>
    </div>
    <div v-if="prefix" class="fact-preview" aria-label="归档时一并写入的问诊情况">{{prefix}}</div>
    <textarea :id="inputId" ref="input" v-model="value" :rows="field.rows || 3"
      :placeholder="field.placeholder" :maxlength="available" :required="field.required" :disabled="disabled"></textarea>
    <small v-if="value.length>available" role="alert" class="required">归档内容超出 {{value.length-available}} 字，请精简。</small>
    <small v-else-if="options.some(o => o.tooLong)" role="status">剩余字数不足，无法添加灰色的常用语。</small>
  </div>
</template>

<style scoped>
.phrase-field {min-width:0}
.fact-preview {white-space:pre-line;overflow-wrap:anywhere;background:#f3f7fc;color:#354d6b;border-radius:8px;padding:8px 12px}
.phrase-heading {display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.phrase-heading span {color:#657994;font-size:12px}
.count {margin-left:auto;font-variant-numeric:tabular-nums}
.phrases {display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:8px}
.phrases button {display:flex;align-items:center;justify-content:center;gap:4px;padding:6px 2px;
  min-height:36px;font-size:13px;color:#2755a4;background:#f5f8ff;border:1px solid #d6e4ff;border-radius:8px}
.phrases button[aria-pressed=true] {background:#e5efff;border-color:#6698f6;color:#174fc8;font-weight:600}
.phrases button:focus-visible {outline:2px solid #2460d4;outline-offset:2px}
.phrases button:disabled {background:#f6f7fa;border-color:#e9edf2;color:#8995a6;cursor:not-allowed}
@media (hover:hover) {
  .phrases button:enabled:hover {border-color:#6698f6;background:#eaf2ff}
}
@media (max-width:620px) {
  .phrases {grid-template-columns:repeat(3,minmax(0,1fr))}
  .phrases button {min-height:44px}
}
@media (max-width:350px) {
  .phrases {grid-template-columns:repeat(2,minmax(0,1fr))}
}
</style>
