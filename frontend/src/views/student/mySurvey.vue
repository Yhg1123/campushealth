<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">我的问卷</div>
          <div class="page-subtitle">查看已提交的问卷内容与医生点评</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <el-empty v-if="!list.length" description="还没有提交过问卷，去「问卷调查」看看吧" />

      <div v-for="item in list" :key="item.id" class="answer-card">
        <div class="answer-head">
          <div>
            <div class="answer-title">{{ item.questionnaireTitle }}</div>
            <div class="answer-time">提交时间：{{ item.createTime }}</div>
          </div>
          <el-tag :type="['warning', 'success', 'danger'][item.status] || 'info'" size="small">
            {{ item.statusText }}
          </el-tag>
        </div>
        <el-collapse>
          <el-collapse-item title="查看我的回答">
            <div v-for="(detail, index) in item.details" :key="index" class="qa-item">
              <div class="qa-question">{{ index + 1 }}. {{ detail.title }}</div>
              <div class="qa-answer">{{ detail.answer || '未作答' }}</div>
            </div>
          </el-collapse-item>
        </el-collapse>
        <el-alert
          v-if="item.auditRemark"
          type="success"
          :closable="false"
          :title="`医生点评：${item.auditRemark}`"
          style="margin-top: 10px"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { mySurveyAnswers } from '@/api/survey'

const list = ref([])

async function loadData() {
  const res = await mySurveyAnswers()
  list.value = res.data || []
}

onMounted(loadData)
</script>

<style scoped>
.answer-card {
  border: 1px solid #ebeef5;
  border-radius: 10px;
  padding: 16px 18px;
  margin-bottom: 14px;
}

.answer-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.answer-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
}

.answer-time {
  font-size: 12.5px;
  color: #909399;
  margin-top: 4px;
}

.qa-item {
  padding: 8px 0;
  border-bottom: 1px dashed #ebeef5;
}

.qa-item:last-child {
  border-bottom: none;
}

.qa-question {
  font-size: 13.5px;
  color: #1f2d3d;
}

.qa-answer {
  font-size: 13px;
  color: #409eff;
  margin-top: 6px;
}
</style>
