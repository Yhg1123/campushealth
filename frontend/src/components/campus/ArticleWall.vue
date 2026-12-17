<template>
  <section class="article-wall">
    <header class="wall-head">
      <div>
        <h3 class="wall-title">健康宣传</h3>
        <p class="wall-sub">校医院健康科普，短篇读完就能用</p>
      </div>
      <span class="wall-count">{{ items.length }} 篇</span>
    </header>

    <div class="wall-grid">
      <article
        v-for="item in items"
        :key="item.id"
        class="article"
        tabindex="0"
        @click="emit('select', item)"
        @keyup.enter="emit('select', item)"
      >
        <span class="article-icon" :style="{ color: tone(item).color, background: tone(item).bg }">
          <el-icon :size="19"><component :is="item.icon || 'Document'" /></el-icon>
        </span>
        <div class="article-main">
          <div class="article-row">
            <span class="article-cat" :style="{ color: tone(item).color, background: tone(item).bg }">{{ item.category }}</span>
            <span class="article-min">{{ item.minutes }} 分钟读完</span>
          </div>
          <h4 class="article-name">{{ item.title }}</h4>
          <p class="article-sum">{{ item.summary }}</p>
          <span class="article-more">
            阅读全文
            <el-icon :size="12"><ArrowRight /></el-icon>
          </span>
        </div>
      </article>
    </div>
  </section>
</template>

<script setup>
import { toneMap } from '@/data/campus'

defineProps({
  items: { type: Array, default: () => [] }
})

const emit = defineEmits(['select'])

function tone(item) {
  return toneMap[item.tone] || toneMap.primary
}
</script>

<style scoped>
.article-wall {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 16px 18px 18px;
}

.wall-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.wall-title {
  margin: 0;
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text-1);
  display: flex;
  align-items: center;
  gap: 8px;
}

.wall-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: linear-gradient(180deg, var(--brand-400), var(--brand-700));
}

.wall-sub {
  margin: 6px 0 0 11px;
  font-size: 12px;
  color: var(--text-3);
}

.wall-count {
  flex: none;
  font-size: 11.5px;
  color: var(--text-3);
  background: #f3f6fb;
  border-radius: 20px;
  padding: 4px 10px;
}

.wall-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.article {
  display: flex;
  gap: 11px;
  padding: 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: #fbfcfe;
  cursor: pointer;
  transition: border-color 0.2s ease, box-shadow 0.2s ease, transform 0.2s ease, background 0.2s ease;
}

.article:hover,
.article:focus-visible {
  background: #fff;
  border-color: #dbe8fa;
  transform: translateY(-2px);
  box-shadow: 0 12px 24px rgba(22, 45, 86, 0.09);
  outline: none;
}

.article-icon {
  flex: none;
  width: 36px;
  height: 36px;
  border-radius: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.article-main {
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.article-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.article-cat {
  font-size: 11px;
  padding: 2px 7px;
  border-radius: 20px;
}

.article-min {
  font-size: 11px;
  color: var(--text-3);
}

.article-name {
  margin: 8px 0 0;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text-1);
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.article-sum {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.65;
  color: var(--text-3);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
  flex: 1;
}

.article-more {
  margin-top: 10px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--brand-600);
}

.article:hover .article-more {
  color: var(--brand-700);
}

@media (max-width: 1400px) {
  .wall-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .wall-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
