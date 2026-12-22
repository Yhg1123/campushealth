// 【前端】【医生工作台】将列表筛选条件与页面地址同步，搜索文字只保留在本页。
import { computed, ref } from 'vue'
import { routeQuery, replacePageQuery } from './store'

// 只同步公开的筛选项。搜索文本留在当前页面，不写入浏览器地址。
export function useDoctorFilters() {
  const search = ref('')
  function filter(key, toggle = false) {
    return computed({
      get: () => toggle ? routeQuery.value[key] === '1' : routeQuery.value[key] || '',
      set: value => replacePageQuery('doctors', {
        ...routeQuery.value, doctor: '', [key]: toggle ? (value ? '1' : '') : value
      })
    })
  }
  function clear() {
    search.value = ''
    replacePageQuery('doctors', {})
  }
  return { hospital: filter('hospital'), onlyDuty: filter('duty', true),
    onlyBookable: filter('bookable', true), focusId: computed(() => routeQuery.value.doctor), search, clear }
}
