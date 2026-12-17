<template>
  <section class="chart-card">
    <header class="chart-head">
      <div class="chart-title-wrap">
        <div class="chart-title">{{ title }}</div>
        <div v-if="subtitle" class="chart-sub">{{ subtitle }}</div>
      </div>
      <div class="chart-extra">
        <slot name="extra" />
      </div>
    </header>
    <div v-loading="loading" class="chart-body" :style="{ height: height + 'px' }">
      <slot />
    </div>
  </section>
</template>

<script setup>
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  height: { type: [Number, String], default: 260 },
  loading: { type: Boolean, default: false }
})
</script>

<style scoped>
.chart-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
  padding: 16px 18px 12px;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chart-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 6px;
}

.chart-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text-1);
  display: flex;
  align-items: center;
  gap: 8px;
}

.chart-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: linear-gradient(180deg, #4a95f2, #1d5fbe);
}

.chart-sub {
  font-size: 12px;
  color: var(--text-3);
  margin-top: 4px;
  padding-left: 11px;
}

.chart-extra {
  display: flex;
  align-items: center;
  gap: 6px;
}

.chart-body {
  flex: none;
  width: 100%;
}
</style>
