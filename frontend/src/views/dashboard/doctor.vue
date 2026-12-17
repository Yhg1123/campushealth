<template>
  <div class="page-container">
    <PageHeader
      title="医生工作台"
      :subtitle="`${today} · 当前有 ${pending.length} 条待接诊、${answers.length} 份问卷待审核`"
      icon="FirstAidKit"
    >
      <template #extra>
        <el-button :icon="Refresh" :loading="loading" @click="loadAll">刷新</el-button>
        <el-button type="primary" :icon="ChatLineSquare" @click="$router.push('/doctor/consultation')">
          进入问诊台
        </el-button>
      </template>
    </PageHeader>

    <div class="stat-grid">
      <StatCard label="待接诊问诊" :value="pending.length" unit="条" icon="Bell" tone="warning" hint="按提交时间排队，请优先处理紧急" />
      <StatCard label="进行中问诊" :value="ongoing.length" unit="条" icon="ChatLineSquare" tone="primary" hint="需要持续回复学生的问题" to="/doctor/consultation" />
      <StatCard label="待审核问卷" :value="answers.length" unit="份" icon="Notebook" tone="violet" hint="审核后学生可见点评" to="/doctor/survey-answer" />
      <StatCard label="已完成问诊" :value="finishedTotal" unit="条" icon="CircleCheck" tone="success" hint="累计完成并给出诊断" />
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="15">
        <div class="panel">
          <div class="panel-head">
            <div>
              <div class="panel-title">待接诊队列</div>
              <div class="panel-sub">学生提交后进入队列，接诊后可在问诊台持续沟通</div>
            </div>
            <el-button link type="primary" @click="$router.push('/doctor/consultation')">
              全部<el-icon class="el-icon--right"><ArrowRight /></el-icon>
            </el-button>
          </div>
          <el-table v-loading="loading" :data="pending" size="small" empty-text="暂无待接诊问诊">
            <el-table-column prop="studentName" label="学生" width="88" />
            <el-table-column prop="title" label="问诊标题" min-width="140" show-overflow-tooltip />
            <el-table-column label="程度" width="82">
              <template #default="{ row }">
                <el-tag :type="severityType(row.severity)" size="small" effect="light" round>
                  {{ row.severity || '一般' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="提交时间" width="150" />
            <el-table-column label="操作" width="86" align="center">
              <template #default="{ row }">
                <el-button link type="primary" :loading="accepting === row.id" @click="handleAccept(row)">
                  接诊
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>

      <el-col :xs="24" :lg="9">
        <div class="panel side-panel">
          <div class="panel-head">
            <div>
              <div class="panel-title">进行中的问诊</div>
              <div class="panel-sub">点击进入会话继续回复</div>
            </div>
          </div>
          <div v-if="ongoing.length" class="ongoing-list">
            <div v-for="item in ongoing" :key="item.id" class="ongoing-item" @click="$router.push('/doctor/consultation')">
              <span class="ongoing-dot"></span>
              <div class="ongoing-main">
                <div class="ongoing-title">{{ item.title }}</div>
                <div class="ongoing-meta">{{ item.studentName }} · {{ item.createTime }}</div>
              </div>
              <el-icon class="ongoing-arrow"><ArrowRight /></el-icon>
            </div>
          </div>
          <el-empty v-else description="暂无进行中的问诊" :image-size="80" />

          <div class="tip-box">
            <el-icon :size="14"><InfoFilled /></el-icon>
            <span>接诊后请及时回复并给出诊断结论，完成问诊后记录会归档至学生健康档案。</span>
          </div>
        </div>
      </el-col>
    </el-row>

    <div class="panel">
      <div class="panel-head">
        <div>
          <div class="panel-title">问卷回答待审核</div>
          <div class="panel-sub">学生提交的心理与生活方式问卷需要医生给出点评</div>
        </div>
        <el-button type="primary" plain @click="$router.push('/doctor/survey-answer')">去审核</el-button>
      </div>
      <el-table v-loading="loading" :data="answers" size="small" empty-text="暂无待审核的问卷回答">
        <el-table-column prop="studentName" label="学生" width="110" />
        <el-table-column prop="questionnaireTitle" label="问卷名称" min-width="200" show-overflow-tooltip />
        <el-table-column prop="createTime" label="提交时间" width="170" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag kind="answer" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center">
          <template #default>
            <el-button link type="primary" @click="$router.push('/doctor/survey-answer')">查看点评</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ChatLineSquare, Refresh } from '@element-plus/icons-vue'
import { consultationAccept, consultationPage } from '@/api/service'
import { surveyAnswerPage } from '@/api/survey'
import { getUser } from '@/utils/auth'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import StatusTag from '@/components/StatusTag.vue'

const user = getUser()
const pending = ref([])
const ongoing = ref([])
const answers = ref([])
const finishedTotal = ref(0)
const loading = ref(false)
const accepting = ref(null)

const today = computed(() => {
  const d = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()]
  return `${d.getFullYear()} 年 ${d.getMonth() + 1} 月 ${d.getDate()} 日 星期${week}`
})

function severityType(severity) {
  if (severity === '紧急') return 'danger'
  if (severity === '较重') return 'warning'
  return 'info'
}

async function loadAll() {
  loading.value = true
  try {
    const [p, o, a, f] = await Promise.all([
      consultationPage({ pageNum: 1, pageSize: 10, status: 0 }),
      consultationPage({ pageNum: 1, pageSize: 10, status: 1, doctorId: user?.id }),
      surveyAnswerPage({ pageNum: 1, pageSize: 10, status: 0 }),
      consultationPage({ pageNum: 1, pageSize: 1, status: 2 })
    ])
    pending.value = p.data?.records || []
    ongoing.value = o.data?.records || []
    answers.value = a.data?.records || []
    finishedTotal.value = f.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function handleAccept(row) {
  accepting.value = row.id
  try {
    await consultationAccept(row.id)
    ElMessage.success(`已接诊 ${row.studentName} 的问诊`)
    await loadAll()
  } finally {
    accepting.value = null
  }
}

onMounted(loadAll)
</script>

<style scoped>
.panel {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
  padding: 16px 18px;
  height: 100%;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.panel-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text-1);
  display: flex;
  align-items: center;
  gap: 8px;
}

.panel-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: linear-gradient(180deg, #4a95f2, #1d5fbe);
}

.panel-sub {
  font-size: 12px;
  color: var(--text-3);
  margin-top: 5px;
  padding-left: 11px;
}

.side-panel {
  display: flex;
  flex-direction: column;
}

.ongoing-list {
  display: flex;
  flex-direction: column;
  gap: 9px;
  flex: 1;
}

.ongoing-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border-radius: 10px;
  background: #f8fafd;
  border: 1px solid transparent;
  cursor: pointer;
  transition: all 0.18s ease;
}

.ongoing-item:hover {
  background: #f2f7ff;
  border-color: #dbe8fa;
  transform: translateX(2px);
}

.ongoing-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #2f7ae5;
  box-shadow: 0 0 0 4px rgba(47, 122, 229, 0.14);
  flex: none;
}

.ongoing-main {
  flex: 1;
  min-width: 0;
}

.ongoing-title {
  font-size: 13.5px;
  color: var(--text-1);
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ongoing-meta {
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 4px;
}

.ongoing-arrow {
  color: #c2cbd9;
  font-size: 12px;
}

.tip-box {
  margin-top: 14px;
  padding: 10px 12px;
  border-radius: 9px;
  background: #f0f6ff;
  border: 1px solid #dceafc;
  color: #4a6b96;
  font-size: 11.5px;
  line-height: 1.7;
  display: flex;
  gap: 6px;
  align-items: flex-start;
}
</style>
