<script setup>
// 【前端】【使用帮助】展示当前角色可用的功能说明与操作步骤。
import { computed, nextTick, ref, useId } from 'vue'
import UiIcon from './UiIcon.vue'
import { roleNames } from '../store'
import { helpTopics } from '../service-help.mjs'

const props = defineProps({ role:String, page:String, mobile:Boolean })
defineEmits(['close'])
const topics = computed(() => helpTopics(props.role, props.page, props.mobile))
const expanded = ref(0)
const id = useId()

async function toggle(index, section) {
  expanded.value = expanded.value === index ? -1 : index
  await nextTick()
  if (expanded.value === index) section.scrollIntoView({block:'nearest'})
}
</script>

<template>
  <div class="help-topics">
    <section v-for="(topic,index) in topics" :key="topic.title">
      <h3>
        <button type="button" class="help-topic" :aria-expanded="expanded === index"
          :aria-controls="id + index" @click="toggle(index, $event.currentTarget.closest('section'))">
          <UiIcon :name="topic.icon" :size="18"/>
          <span>{{ topic.title }}</span>
          <UiIcon name="chevron" :size="16" class="indicator"/>
        </button>
      </h3>
      <ol :id="id + index" v-show="expanded === index">
        <li v-for="step in topic.steps" :key="step">{{ step }}</li>
      </ol>
    </section>
  </div>
  <div class="modal-actions help-actions">
    <span>{{ roleNames[role] }}使用指南</span>
    <button type="button" class="btn btn-primary" @click="$emit('close')">知道了</button>
  </div>
</template>

<style scoped>
:global(.modal:has(> .help-topics)) {display:flex;flex-direction:column;overflow:hidden}
.help-topics {min-height:0;overflow-y:auto;overscroll-behavior:contain}
section+section {border-top:1px solid #e5edf7}
h3 {margin:0}
.help-topic {display:flex;width:100%;align-items:center;gap:10px;padding:13px 10px;
  text-align:left;color:#263e60;font-size:15px;font-weight:600;line-height:1.6;border-radius:8px}
.help-topic span {flex:1}
.help-topic svg {color:#5e779a;flex:none}
.indicator {transform:rotate(90deg)}
.help-topic:hover {background:#f5f8fe}
.help-topic:focus-visible {outline:2px solid #3a70dc;outline-offset:-2px}
.help-topic[aria-expanded=true] {background:#edf4ff;color:#1956bd}
.help-topic[aria-expanded=true] svg {color:inherit}
.help-topic[aria-expanded=true] .indicator {transform:rotate(-90deg)}
ol {list-style:decimal;margin:12px 12px 16px;padding-left:24px;color:#415a7c;font-size:14px;line-height:1.75}
li+li {margin-top:7px}
li::marker {color:#2967d7;font-weight:600}
.help-actions.modal-actions {align-items:center;flex:none;margin-top:0;padding-top:14px}
.help-actions span {margin-right:auto;color:#64748b;font-size:13px}
.help-actions .btn {max-width:130px}
@media(max-width:760px) {
  .help-topic {padding:12px 5px;gap:7px;font-size:14px}
  ol {margin:10px 5px 14px;padding-left:22px}
}
</style>
