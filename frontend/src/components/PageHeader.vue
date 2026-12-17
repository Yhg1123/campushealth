<template>
  <div class="page-head">
    <div class="head-main">
      <div v-if="icon" class="head-icon">
        <el-icon :size="20"><component :is="icon" /></el-icon>
      </div>
      <div class="head-text">
        <h1 class="head-title">{{ title }}</h1>
        <p v-if="subtitle" class="head-sub">{{ subtitle }}</p>
      </div>
    </div>
    <div class="head-extra">
      <slot name="extra" />
    </div>
  </div>
</template>

<script setup>
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  icon: { type: String, default: '' }
})
</script>

<style scoped>
.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 2px 2px 0;
}

.head-main {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.head-icon {
  width: 42px;
  height: 42px;
  flex: none;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: linear-gradient(135deg, #4a95f2, #2563b0);
  box-shadow: 0 8px 18px rgba(47, 122, 229, 0.26);
}

.head-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: var(--text-1);
  letter-spacing: 0.2px;
  line-height: 1.35;
}

.head-sub {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: var(--text-3);
  line-height: 1.5;
}

.head-extra {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: none;
}
</style>
