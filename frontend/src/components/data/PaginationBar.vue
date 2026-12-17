<template>
  <div class="pagination-bar">
    <div class="pg-summary">
      共 <b>{{ total }}</b> 条
      <span v-if="total">· 第 {{ currentPage }} / {{ pageCount }} 页</span>
    </div>
    <el-pagination
      :current-page="currentPage"
      :page-size="pageSize"
      :page-sizes="pageSizes"
      :total="total"
      :disabled="loading"
      background
      :layout="layout"
      :pager-count="pagerCount"
      @update:current-page="onPage"
      @update:page-size="onSize"
    />
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  total: { type: Number, default: 0 },
  pageNum: { type: Number, default: 1 },
  pageSize: { type: Number, default: 10 },
  pageSizes: { type: Array, default: () => [10, 20, 50, 100] },
  loading: { type: Boolean, default: false },
  layout: { type: String, default: 'sizes, prev, pager, next, jumper' },
  pagerCount: { type: Number, default: 7 }
})

const emit = defineEmits(['update:pageNum', 'update:pageSize', 'change'])

const currentPage = computed(() => props.pageNum)
const pageCount = computed(() => Math.max(1, Math.ceil(props.total / props.pageSize || 1)))

function onPage(page) {
  if (page === props.pageNum) return
  emit('update:pageNum', page)
  emit('change', { pageNum: page, pageSize: props.pageSize })
}

function onSize(size) {
  if (size === props.pageSize) return
  emit('update:pageSize', size)
  emit('change', { pageNum: 1, pageSize: size })
}
</script>

<style scoped>
.pagination-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.pg-summary {
  font-size: 12.5px;
  color: var(--text-3);
}

.pg-summary b {
  color: var(--text-1);
  font-variant-numeric: tabular-nums;
}

@media (max-width: 768px) {
  .pagination-bar {
    justify-content: center;
  }

  .pg-summary {
    width: 100%;
    text-align: center;
  }
}
</style>
