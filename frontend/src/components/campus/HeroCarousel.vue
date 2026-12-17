<template>
  <div class="hero-carousel" @mouseenter="pause" @mouseleave="resume">
    <div class="track" :style="{ transform: `translateX(-${active * 100}%)` }">
      <div
        v-for="(slide, index) in slides"
        :key="slide.id"
        class="slide"
        :class="{ 'is-active': index === active }"
        @click="open(slide)"
      >
        <img class="slide-img" :src="slide.imageUrl" :alt="slide.title" />
        <div class="slide-mask"></div>
        <div class="slide-body">
          <span class="slide-tag">{{ slide.tag || '健康校园' }}</span>
          <h3 class="slide-title">{{ slide.title }}</h3>
          <p class="slide-desc">{{ slide.remark }}</p>
          <span class="slide-cta">
            {{ slide.cta || '立即查看' }}
            <el-icon :size="13"><ArrowRight /></el-icon>
          </span>
        </div>
      </div>
    </div>

    <button v-if="slides.length > 1" class="arrow prev" type="button" aria-label="上一张" @click.stop="go(-1)">
      <el-icon :size="16"><ArrowLeft /></el-icon>
    </button>
    <button v-if="slides.length > 1" class="arrow next" type="button" aria-label="下一张" @click.stop="go(1)">
      <el-icon :size="16"><ArrowRight /></el-icon>
    </button>

    <div v-if="slides.length > 1" class="dots">
      <button
        v-for="(slide, index) in slides"
        :key="slide.id"
        class="dot"
        :class="{ active: index === active }"
        type="button"
        @click.stop="to(index)"
      >
        <span class="dot-bar"></span>
        <span class="dot-text">{{ slide.tag || `第 ${index + 1} 屏` }}</span>
      </button>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

const props = defineProps({
  items: { type: Array, default: () => [] }
})

const router = useRouter()
const active = ref(0)
const slides = ref([])
let timer = null

function start() {
  stop()
  if (slides.value.length <= 1) return
  timer = setInterval(() => {
    active.value = (active.value + 1) % slides.value.length
  }, 5200)
}

function stop() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

function pause() {
  stop()
}

function resume() {
  start()
}

function to(index) {
  active.value = index
  start()
}

function go(step) {
  const total = slides.value.length
  if (!total) return
  active.value = (active.value + step + total) % total
  start()
}

function open(slide) {
  if (slide.linkUrl) router.push(slide.linkUrl)
}

watch(
  () => props.items,
  (val) => {
    slides.value = (val || []).filter((item) => item && item.imageUrl)
    active.value = 0
    start()
  },
  { immediate: true }
)

onBeforeUnmount(stop)
</script>

<style scoped>
.hero-carousel {
  position: relative;
  height: 340px;
  border-radius: var(--radius-lg);
  overflow: hidden;
  background: #0d2a4a;
  box-shadow: var(--shadow-sm);
  isolation: isolate;
}

.track {
  display: flex;
  height: 100%;
  transition: transform 0.62s cubic-bezier(0.22, 0.68, 0.36, 1);
  will-change: transform;
}

.slide {
  position: relative;
  flex: 0 0 100%;
  height: 100%;
  cursor: pointer;
  overflow: hidden;
}

.slide-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transform: scale(1.02);
  transition: transform 6.4s ease;
}

.slide.is-active .slide-img {
  transform: scale(1.08);
}

.slide-mask {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(92deg, rgba(7, 24, 44, 0.84) 0%, rgba(7, 24, 44, 0.56) 42%, rgba(7, 24, 44, 0.06) 78%),
    linear-gradient(0deg, rgba(7, 24, 44, 0.4) 0%, transparent 46%);
}

.slide-body {
  position: absolute;
  left: clamp(20px, 3vw, 38px);
  right: 34%;
  bottom: clamp(48px, 6vw, 64px);
  color: #fff;
}

.slide-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  letter-spacing: 0.6px;
  padding: 4px 10px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.18);
  border: 1px solid rgba(255, 255, 255, 0.26);
  backdrop-filter: blur(6px);
}

.slide-title {
  margin: 12px 0 0;
  font-size: clamp(18px, 1.55vw, 24px);
  font-weight: 600;
  line-height: 1.35;
  letter-spacing: 0.4px;
  text-shadow: 0 2px 12px rgba(4, 16, 32, 0.4);
}

.slide-desc {
  margin: 9px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: rgba(233, 242, 255, 0.9);
  max-width: 32em;
}

.slide-cta {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 16px;
  padding: 8px 16px;
  border-radius: 22px;
  font-size: 13px;
  background: #fff;
  color: var(--brand-700);
  box-shadow: 0 8px 20px rgba(4, 18, 36, 0.24);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.slide:hover .slide-cta {
  transform: translateY(-1px);
  box-shadow: 0 12px 26px rgba(4, 18, 36, 0.3);
}

.arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(9, 24, 44, 0.34);
  color: #fff;
  cursor: pointer;
  opacity: 0;
  transition: opacity 0.2s ease, background 0.2s ease;
  backdrop-filter: blur(4px);
}

.hero-carousel:hover .arrow {
  opacity: 1;
}

.arrow:hover {
  background: rgba(9, 24, 44, 0.62);
}

.arrow.prev {
  left: 14px;
}

.arrow.next {
  right: 14px;
}

.dots {
  position: absolute;
  right: 16px;
  bottom: 16px;
  display: flex;
  align-items: center;
  gap: 6px;
  z-index: 2;
}

.dot {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border: 0;
  border-radius: 20px;
  background: rgba(9, 24, 44, 0.34);
  backdrop-filter: blur(6px);
  color: rgba(255, 255, 255, 0.68);
  font-size: 11.5px;
  cursor: pointer;
  transition: background 0.2s ease, color 0.2s ease;
}

.dot-bar {
  display: block;
  width: 8px;
  height: 8px;
  border-radius: 6px;
  background: currentColor;
  opacity: 0.75;
  transition: width 0.24s ease, opacity 0.24s ease;
}

.dot-text {
  max-width: 0;
  overflow: hidden;
  white-space: nowrap;
  transition: max-width 0.28s ease;
}

.dot.active {
  background: rgba(255, 255, 255, 0.94);
  color: var(--brand-700);
}

.dot.active .dot-bar {
  width: 18px;
  opacity: 1;
}

.dot.active .dot-text {
  max-width: 90px;
}

@media (max-width: 1200px) {
  .hero-carousel {
    height: 300px;
  }
}

@media (max-width: 992px) {
  .slide-body {
    right: 22px;
  }
}

@media (max-width: 640px) {
  .hero-carousel {
    height: 240px;
  }

  .slide-body {
    left: 18px;
    right: 18px;
    bottom: 44px;
  }

  .slide-desc {
    display: none;
  }

  .slide-title {
    font-size: 17px;
  }

  .dots {
    right: 12px;
    bottom: 10px;
  }

  .dot {
    padding: 5px 7px;
  }

  .arrow {
    display: none;
  }
}
</style>
