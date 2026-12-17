<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">健康问卷</div>
          <div class="page-subtitle">参与学校健康调查，医生会针对填写结果为你的健康给出建议</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <el-empty v-if="!list.length" description="暂时没有可填写的问卷" />

      <el-row :gutter="16">
        <el-col v-for="item in list" :key="item.id" :md="12" :sm="24">
          <div class="survey-card">
            <div class="survey-head">
              <div class="survey-title">{{ item.title }}</div>
              <el-tag :type="item.answered ? 'success' : 'primary'" size="small" effect="plain">
                {{ item.answered ? '已提交' : '待填写' }}
              </el-tag>
            </div>
            <div class="survey-desc">{{ item.description || '暂无说明' }}</div>
            <div class="survey-meta">
              <span><el-icon><List /></el-icon> {{ item.questionCount }} 道题</span>
              <span><el-icon><Clock /></el-icon> 截止 {{ (item.endTime || '').slice(0, 10) || '长期有效' }}</span>
            </div>
            <el-button
              type="primary"
              :disabled="item.answered"
              style="width: 100%"
              @click="openAnswer(item)"
            >
              {{ item.answered ? '已提交，等待医生审核' : '开始填写' }}
            </el-button>
          </div>
        </el-col>
      </el-row>
    </div>

    <el-dialog v-model="answerVisible" :title="current?.title" width="680px" top="6vh">
      <p class="dialog-desc">{{ current?.description }}</p>
      <el-form label-position="top">
        <div v-for="(question, index) in questions" :key="question.id" class="question-item">
          <div class="question-title">
            <span class="required" v-if="question.required">*</span>
            {{ index + 1 }}. {{ question.title }}
            <el-tag size="small" type="info" effect="plain" style="margin-left: 6px">
              {{ typeText(question.type) }}
            </el-tag>
          </div>
          <el-radio-group v-if="question.type === 1" v-model="answers[question.id]" class="option-group">
            <el-radio v-for="opt in question.options" :key="opt.id" :value="opt.content">
              {{ opt.content }}
            </el-radio>
          </el-radio-group>
          <el-checkbox-group v-else-if="question.type === 2" v-model="answers[question.id]" class="option-group">
            <el-checkbox v-for="opt in question.options" :key="opt.id" :value="opt.content">
              {{ opt.content }}
            </el-checkbox>
          </el-checkbox-group>
          <el-input
            v-else
            v-model="answers[question.id]"
            type="textarea"
            :rows="3"
            placeholder="请输入您的回答"
          />
        </div>
      </el-form>
      <template #footer>
        <el-button @click="answerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">提交问卷</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Clock, List, Refresh } from '@element-plus/icons-vue'
import { publishedQuestionnaires, questionnaireDetail, surveySubmit } from '@/api/survey'

const list = ref([])
const answerVisible = ref(false)
const saving = ref(false)
const current = ref(null)
const questions = ref([])
const answers = reactive({})

function typeText(type) {
  return { 1: '单选', 2: '多选', 3: '简答' }[type] || '单选'
}

async function loadData() {
  const res = await publishedQuestionnaires()
  list.value = res.data || []
}

async function openAnswer(item) {
  const res = await questionnaireDetail(item.id)
  current.value = res.data
  questions.value = res.data.questions || []
  Object.keys(answers).forEach((key) => delete answers[key])
  questions.value.forEach((q) => {
    answers[q.id] = q.type === 2 ? [] : ''
  })
  answerVisible.value = true
}

async function submit() {
  const payload = []
  for (const question of questions.value) {
    const value = answers[question.id]
    const isEmpty = Array.isArray(value) ? value.length === 0 : !String(value || '').trim()
    if (question.required && isEmpty) {
      ElMessage.warning(`请回答第 ${questions.value.indexOf(question) + 1} 题`)
      return
    }
    payload.push({
      questionId: question.id,
      title: question.title,
      answer: Array.isArray(value) ? value.join(',') : value
    })
  }
  saving.value = true
  try {
    await surveySubmit({ questionnaireId: current.value.id, answers: payload })
    ElMessage.success('问卷提交成功')
    answerVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.survey-card {
  border: 1px solid #ebeef5;
  border-radius: 12px;
  padding: 16px 18px;
  margin-bottom: 16px;
  background: #fff;
  transition: all 0.2s;
}

.survey-card:hover {
  box-shadow: 0 8px 22px rgba(31, 71, 136, 0.1);
}

.survey-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.survey-title {
  font-size: 16px;
  font-weight: 600;
  color: #1f2d3d;
}

.survey-desc {
  font-size: 13px;
  color: #6b7c8f;
  line-height: 1.8;
  margin: 10px 0;
  min-height: 46px;
}

.survey-meta {
  display: flex;
  gap: 18px;
  font-size: 12.5px;
  color: #909399;
  margin-bottom: 14px;
}

.survey-meta span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.dialog-desc {
  font-size: 13px;
  color: #6b7c8f;
  background: #f7f9fc;
  padding: 10px 12px;
  border-radius: 8px;
  margin: 0 0 16px;
}

.question-item {
  margin-bottom: 18px;
}

.question-title {
  font-size: 14px;
  font-weight: 500;
  color: #1f2d3d;
  margin-bottom: 10px;
}

.required {
  color: #f56c6c;
  margin-right: 2px;
}

.option-group {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-left: 8px;
}
</style>
