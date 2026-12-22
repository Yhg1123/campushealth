<script setup>
// 【前端】【健康问卷】按题型渲染答题控件，将学生选择写回当前答卷。
defineProps({ questions: Array, answers: Object })
</script>

<template>
  <div v-for="(q,i) in questions" :key="q.id" class="question">
    <div class="question-title">{{i+1}}. {{q.title}}<b v-if="q.required" class="required"> *</b><small>{{q.type}}</small></div>
    <textarea v-if="q.type==='文本'" v-model="answers[q.id]" :aria-label="q.title" :placeholder="q.required?'请输入你的想法':'请输入你的想法（选填）'" maxlength="500"></textarea>
    <label v-else v-for="o in q.options" :key="o" class="choice">
      <input v-model="answers[q.id]" :type="q.type==='多选'?'checkbox':'radio'" :name="q.id" :value="o"/>{{o}}
    </label>
  </div>
</template>
