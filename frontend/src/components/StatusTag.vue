<template>
  <el-tag :type="meta.type" size="small" effect="light" round disable-transitions class="status-tag">
    {{ meta.text }}
  </el-tag>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  // appointment | consultation | answer | level | risk | enable
  kind: { type: String, default: 'appointment' },
  value: { type: [String, Number], default: '' }
})

const MAPS = {
  appointment: {
    0: { text: '待审核', type: 'warning' },
    1: { text: '已通过', type: 'success' },
    2: { text: '已拒绝', type: 'danger' },
    3: { text: '已完成', type: 'info' }
  },
  consultation: {
    0: { text: '待接诊', type: 'warning' },
    1: { text: '进行中', type: 'primary' },
    2: { text: '已完成', type: 'success' }
  },
  answer: {
    0: { text: '待审核', type: 'warning' },
    1: { text: '已审核', type: 'success' }
  },
  level: {
    A: { text: 'A 优秀', type: 'success' },
    B: { text: 'B 良好', type: 'primary' },
    C: { text: 'C 一般', type: 'warning' },
    D: { text: 'D 需关注', type: 'danger' }
  },
  risk: {
    高: { text: '高风险', type: 'danger' },
    高风险: { text: '高风险', type: 'danger' },
    中: { text: '中风险', type: 'warning' },
    中风险: { text: '中风险', type: 'warning' },
    低: { text: '低风险', type: 'success' },
    低风险: { text: '低风险', type: 'success' }
  },
  enable: {
    1: { text: '启用', type: 'success' },
    0: { text: '禁用', type: 'info' }
  }
}

const meta = computed(() => {
  const map = MAPS[props.kind] || {}
  return map[props.value] || { text: props.value === '' || props.value === null ? '-' : String(props.value), type: 'info' }
})
</script>

<style scoped>
.status-tag {
  font-weight: 500;
  border: none;
}
</style>
