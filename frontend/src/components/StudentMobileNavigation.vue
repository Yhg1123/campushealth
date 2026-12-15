<script setup>
import UiIcon from './UiIcon.vue'

defineProps({ page: String })
defineEmits(['select'])

const tabs = [
  { page: 'overview', label: '首页', icon: 'home', related: [] },
  { page: 'appointments', label: '体检', icon: 'calendar', related: [] },
  { page: 'consultations', label: '问诊', icon: 'chat', related: ['doctors'] },
  { page: 'records', label: '档案', icon: 'folder', related: ['surveys', 'assessments'] },
  { page: 'profile', label: '我的', icon: 'user', related: [] }
]
</script>

<template>
  <nav class="student-mobile-nav" aria-label="学生手机导航">
    <a v-for="tab in tabs" :key="tab.page" :href="`#/student/${tab.page}`"
      :aria-current="page === tab.page ? 'page' : tab.related.includes(page) ? 'location' : undefined"
      @click.exact.prevent="$emit('select', tab.page)">
      <span class="student-mobile-nav-icon"><UiIcon :name="tab.icon" :size="22"/></span>
      <span>{{ tab.label }}</span>
    </a>
  </nav>
</template>
