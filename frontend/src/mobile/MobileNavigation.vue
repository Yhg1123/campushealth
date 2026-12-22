<script setup>
// 【前端】【页面导航】根据角色展示手机底部导航，保留当前入口选中状态。
import UiIcon from '../components/UiIcon.vue'

import {tabs} from './health.mjs'

defineProps({page:String, role:String})
defineEmits(['select'])
</script>

<template>
  <nav class="student-mobile-nav" :aria-label="role==='student'?'学生手机导航':'医生手机导航'">
    <a v-for="[target,label,icon,related] in tabs[role]" :key="target" :href="'#/'+role+'/'+target"
      :aria-current="page===target?'page':related?.includes(page)?'location':undefined"
      @click.exact.prevent="$emit('select',target)">
      <span class="student-mobile-nav-icon"><UiIcon :name="icon" :size="22"/></span>
      <span>{{label}}</span>
    </a>
  </nav>
</template>
