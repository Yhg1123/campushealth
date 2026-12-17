<template>
  <div
    class="stat"
    :class="[`tone-${tone}`, { clickable: !!to }]"
    @click="handleClick"
  >
    <div class="stat-top">
      <span class="stat-label">{{ label }}</span>
      <span class="stat-icon">
        <el-icon :size="18"><component :is="icon" /></el-icon>
      </span>
    </div>
    <div class="stat-value">
      <span class="num">{{ display }}</span>
      <span v-if="unit" class="stat-unit">{{ unit }}</span>
    </div>
    <div class="stat-foot">
      <span v-if="hint" class="stat-hint">{{ hint }}</span>
      <el-icon v-if="to" :size="13" class="stat-arrow"><ArrowRight /></el-icon>
    </div>
    <div class="stat-glow"></div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

const props = defineProps({
  label: { type: String, required: true },
  value: { type: [Number, String], default: 0 },
  unit: { type: String, default: '' },
  icon: { type: String, default: 'DataLine' },
  tone: { type: String, default: 'primary' }, // primary | success | warning | danger | violet | teal
  hint: { type: String, default: '' },
  to: { type: String, default: '' }
})

const router = useRouter()

const display = computed(() => {
  if (props.value === null || props.value === undefined || props.value === '') return '-'
  return props.value
})

function handleClick() {
  if (props.to) router.push(props.to)
}
</script>

<style scoped>
.stat {
  position: relative;
  overflow: hidden;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  padding: 16px 18px 14px;
  box-shadow: var(--shadow-sm);
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
  min-height: 116px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.stat.clickable {
  cursor: pointer;
}

.stat:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
  border-color: #dbe8fa;
}

.stat-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.stat-label {
  font-size: 13px;
  color: var(--text-2);
}

.stat-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.stat-value {
  display: flex;
  align-items: baseline;
  gap: 4px;
  margin-top: 2px;
}

.num {
  font-size: 28px;
  font-weight: 700;
  color: var(--text-1);
  line-height: 1.2;
  letter-spacing: -0.5px;
}

.stat-unit {
  font-size: 12.5px;
  color: var(--text-3);
}

.stat-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-height: 18px;
}

.stat-hint {
  font-size: 12px;
  color: var(--text-3);
}

.stat-arrow {
  color: var(--text-3);
  opacity: 0.6;
}

.stat-glow {
  position: absolute;
  right: -34px;
  bottom: -46px;
  width: 110px;
  height: 110px;
  border-radius: 50%;
  opacity: 0.09;
}

/* 色调 */
.tone-primary .stat-icon {
  color: #2f7ae5;
  background: #eaf2fe;
}
.tone-primary .stat-glow {
  background: #2f7ae5;
}

.tone-success .stat-icon {
  color: #17a673;
  background: #e7f7f1;
}
.tone-success .stat-glow {
  background: #17a673;
}

.tone-warning .stat-icon {
  color: #d78912;
  background: #fdf3e3;
}
.tone-warning .stat-glow {
  background: #e39a1c;
}

.tone-danger .stat-icon {
  color: #e35b5b;
  background: #fdecec;
}
.tone-danger .stat-glow {
  background: #e35b5b;
}

.tone-violet .stat-icon {
  color: #7a63f1;
  background: #f0edfe;
}
.tone-violet .stat-glow {
  background: #7a63f1;
}

.tone-teal .stat-icon {
  color: #0f9b8e;
  background: #e6f7f4;
}
.tone-teal .stat-glow {
  background: #0f9b8e;
}
</style>
