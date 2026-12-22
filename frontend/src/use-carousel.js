// 【前端】【轮播展示】处理轮播切换与定时播放，离开页面时停止计时。
import { computed, onMounted, onUnmounted, ref, toValue, watch } from 'vue'

export function useCarousel(count, { enabled = true, interval = 5000 } = {}) {
  const index = ref(0), paused = ref(false), visible = ref(!document.hidden)
  const size = computed(() => Math.max(0, toValue(count)))
  let timer, mounted = false
  function schedule() {
    clearTimeout(timer)
    if (mounted && !paused.value && visible.value && toValue(enabled) && size.value > 1) {
      timer = setTimeout(() => { index.value = (index.value + 1) % size.value }, interval)
    }
  }
  function select(value) {
    index.value = size.value ? ((value % size.value) + size.value) % size.value : 0
    schedule()
  }
  function toggle() { paused.value = !paused.value }
  function visibilityChanged() { visible.value = !document.hidden }
  watch(size, length => { if (index.value >= length) index.value = 0 })
  watch([index, size, paused, visible, () => toValue(enabled)], schedule, { flush: 'post' })
  onMounted(() => { mounted = true; document.addEventListener('visibilitychange', visibilityChanged); schedule() })
  onUnmounted(() => { mounted = false; clearTimeout(timer); document.removeEventListener('visibilitychange', visibilityChanged) })
  return { index, paused, select, toggle }
}
