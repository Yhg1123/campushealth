<template>
  <div class="data-table">
    <!-- 首次加载：骨架屏，避免表格区域空白跳动 -->
    <div v-if="loading && !rowCount" class="dt-skeleton" :style="{ '--rows': skeletonRows }">
      <div class="sk-head">
        <span v-for="w in headWidths" :key="`h-${w}`" class="sk-cell" :style="{ width: w }" />
      </div>
      <div v-for="row in skeletonRows" :key="`r-${row}`" class="sk-row">
        <span v-for="(w, i) in bodyWidths" :key="`c-${row}-${i}`" class="sk-cell" :style="{ width: w }" />
      </div>
    </div>

    <!-- 加载失败：给出原因与重试入口，而不是空白表格 -->
    <EmptyState
      v-else-if="error"
      type="error"
      title="数据加载失败"
      :description="error"
      action-text="重新加载"
      @action="$emit('retry')"
    />

    <!-- 无数据：区分「还没有数据」与「筛选无结果」 -->
    <EmptyState
      v-else-if="!rowCount"
      :type="filtered ? 'search' : 'empty'"
      :title="filtered ? '没有找到符合条件的数据' : emptyText"
      :description="filtered ? '可以换个关键字或清空筛选条件再试一次。' : emptyHint"
    >
      <slot name="empty-action" />
    </EmptyState>

    <!-- 有数据：默认插槽放 el-table，刷新时叠一层轻量遮罩 -->
    <div v-else class="dt-body" :class="{ 'is-refreshing': loading }">
      <slot />
      <div v-if="loading" class="dt-refresh-mask">
        <span class="dt-spinner" />
        <span class="dt-refresh-text">加载中…</span>
      </div>
    </div>

    <div v-if="rowCount" class="dt-footer">
      <slot name="footer" />
    </div>
  </div>
</template>

<script setup>
import EmptyState from './EmptyState.vue'

defineProps({
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
  rowCount: { type: Number, default: 0 },
  /** 是否处于筛选状态（影响空文案） */
  filtered: { type: Boolean, default: false },
  emptyText: { type: String, default: '暂无数据' },
  emptyHint: { type: String, default: '点击右上角「新增」录入第一条记录。' },
  skeletonRows: { type: Number, default: 6 }
})

defineEmits(['retry'])

const headWidths = ['18%', '22%', '16%', '20%', '12%']
const bodyWidths = ['14%', '24%', '18%', '16%', '10%']
</script>

<style scoped>
.data-table {
  display: flex;
  flex-direction: column;
}

.dt-skeleton {
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  overflow: hidden;
}

.sk-head,
.sk-row {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 0 16px;
}

.sk-head {
  height: 44px;
  background: #f7f9fd;
  border-bottom: 1px solid var(--line);
}

.sk-row {
  height: 48px;
  border-bottom: 1px solid #f1f5fb;
}

.sk-row:last-child {
  border-bottom: none;
}

.sk-cell {
  height: 10px;
  border-radius: 6px;
  background: linear-gradient(90deg, #eef3fa 25%, #f7fafd 37%, #eef3fa 63%);
  background-size: 400% 100%;
  animation: dt-shimmer 1.4s ease infinite;
}

.sk-head .sk-cell {
  height: 9px;
  background: #e3ebf6;
  animation: none;
}

@keyframes dt-shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

.dt-body {
  position: relative;
}

.dt-body.is-refreshing {
  opacity: 0.62;
  transition: opacity 0.2s ease;
}

.dt-refresh-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--brand-600);
  font-size: 13px;
  background: rgba(255, 255, 255, 0.35);
  pointer-events: none;
}

.dt-spinner {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  border: 2px solid #d5e4f7;
  border-top-color: var(--brand-500);
  animation: dt-spin 0.7s linear infinite;
}

@keyframes dt-spin {
  to {
    transform: rotate(360deg);
  }
}

.dt-footer {
  margin-top: 16px;
}
</style>
