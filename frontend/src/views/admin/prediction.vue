<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">病情预测</div>
          <div class="page-subtitle">系统根据学生提交的症状描述进行规则匹配，输出疑似病种与风险等级</div>
        </div>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>

      <SearchToolbar
        v-model:keyword="query.keyword"
        placeholder="输入病种 / 症状关键字"
        :loading="loading"
        @search="search"
        @reset="reset"
      >
        <template #actions>
          <el-tag type="danger" effect="plain" round>高风险记录将同步进入首页预警</el-tag>
        </template>
      </SearchToolbar>

      <DataTable
        :loading="loading"
        :error="error"
        :row-count="list.length"
        :filtered="Boolean(query.keyword)"
        empty-text="还没有预测记录"
        empty-hint="学生完成症状自测后，预测结果会汇总到这里。"
        @retry="load"
      >
        <el-table :data="list" stripe row-key="id">
          <el-table-column prop="studentName" label="学生" width="100" show-overflow-tooltip />
          <el-table-column prop="studentNo" label="学号" width="105" />
          <el-table-column prop="college" label="学院" width="115" show-overflow-tooltip />
          <el-table-column prop="symptoms" label="症状描述" min-width="190" show-overflow-tooltip />
          <el-table-column prop="diseaseName" label="预测病种" min-width="140" show-overflow-tooltip />
          <el-table-column prop="probability" label="匹配度" width="140" align="center">
            <template #default="{ row }">
              <div class="prob-cell">
                <el-progress
                  :percentage="Number(row.probability) || 0"
                  :stroke-width="6"
                  :show-text="false"
                  :color="riskColor(row.riskLevel)"
                />
                <span class="prob-text num">{{ row.probability ?? 0 }}%</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="riskLevel" label="风险等级" width="95">
            <template #default="{ row }">
              <el-tag :type="riskType(row.riskLevel)" size="small" effect="light" round>{{ row.riskLevel }}风险</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="department" label="建议科室" width="105" show-overflow-tooltip />
          <el-table-column prop="createTime" label="预测时间" width="160" />
          <el-table-column label="操作" width="125" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <template #footer>
          <PaginationBar
            v-model:page-num="query.pageNum"
            v-model:page-size="query.pageSize"
            :total="total"
            :loading="loading"
            @change="load"
          />
        </template>
      </DataTable>
    </div>

    <el-dialog v-model="detailVisible" title="预测详情" width="520px" align-center>
      <template v-if="current">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="学生">{{ current.studentName }}（{{ current.studentNo }}）</el-descriptions-item>
          <el-descriptions-item label="症状描述">{{ current.symptoms }}</el-descriptions-item>
          <el-descriptions-item label="预测病种">{{ current.diseaseName }}</el-descriptions-item>
          <el-descriptions-item label="匹配度">{{ current.probability ?? 0 }}%</el-descriptions-item>
          <el-descriptions-item label="风险等级">
            <el-tag :type="riskType(current.riskLevel)" size="small" effect="light">{{ current.riskLevel }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="建议科室">{{ current.department }}</el-descriptions-item>
          <el-descriptions-item label="健康建议">{{ current.suggestion }}</el-descriptions-item>
        </el-descriptions>
        <el-alert
          style="margin-top: 12px"
          type="warning"
          :closable="false"
          show-icon
          title="病情预测结果仅供健康参考，不能替代医生诊断。"
        />
      </template>
      <template #footer>
        <el-button type="primary" @click="detailVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { predictionPage, predictionRemove } from '@/api/health'
import DataTable from '@/components/data/DataTable.vue'
import PaginationBar from '@/components/data/PaginationBar.vue'
import SearchToolbar from '@/components/data/SearchToolbar.vue'
import { useConfirm } from '@/composables/useConfirm'
import { useTable } from '@/composables/useTable'

const { confirmDelete } = useConfirm()
const { loading, error, list, total, query, load, search, reset, afterRemove } = useTable({
  fetcher: predictionPage,
  defaultQuery: { keyword: '' }
})

const detailVisible = ref(false)
const current = ref(null)

function riskType(level) {
  return { 高: 'danger', 中: 'warning', 低: 'info' }[level] || 'info'
}

function riskColor(level) {
  return { 高: '#e35b5b', 中: '#e39a1c', 低: '#8d99ab' }[level] || '#8d99ab'
}

function openDetail(row) {
  current.value = row
  detailVisible.value = true
}

async function remove(row) {
  const ok = await confirmDelete(`${row.studentName} 的「${row.diseaseName}」预测记录`)
  if (!ok) return
  try {
    await predictionRemove(row.id)
    ElMessage.success('删除成功')
    afterRemove(1)
  } catch {
    // 错误提示已统一处理
  }
}
</script>

<style scoped>
.risk-select {
  width: 150px;
}

.prob-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.prob-cell :deep(.el-progress) {
  flex: 1;
}

.prob-text {
  font-size: 12.5px;
  color: var(--text-2);
  width: 36px;
  text-align: right;
}

@media (max-width: 900px) {
  .risk-select {
    width: 100%;
  }
}
</style>
