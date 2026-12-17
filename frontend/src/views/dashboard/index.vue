<template>
  <component :is="view" />
</template>

<script setup>
import { computed } from 'vue'
import AdminDashboard from './admin.vue'
import StudentDashboard from './student.vue'
import DoctorDashboard from './doctor.vue'
import { getUser } from '@/utils/auth'

const role = getUser()?.role
const view = computed(() => {
  if (role === 'STUDENT') return StudentDashboard
  if (role === 'DOCTOR') return DoctorDashboard
  return AdminDashboard
})
</script>
