<template>
  <section class="service-card">
    <header class="service-head">
      <div>
        <h3 class="service-title">校园健康服务</h3>
        <p class="service-sub">体检、问诊、档案、问卷，一站式入口</p>
      </div>
      <el-button link type="primary" class="service-more" @click="router.push('/student/appointment')">
        全部服务
        <el-icon class="el-icon--right" :size="12"><ArrowRight /></el-icon>
      </el-button>
    </header>

    <div class="service-grid">
      <button
        v-for="item in items"
        :key="item.title"
        type="button"
        class="service-item"
        @click="router.push(item.path)"
      >
        <span class="service-icon" :style="{ color: item.color, background: item.bg }">
          <el-icon :size="17"><component :is="item.icon" /></el-icon>
        </span>
        <span class="service-text">
          <span class="service-name">{{ item.title }}</span>
          <span class="service-desc">{{ item.desc }}</span>
        </span>
      </button>
    </div>
  </section>
</template>

<script setup>
import { useRouter } from 'vue-router'

defineProps({
  items: { type: Array, default: () => [] }
})

const router = useRouter()
</script>

<style scoped>
.service-card {
  height: 100%;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
}

.service-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.service-title {
  margin: 0;
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text-1);
  display: flex;
  align-items: center;
  gap: 8px;
}

.service-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: linear-gradient(180deg, var(--brand-400), var(--brand-700));
}

.service-sub {
  margin: 6px 0 0 11px;
  font-size: 12px;
  color: var(--text-3);
  line-height: 1.5;
}

.service-more {
  flex: none;
  font-size: 12px;
  padding: 0;
}

.service-grid {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 9px;
}

.service-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 11px;
  border: 1px solid transparent;
  border-radius: 11px;
  background: #f8fafd;
  text-align: left;
  cursor: pointer;
  font: inherit;
  transition: background 0.18s ease, border-color 0.18s ease, transform 0.18s ease, box-shadow 0.18s ease;
}

.service-item:hover {
  background: #fff;
  border-color: #dbe8fa;
  transform: translateY(-2px);
  box-shadow: 0 8px 18px rgba(22, 45, 86, 0.08);
}

.service-item:active {
  transform: translateY(0);
}

.service-item:focus-visible {
  outline: 2px solid var(--brand-400);
  outline-offset: 2px;
}

.service-icon {
  flex: none;
  width: 32px;
  height: 32px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.service-text {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.service-name {
  font-size: 13px;
  font-weight: 500;
  color: var(--text-1);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.service-desc {
  font-size: 11.5px;
  color: var(--text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

@media (max-width: 1280px) {
  .service-desc {
    display: none;
  }
}
</style>
