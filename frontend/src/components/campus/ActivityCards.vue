<template>
  <section class="act-card">
    <header class="act-head">
      <div>
        <h3 class="act-title">校园健康活动</h3>
        <p class="act-sub">校医院与院系联合举办，名额有限</p>
      </div>
      <span class="act-count">近期 {{ items.length }} 场</span>
    </header>

    <div v-if="items.length" class="act-list">
      <article
        v-for="item in items"
        :key="item.id"
        class="act-item"
        :class="{ signed: signed.includes(item.id) }"
      >
        <div class="act-date" :style="{ color: tone(item).color, background: tone(item).bg }">
          <span class="act-month">{{ monthOf(item.date) }}</span>
          <span class="act-day">{{ dayOf(item.date) }}</span>
        </div>

        <div class="act-body">
          <div class="act-row">
            <span class="act-tag" :style="{ color: tone(item).color, background: tone(item).bg }">{{ item.tag }}</span>
            <span v-if="item.hot" class="act-hot">报名火热</span>
          </div>

          <h4 class="act-name" :title="item.title">{{ item.title }}</h4>

          <div class="act-meta">
            <span><el-icon :size="12"><Clock /></el-icon>{{ item.time }}</span>
            <span class="act-place" :title="item.place">
              <el-icon :size="12"><LocationInformation /></el-icon>{{ item.place }}
            </span>
          </div>

          <div class="act-progress">
            <div class="act-bar">
              <i :style="{ width: percent(item) + '%', background: tone(item).color }"></i>
            </div>
            <span class="act-quota">已报名 {{ item.joined }} / {{ item.capacity }}</span>
          </div>

          <div class="act-foot">
            <el-button size="small" link type="primary" @click="emit('detail', item)">详情</el-button>
            <el-button
              size="small"
              :type="signed.includes(item.id) ? 'success' : 'primary'"
              :plain="signed.includes(item.id)"
              :loading="loadingId === item.id"
              @click="join(item)"
            >
              {{ signed.includes(item.id) ? '已报名' : '去报名' }}
            </el-button>
          </div>
        </div>
      </article>
    </div>

    <EmptyState v-else type="empty" title="近期暂无校园健康活动" description="活动发布后会第一时间出现在这里" compact />
  </section>
</template>

<script setup>
import { computed } from 'vue'
import EmptyState from '@/components/data/EmptyState.vue'
import { toneMap } from '@/data/campus'

const props = defineProps({
  items: { type: Array, default: () => [] },
  signed: { type: Array, default: () => [] },
  loadingId: { type: [String, Number], default: '' }
})

const emit = defineEmits(['join', 'detail'])

function tone(item) {
  return toneMap[item.tone] || toneMap.primary
}

function monthOf(date) {
  const d = new Date(date)
  return `${d.getMonth() + 1} 月`
}

function dayOf(date) {
  const d = new Date(date)
  return `${d.getDate()}`
}

function percent(item) {
  const p = Math.round((Number(item.joined) / Number(item.capacity)) * 100)
  return Math.min(100, Math.max(4, p))
}

function join(item) {
  if (props.signed.includes(item.id)) return
  emit('join', item)
}
</script>

<style scoped>
.act-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 16px 18px 18px;
  height: 100%;
}

.act-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.act-title {
  margin: 0;
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text-1);
  display: flex;
  align-items: center;
  gap: 8px;
}

.act-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: linear-gradient(180deg, var(--brand-400), var(--brand-700));
}

.act-sub {
  margin: 6px 0 0 11px;
  font-size: 12px;
  color: var(--text-3);
}

.act-count {
  flex: none;
  font-size: 11.5px;
  color: var(--brand-600);
  background: var(--brand-100);
  border-radius: 20px;
  padding: 4px 10px;
}

.act-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.act-item {
  display: flex;
  gap: 12px;
  padding: 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: #fbfcfe;
  transition: border-color 0.2s ease, box-shadow 0.2s ease, background 0.2s ease;
}

.act-item:hover {
  background: #fff;
  border-color: #dbe8fa;
  box-shadow: 0 10px 22px rgba(22, 45, 86, 0.08);
}

.act-item.signed {
  border-color: #cdece1;
  background: #f7fdfa;
}

.act-date {
  flex: none;
  width: 52px;
  height: 58px;
  border-radius: 11px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1px;
}

.act-month {
  font-size: 11px;
  opacity: 0.86;
}

.act-day {
  font-size: 21px;
  font-weight: 700;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}

.act-body {
  flex: 1;
  min-width: 0;
}

.act-row {
  display: flex;
  align-items: center;
  gap: 7px;
}

.act-tag {
  font-size: 11px;
  padding: 2px 7px;
  border-radius: 20px;
}

.act-hot {
  font-size: 11px;
  color: #d78912;
  background: #fdf3e3;
  border-radius: 20px;
  padding: 2px 7px;
}

.act-name {
  margin: 7px 0 0;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text-1);
  line-height: 1.45;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.act-meta {
  margin-top: 6px;
  display: flex;
  flex-wrap: wrap;
  gap: 4px 12px;
  font-size: 11.5px;
  color: var(--text-3);
}

.act-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.act-place {
  max-width: 100%;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.act-progress {
  margin-top: 9px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.act-bar {
  flex: 1;
  height: 5px;
  border-radius: 6px;
  background: #eef2f8;
  overflow: hidden;
}

.act-bar i {
  display: block;
  height: 100%;
  border-radius: 6px;
  opacity: 0.85;
  transition: width 0.5s ease;
}

.act-quota {
  flex: none;
  font-size: 11px;
  color: var(--text-3);
  font-variant-numeric: tabular-nums;
}

.act-foot {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}

.act-foot :deep(.el-button) {
  margin-left: 0;
}

@media (max-width: 1280px) {
  .act-list {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 640px) {
  .act-date {
    width: 46px;
    height: 52px;
  }

  .act-day {
    font-size: 19px;
  }

  .act-quota {
    font-size: 10.5px;
  }
}
</style>
