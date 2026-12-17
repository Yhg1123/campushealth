<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">问卷调查管理</div>
          <div class="page-subtitle">设计健康调查问卷，发布后学生可在学生端填写，医生审核回答</div>
        </div>
        <div>
          <el-button :icon="Refresh" @click="loadData">刷新</el-button>
          <el-button type="primary" :icon="Plus" @click="openCreate">新建问卷</el-button>
        </div>
      </div>

      <div class="search-bar">
        <el-input
          v-model="query.keyword"
          placeholder="输入问卷标题搜索"
          clearable
          style="width: 240px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="search">
          <el-option label="已发布" :value="1" />
          <el-option label="已关闭" :value="0" />
        </el-select>
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="title" label="问卷标题" min-width="220" show-overflow-tooltip />
        <el-table-column prop="questionCount" label="题目数" width="90" />
        <el-table-column prop="answerCount" label="回答数" width="90" />
        <el-table-column prop="startTime" label="开始时间" width="165" />
        <el-table-column prop="endTime" label="结束时间" width="165" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '已发布' : '已关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '关闭' : '发布' }}
            </el-button>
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

    <el-dialog
      v-model="editorVisible"
      :title="form.id ? '编辑问卷' : '新建问卷'"
      width="820px"
      top="6vh"
      destroy-on-close
    >
      <el-form label-width="90px">
        <el-form-item label="问卷标题" required>
          <el-input v-model="form.title" placeholder="如：2026 年秋季学生健康状况调查" />
        </el-form-item>
        <el-form-item label="问卷说明">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="开始时间">
              <el-date-picker
                v-model="form.startTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束时间">
              <el-date-picker
                v-model="form.endTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="发布状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option label="立即发布" :value="1" />
                <el-option label="暂不发布" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="回答审核">
              <el-select v-model="form.needAudit" style="width: 100%">
                <el-option label="需要医生审核" :value="1" />
                <el-option label="无需审核" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="question-header">
        <span class="page-title" style="font-size: 15px">题目设置</span>
        <el-button type="primary" plain size="small" :icon="Plus" @click="addQuestion">添加题目</el-button>
      </div>

      <div v-for="(question, qIndex) in form.questions" :key="qIndex" class="question-block">
        <div class="question-row">
          <span class="question-index">{{ qIndex + 1 }}</span>
          <el-input v-model="question.title" placeholder="请输入题目内容" style="flex: 1" />
          <el-select v-model="question.type" style="width: 110px" @change="onTypeChange(question)">
            <el-option label="单选" :value="1" />
            <el-option label="多选" :value="2" />
            <el-option label="简答" :value="3" />
          </el-select>
          <el-checkbox v-model="question.required" :true-value="1" :false-value="0">必答</el-checkbox>
          <el-button link type="danger" :icon="Delete" @click="removeQuestion(qIndex)" />
        </div>

        <div v-if="question.type !== 3" class="option-list">
          <div v-for="(option, oIndex) in question.options" :key="oIndex" class="option-row">
            <el-radio :model-value="null" disabled>{{ alphabet(oIndex) }}</el-radio>
            <el-input v-model="option.content" placeholder="选项内容" size="small" style="flex: 1" />
            <el-button link type="danger" :icon="Close" @click="removeOption(question, oIndex)" />
          </div>
          <el-button link type="primary" :icon="Plus" @click="addOption(question)">添加选项</el-button>
        </div>
      </div>

      <el-empty v-if="!form.questions.length" description="还没有题目，点击「添加题目」开始设计" :image-size="60" />

      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存问卷</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Close, Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  questionnairePage,
  questionnaireDetail,
  questionnaireRemove,
  questionnaireSave,
  questionnaireStatus
} from '@/api/survey'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: null })
const editorVisible = ref(false)
const form = reactive({ id: null, title: '', description: '', startTime: '', endTime: '', status: 1, needAudit: 1, questions: [] })

function alphabet(index) {
  return String.fromCharCode(65 + index)
}

async function loadData() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.status !== null && query.status !== '') params.status = query.status
    const res = await questionnairePage(params)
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

function resetForm() {
  form.id = null
  form.title = ''
  form.description = ''
  form.startTime = ''
  form.endTime = ''
  form.status = 1
  form.needAudit = 1
  form.questions = []
}

function openCreate() {
  resetForm()
  addQuestion()
  editorVisible.value = true
}

async function openEdit(row) {
  const res = await questionnaireDetail(row.id)
  const data = res.data
  form.id = data.id
  form.title = data.title
  form.description = data.description
  form.startTime = data.startTime
  form.endTime = data.endTime
  form.status = data.status
  form.needAudit = data.needAudit
  form.questions = (data.questions || []).map((item) => ({
    title: item.title,
    type: item.type,
    required: item.required,
    options: (item.options || []).map((opt) => ({ content: opt.content }))
  }))
  editorVisible.value = true
}

function addQuestion() {
  form.questions.push({ title: '', type: 1, required: 1, options: [{ content: '' }, { content: '' }] })
}

function removeQuestion(index) {
  form.questions.splice(index, 1)
}

function onTypeChange(question) {
  if (question.type === 3) {
    question.options = []
  } else if (!question.options || question.options.length < 2) {
    question.options = [{ content: '' }, { content: '' }]
  }
}

function addOption(question) {
  question.options.push({ content: '' })
}

function removeOption(question, index) {
  question.options.splice(index, 1)
}

async function submit() {
  if (!form.title) {
    ElMessage.warning('请填写问卷标题')
    return
  }
  if (!form.questions.length) {
    ElMessage.warning('请至少添加一道题目')
    return
  }
  for (const [index, question] of form.questions.entries()) {
    if (!question.title) {
      ElMessage.warning(`第 ${index + 1} 题缺少题目内容`)
      return
    }
    if (question.type !== 3) {
      const options = (question.options || []).filter((opt) => opt.content)
      if (options.length < 2) {
        ElMessage.warning(`第 ${index + 1} 题至少需要两个选项`)
        return
      }
      question.options = options
    }
  }
  saving.value = true
  try {
    await questionnaireSave({ ...form })
    ElMessage.success('问卷已保存')
    editorVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row) {
  const target = row.status === 1 ? 0 : 1
  await questionnaireStatus(row.id, target)
  ElMessage.success(target === 1 ? '问卷已发布' : '问卷已关闭')
  loadData()
}

async function remove(row) {
  await ElMessageBox.confirm('删除问卷将同时删除题目与学生回答，确定继续吗？', '提示', { type: 'warning' })
  await questionnaireRemove(row.id)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.question-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 6px 0 12px;
  padding-top: 12px;
  border-top: 1px dashed #e4e7ed;
}

.question-block {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 12px;
  background: #fafbfd;
}

.question-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.question-index {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #1d4e89;
  color: #fff;
  font-size: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.option-list {
  margin: 10px 0 0 34px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
