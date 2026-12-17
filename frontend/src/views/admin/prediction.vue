<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">病情预测</div>
          <div class="page-subtitle">系统根据学生提交的症状描述进行规则匹配，输出疑似病种与风险等级</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <div class="search-bar">
        <el-input
          v-model="query.keyword"
          placeholder="输入病种 / 症状关键字"
          clearable
          style="width: 240px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
        <el-tag type="danger" effect="plain">高风险记录将同步进入首页预警</el-tag>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="studentName" label="学生" width="90" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="college" label="学院" width="130" show-overflow-tooltip />
        <el-table-column prop="symptoms" label="症状描述" min-width="220" show-overflow-tooltip />
        <el-table-column prop="diseaseName" label="预测病种" min-width="150" show-overflow-tooltip />
        <el-table-column prop="probability" label="匹配度" width="100">
          <template #default="{ row }">{{ row.probability ?? 0 }}%</template>
        </el-table-column>
        <el-table-column prop="riskLevel" label="风险等级" width="100">
          <template #default="{ row }">
            <el-tag :type="riskType(row.riskLevel)" size="small">{{ row.riskLevel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="department" label="建议科室" width="120" />
        <el-table-column prop="createTime" label="预测时间" width="170" />
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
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

    <el-dialog v-model="detailVisible" title="预测详情" width="520px">
      <template v-if="current">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="学生">{{ current.studentName }}（{{ current.studentNo }}）</el-descriptions-item>
          <el-descriptions-item label="症状描述">{{ current.symptoms }}</el-descriptions-item>
          <el-descriptions-item label="预测病种">{{ current.diseaseName }}</el-descriptions-item>
          <el-descriptions-item label="匹配度">{{ current.probability ?? 0 }}%</el-descriptions-item>
          <el-descriptions-item label="风险等级">{{ current.riskLevel }}</el-descriptions-item>
          <el-descriptions-item label="建议科室">{{ current.department }}</el-descriptions-item>
          <el-descriptions-item label="健康建议">{{ current.suggestion }}</el-descriptions-item>
        </el-descriptions>
        <el-alert
          style="margin-top: 12px"
          type="warning"
          :closable="false"
          title="病情预测结果仅供健康参考，不能替代医生诊断。"
        />
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { predictionPage, predictionRemove } from '@/api/health'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '' })
const detailVisible = ref(false)
const current = ref(null)

function riskType(level) {
  return { 高: 'danger', 中: 'warning', 低: 'info' }[level] || 'info'
}

async function loadData() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    const res = await predictionPage(params)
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

async function remove(row) {
  await ElMessageBox.confirm('确定删除该预测记录吗？', '提示', { type: 'warning' })
  await predictionRemove(row.id)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>
