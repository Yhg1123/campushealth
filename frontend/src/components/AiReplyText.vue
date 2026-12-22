<script setup>
// 【前端】【智能候诊】根据 ai-reply-layout 的分段结果展示正式回复。
import { computed } from 'vue'
import { layoutAiReply } from '../ai-reply-layout.mjs'

const props = defineProps({ text: String })
const parts = computed(() => layoutAiReply(props.text))
</script>

<template>
  <p class="ai-reply-text">
    <span v-for="(part, i) in parts" :key="i" class="ai-reply-part" :class="{ 'ai-reply-item': part.marker }">
      <span v-if="part.marker" class="ai-reply-marker">{{ part.marker }}</span><span>{{ part.text }}<slot v-if="i === parts.length - 1" /></span>
    </span>
  </p>
</template>

<style scoped>
.ai-reply-part { display: block; overflow-wrap: anywhere; }
.ai-reply-part + .ai-reply-part { margin-top: .6em; }
.ai-reply-item + .ai-reply-item { margin-top: .2em; }
.ai-reply-item { display: flex; align-items: baseline; }
.ai-reply-marker { flex: none; min-width: 1.8em; font-weight: 600; color: #5b56a0; }
</style>
