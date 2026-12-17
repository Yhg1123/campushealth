<template>
  <div class="search-toolbar">
    <div class="st-fields">
      <el-input
        v-if="searchable"
        v-model="keywordModel"
        :placeholder="placeholder"
        :prefix-icon="Search"
        clearable
        class="st-keyword"
        @keyup.enter="emitSearch"
        @clear="emitSearch"
      />
      <slot />
    </div>
    <div class="st-actions">
      <el-button v-if="searchable || $slots.default" type="primary" :icon="Search" :loading="loading" @click="emitSearch">
        查询
      </el-button>
      <el-button :icon="RefreshLeft" :disabled="loading" @click="$emit('reset')">重置</el-button>
      <slot name="actions" />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { RefreshLeft, Search } from '@element-plus/icons-vue'

const props = defineProps({
  keyword: { type: String, default: '' },
  placeholder: { type: String, default: '输入关键字搜索' },
  searchable: { type: Boolean, default: true },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['update:keyword', 'search', 'reset'])

const keywordModel = computed({
  get: () => props.keyword,
  set: (value) => emit('update:keyword', value)
})

function emitSearch() {
  emit('search')
}
</script>

<style scoped>
.search-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 14px;
  margin-bottom: 16px;
  background: #f8fafd;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
}

.st-fields {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  flex: 1;
  min-width: 0;
}

.st-keyword {
  width: 240px;
}

.st-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: none;
}

@media (max-width: 900px) {
  .st-keyword {
    width: 100%;
  }

  .st-fields {
    width: 100%;
  }

  .st-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
