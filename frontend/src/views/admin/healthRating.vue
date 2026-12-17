<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">健康评级</div>
          <div class="page-subtitle">评级由体检数据自动计算，得分越高表示健康状况越好</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <div class="search-bar">
        <el-input
          v-model="query.keyword"
          placeholder="输入学生姓名 / 学号搜索"
          clearable
          style="width: 240px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="studentName" label="学生" width="90" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="college" label="学院" width="140" show-overflow-tooltip />
        <el-table-column prop="level" label="评级" width="100">
          <template #default="{ row }">
            <el-tag :type="levelType(row.level)" effect="dark" size="small">{{ levelText(row.level) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="score" label="得分" width="110">
          <template #default="{ row }">
            <el-progress :percentage="row.score || 0" :stroke-width="10" :color="progressColor(row.score)" />
          </template>
        </el-table-column>
        <el-table-column prop="checkupDate" label="体检日期" width="115" />
        <el-table-column prop="suggestion" label="健康建议" min-width="300" show-overflow-tooltip />
        <el-table-column prop="createTime" label="生成时间" width="170" />
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadData"
        />
      </div>
    </div>

    <el-dialog v-model="detailVisible" title="健康评级详情" width="520px">
      <div v-if="current" class="detail-box">
        <div class="detail-head">
          <div class="level-badge" :style="{ background: badgeColor(current.level) }">{{ current.level }}</div>
          <div>
            <div class="detail-name">{{ current.studentName }}（{{ current.studentNo }}）</div>
            <div class="detail-sub">{{ current.college }} · 体检日期 {{ current.checkupDate || '-' }}</div>
            <div class="detail-score">综合得分：{{ current.score }} 分</div>
          </div>
        </div>
        <el-divider />
        <div class="page-title" style="font-size: 15px; margin-bottom: 8px">健康建议</div>
        <p class="suggestion">{{ current.suggestion }}</p>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { ratingPage } from '@/api/health'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '' })
const detailVisible = ref(false)
const current = ref(null)

function levelType(level) {
  return { A: 'success', B: 'primary', C: 'warning', D: 'danger' }[level] || 'info'
}

function levelText(level) {
  return { A: 'A 优秀', B: 'B 良好', C: 'C 一般', D: 'D 需关注' }[level] || '-'
}

function progressColor(score) {
  if (score >= 85) return '#67c23a'
  if (score >= 70) return '#409eff'
  if (score >= 55) return '#e6a23c'
  return '#f56c6c'
}

function badgeColor(level) {
  return (
    {
      A: 'linear-gradient(135deg, #67c23a, #95d475)',
      B: 'linear-gradient(135deg, #409eff, #79bbff)',
      C: 'linear-gradient(135deg, #e6a23c, #f3d19e)',
      D: 'linear-gradient(135deg, #f56c6c, #fab6b6)'
    }[level] || '#909399'
  )
}

async function loadData() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    const res = await ratingPage(params)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadData()
}

function openDetail(row) {
  current.value = row
  detailVisible.value = true
}

onMounted(loadData)
</script>

<style scoped>
.detail-head {
  display: flex;
  gap: 16px;
  align-items: center;
}

.level-badge {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  color: #fff;
  font-size: 30px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.detail-name {
  font-size: 16px;
  font-weight: 600;
  color: #1f2d3d;
}

.detail-sub {
  font-size: 12.5px;
  color: #909399;
  margin-top: 4px;
}

.detail-score {
  font-size: 13px;
  color: #409eff;
  margin-top: 6px;
}

.suggestion {
  font-size: 13.5px;
  line-height: 1.9;
  color: #5a6c7d;
  background: #f7f9fc;
  border-radius: 8px;
  padding: 12px 14px;
  margin: 0;
}
</style>
