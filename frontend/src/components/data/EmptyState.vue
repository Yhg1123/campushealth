<template>
  <div class="empty-state" :class="[`is-${type}`, { 'is-compact': compact }]">
    <div class="empty-illustration" aria-hidden="true">
      <svg v-if="type === 'error'" viewBox="0 0 96 96" fill="none">
        <circle cx="48" cy="48" r="34" fill="#FDEEEE" />
        <path d="M48 30v22" stroke="#E35B5B" stroke-width="4" stroke-linecap="round" />
        <circle cx="48" cy="63" r="3" fill="#E35B5B" />
        <path d="M20 76l6-4M76 76l-6-4" stroke="#F3C1C1" stroke-width="3" stroke-linecap="round" />
      </svg>
      <svg v-else-if="type === 'search'" viewBox="0 0 96 96" fill="none">
        <circle cx="42" cy="42" r="22" fill="#EFF4FC" />
        <circle cx="42" cy="42" r="22" stroke="#C3D4EC" stroke-width="3" />
        <path d="M58 58l12 12" stroke="#8FB0DA" stroke-width="4" stroke-linecap="round" />
        <path d="M34 40h16M34 48h10" stroke="#C3D4EC" stroke-width="3" stroke-linecap="round" />
      </svg>
      <svg v-else viewBox="0 0 96 96" fill="none">
        <rect x="20" y="26" width="56" height="44" rx="8" fill="#F4F8FE" stroke="#D3E1F2" stroke-width="2" />
        <rect x="30" y="38" width="36" height="4" rx="2" fill="#D3E1F2" />
        <rect x="30" y="48" width="24" height="4" rx="2" fill="#E1EBF7" />
        <rect x="30" y="58" width="30" height="4" rx="2" fill="#E1EBF7" />
        <circle cx="72" cy="30" r="9" fill="#EAF2FE" stroke="#BFD6F2" stroke-width="2" />
        <path d="M72 26v4l3 2" stroke="#7FA9DE" stroke-width="1.6" stroke-linecap="round" />
      </svg>
    </div>
    <div class="empty-title">{{ title }}</div>
    <div v-if="description" class="empty-desc">{{ description }}</div>
    <div class="empty-actions">
      <slot />
      <el-button v-if="actionText" :type="type === 'error' ? 'primary' : 'primary'" :plain="type !== 'error'" size="small" @click="$emit('action')">
        {{ actionText }}
      </el-button>
    </div>
  </div>
</template>

<script setup>
defineProps({
  /** empty 无数据 / search 无搜索结果 / error 加载失败 */
  type: { type: String, default: 'empty' },
  title: { type: String, default: '暂无数据' },
  description: { type: String, default: '' },
  actionText: { type: String, default: '' },
  compact: { type: Boolean, default: false }
})

defineEmits(['action'])
</script>

<style scoped>
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 40px 16px;
  gap: 6px;
}

.empty-state.is-compact {
  padding: 20px 12px;
}

.empty-illustration svg {
  width: 80px;
  height: 80px;
}

.is-compact .empty-illustration svg {
  width: 56px;
  height: 56px;
}

.empty-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-2);
  margin-top: 6px;
}

.empty-desc {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-3);
  max-width: 420px;
}

.empty-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
}

.empty-actions:empty {
  display: none;
}
</style>
