import { reactive, ref } from 'vue'

/**
 * 列表页通用数据加载逻辑
 * 统一处理：分页参数、空值过滤、加载态、错误态、并发请求竞态、删除后页码回退。
 *
 * @param {Object} options
 * @param {Function} options.fetcher  请求函数，接收查询参数，返回 { data: { records, total } }
 * @param {Object}   options.defaultQuery 查询条件初始值（不含分页）
 * @param {number}   options.pageSize 默认每页条数
 * @param {boolean}  options.immediate 是否立即加载
 * @param {Function} options.transform 下发前对参数做加工
 */
export function useTable(options = {}) {
  const { fetcher, defaultQuery = {}, pageSize = 10, immediate = true, transform } = options

  const loading = ref(false)
  const error = ref('')
  const list = ref([])
  const total = ref(0)
  const query = reactive({ pageNum: 1, pageSize, ...defaultQuery })

  // 每次请求自增，响应回来时对比，丢弃过期请求结果
  let requestSeq = 0

  function buildParams() {
    const params = {}
    Object.keys(query).forEach((key) => {
      const value = query[key]
      if (value === '' || value === null || value === undefined) return
      if (Array.isArray(value) && value.length === 0) return
      params[key] = value
    })
    return params
  }

  async function load() {
    const seq = ++requestSeq
    loading.value = true
    error.value = ''
    try {
      const params = buildParams()
      const res = await fetcher(transform ? transform(params) : params)
      if (seq !== requestSeq) return
      const data = res?.data ?? {}
      const records = data.records || data.list || (Array.isArray(data) ? data : [])
      list.value = records
      total.value = Number(data.total ?? records.length)
    } catch (e) {
      if (seq !== requestSeq) return
      error.value = e?.friendlyMessage || e?.message || '数据加载失败，请稍后重试'
      list.value = []
      total.value = 0
    } finally {
      if (seq === requestSeq) loading.value = false
    }
  }

  /** 条件变化后查询，页码回到第一页 */
  function search() {
    query.pageNum = 1
    load()
  }

  /** 重置为初始条件，可传入额外覆盖项（如固定筛选的默认值） */
  function reset(extra = {}) {
    Object.keys(query).forEach((key) => {
      if (key === 'pageNum') query[key] = 1
      else if (key === 'pageSize') query[key] = pageSize
      else query[key] = key in defaultQuery ? defaultQuery[key] : null
    })
    Object.assign(query, extra)
    load()
  }

  function handlePageChange(page) {
    query.pageNum = page
    load()
  }

  function handleSizeChange(size) {
    query.pageSize = size
    query.pageNum = 1
    load()
  }

  /** 删除后调用：若当前页已无数据则回退一页 */
  function afterRemove(removedCount = 1) {
    if (list.value.length <= removedCount && query.pageNum > 1) {
      query.pageNum -= 1
    }
    load()
  }

  if (immediate) load()

  return {
    loading,
    error,
    list,
    total,
    query,
    load,
    refresh: load,
    search,
    reset,
    handlePageChange,
    handleSizeChange,
    afterRemove
  }
}
