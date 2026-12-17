<template>
  <div class="page-container">
    <PageHeader title="数据看板" subtitle="全校健康服务运行概览 · 数据每次进入页面实时同步" icon="DataLine">
      <template #extra>
        <span class="today">{{ today }}</span>
        <el-button :icon="Refresh" :loading="loading" @click="reload(true)">刷新数据</el-button>
      </template>
    </PageHeader>

    <!-- 指标卡 -->
    <div class="stat-grid">
      <StatCard
        label="在校学生"
        :value="data.studentCount || 0"
        unit="人"
        icon="User"
        tone="primary"
        :hint="`健康档案 ${data.recordCount || 0} 份`"
        to="/admin/student"
      />
      <StatCard
        label="在职医生"
        :value="data.doctorCount || 0"
        unit="人"
        icon="UserFilled"
        tone="teal"
        hint="内科 / 心理 / 骨科在线"
        to="/admin/doctor"
      />
      <StatCard
        label="体检预约"
        :value="data.appointmentCount || 0"
        unit="单"
        icon="Calendar"
        tone="warning"
        :hint="`待审核 ${data.pendingAppointment || 0} 单`"
        to="/admin/appointment"
      />
      <StatCard
        label="健康问诊"
        :value="data.consultationCount || 0"
        unit="条"
        icon="ChatDotRound"
        tone="violet"
        :hint="`待接诊 ${data.pendingConsultation || 0} 条`"
        to="/admin/consultation"
      />
    </div>

    <!-- 图表区 -->
    <el-row :gutter="16">
      <el-col :xs="24" :md="8">
        <ChartCard title="健康评级分布" subtitle="按 A/B/C/D 四档统计" :height="252" :loading="loading">
          <div ref="ratingChart" class="chart"></div>
        </ChartCard>
      </el-col>
      <el-col :xs="24" :md="8">
        <ChartCard title="体检预约状态" subtitle="审核与完成情况" :height="252" :loading="loading">
          <div ref="appointmentChart" class="chart"></div>
        </ChartCard>
      </el-col>
      <el-col :xs="24" :md="8">
        <ChartCard title="近 7 天预约趋势" subtitle="每日新增预约量" :height="252" :loading="loading">
          <div ref="trendChart" class="chart"></div>
        </ChartCard>
      </el-col>
    </el-row>

    <!-- 预警与待办 -->
    <el-row :gutter="16">
      <el-col :xs="24" :lg="15">
        <ChartCard title="高风险学生预警" subtitle="由病情预测模型识别，建议及时跟进" :height="286" :loading="loading">
          <template #extra>
            <el-button link type="primary" @click="$router.push('/admin/prediction')">
              查看全部<el-icon class="el-icon--right"><ArrowRight /></el-icon>
            </el-button>
          </template>
          <el-table :data="highRisk" size="small" height="270" empty-text="暂无高风险预警">
            <el-table-column prop="studentName" label="姓名" width="90" />
            <el-table-column prop="college" label="学院" min-width="120" show-overflow-tooltip />
            <el-table-column prop="diseaseName" label="预测病种" min-width="120" show-overflow-tooltip />
            <el-table-column label="风险" width="86">
              <template #default="{ row }">
                <StatusTag kind="risk" :value="row.riskLevel" />
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="预测时间" width="150" />
          </el-table>
        </ChartCard>
      </el-col>
      <el-col :xs="24" :lg="9">
        <div class="todo-card">
          <div class="todo-head">
            <div class="todo-title">待处理事项</div>
            <span class="todo-tip">点击直达对应模块</span>
          </div>
          <div class="todo-list">
            <div
              v-for="item in todos"
              :key="item.label"
              class="todo-item"
              :class="{ zero: !item.count }"
              @click="$router.push(item.path)"
            >
              <span class="todo-icon" :style="{ background: item.bg, color: item.color }">
                <el-icon :size="16"><component :is="item.icon" /></el-icon>
              </span>
              <div class="todo-main">
                <div class="todo-label">{{ item.label }}</div>
                <div class="todo-desc">{{ item.desc }}</div>
              </div>
              <span class="todo-count">{{ item.count }}</span>
              <el-icon class="todo-arrow"><ArrowRight /></el-icon>
            </div>
          </div>
          <div class="todo-foot">
            <el-icon :size="13"><InfoFilled /></el-icon>
            <span>问卷回答审核完成后，学生端「我的问卷」同步可见</span>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 系统信息 -->
    <div class="sys-bar">
      <span class="sys-item"><i class="dot ok"></i>后端服务运行中</span>
      <span class="sys-sep"></span>
      <span class="sys-item">Spring Boot 3.3.4</span>
      <span class="sys-sep"></span>
      <span class="sys-item">Vue 3.5 + Element Plus</span>
      <span class="sys-sep"></span>
      <span class="sys-item">MySQL 8.0 · 16 张业务表</span>
      <span class="sys-end">v1.0.0</span>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { Refresh } from '@element-plus/icons-vue'
import { dashboard } from '@/api/survey'
import { highRiskPredictions } from '@/api/health'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import ChartCard from '@/components/ChartCard.vue'
import StatusTag from '@/components/StatusTag.vue'

const data = ref({})
const highRisk = ref([])
const loading = ref(false)
const ratingChart = ref()
const appointmentChart = ref()
const trendChart = ref()
let charts = []

const today = computed(() => {
  const d = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()]
  return `${d.getFullYear()}/${String(d.getMonth() + 1).padStart(2, '0')}/${String(d.getDate()).padStart(2, '0')} 星期${week}`
})

const todos = computed(() => [
  {
    label: '待审核体检预约',
    desc: '学生提交后需管理员确认',
    count: data.value.pendingAppointment || 0,
    path: '/admin/appointment',
    icon: 'Calendar',
    color: '#d78912',
    bg: '#fdf3e3'
  },
  {
    label: '待接诊健康问诊',
    desc: '按提交时间排队',
    count: data.value.pendingConsultation || 0,
    path: '/admin/consultation',
    icon: 'ChatDotRound',
    color: '#2f7ae5',
    bg: '#eaf2fe'
  },
  {
    label: '待审核问卷回答',
    desc: '医生需给出健康点评',
    count: data.value.pendingSurveyAnswer || 0,
    path: '/admin/survey-answer',
    icon: 'Notebook',
    color: '#17a673',
    bg: '#e7f7f1'
  },
  {
    label: '健康档案总量',
    desc: '含历次体检指标记录',
    count: data.value.recordCount || 0,
    path: '/admin/health-record',
    icon: 'Document',
    color: '#7a63f1',
    bg: '#f0edfe'
  }
])

const RATING_TEXT = { A: 'A 优秀', B: 'B 良好', C: 'C 一般', D: 'D 需关注' }
const AXIS_STYLE = {
  axisLine: { lineStyle: { color: '#e8edf5' } },
  axisTick: { show: false },
  axisLabel: { color: '#8494a9', fontSize: 11 }
}

function renderCharts() {
  charts.forEach((c) => c.dispose())
  charts = []

  if (ratingChart.value) {
    const r = echarts.init(ratingChart.value)
    r.setOption({
      tooltip: { trigger: 'item', formatter: '{b}：{c} 人（{d}%）' },
      legend: { bottom: 0, icon: 'circle', itemWidth: 8, itemHeight: 8, textStyle: { color: '#4a5a72', fontSize: 11 } },
      color: ['#17a673', '#2f7ae5', '#e39a1c', '#e35b5b'],
      series: [
        {
          type: 'pie',
          radius: ['46%', '68%'],
          center: ['50%', '42%'],
          avoidLabelOverlap: true,
          itemStyle: { borderColor: '#fff', borderWidth: 2 },
          label: { show: false },
          emphasis: { label: { show: false }, scaleSize: 6 },
          data: (data.value.ratingDistribution || []).map((item) => ({
            name: RATING_TEXT[item.name] || item.name,
            value: item.value
          }))
        }
      ]
    })
    charts.push(r)
  }

  if (appointmentChart.value) {
    const a = echarts.init(appointmentChart.value)
    a.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 38, right: 16, top: 24, bottom: 26 },
      xAxis: { type: 'category', data: (data.value.appointmentDistribution || []).map((i) => i.name), ...AXIS_STYLE },
      yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f0f3f8' } }, ...AXIS_STYLE },
      series: [
        {
          type: 'bar',
          barWidth: '44%',
          itemStyle: {
            borderRadius: [6, 6, 0, 0],
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: '#4a95f2' },
              { offset: 1, color: '#bcd8f9' }
            ])
          },
          data: (data.value.appointmentDistribution || []).map((i) => i.value)
        }
      ]
    })
    charts.push(a)
  }

  if (trendChart.value) {
    const t = echarts.init(trendChart.value)
    t.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 38, right: 16, top: 24, bottom: 26 },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: (data.value.appointmentTrend || []).map((i) => i.date),
        ...AXIS_STYLE
      },
      yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f0f3f8' } }, ...AXIS_STYLE },
      series: [
        {
          type: 'line',
          smooth: true,
          showSymbol: false,
          lineStyle: { width: 2.4, color: '#17a673' },
          itemStyle: { color: '#17a673' },
          areaStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: 'rgba(23,166,115,0.26)' },
              { offset: 1, color: 'rgba(23,166,115,0.02)' }
            ])
          },
          data: (data.value.appointmentTrend || []).map((i) => i.value)
        }
      ]
    })
    charts.push(t)
  }
}

function resize() {
  charts.forEach((c) => c.resize())
}

async function reload(force = false) {
  loading.value = true
  try {
    const [res, risk] = await Promise.all([dashboard(force === true), highRiskPredictions()])
    data.value = res.data || {}
    highRisk.value = risk.data || []
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await reload()
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  charts.forEach((c) => c.dispose())
})
</script>

<style scoped>
.today {
  font-size: 12.5px;
  color: var(--text-3);
  margin-right: 4px;
}

.chart {
  width: 100%;
  height: 100%;
}

.todo-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
  padding: 16px 18px 14px;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.todo-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 12px;
}

.todo-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text-1);
  display: flex;
  align-items: center;
  gap: 8px;
}

.todo-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: linear-gradient(180deg, #4a95f2, #1d5fbe);
}

.todo-tip {
  font-size: 12px;
  color: var(--text-3);
}

.todo-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 1;
}

.todo-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px 12px;
  border-radius: 10px;
  background: #f8fafd;
  border: 1px solid transparent;
  cursor: pointer;
  transition: all 0.18s ease;
}

.todo-item:hover {
  background: #f2f7ff;
  border-color: #dbe8fa;
  transform: translateX(2px);
}

.todo-icon {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}

.todo-main {
  flex: 1;
  min-width: 0;
}

.todo-label {
  font-size: 13.5px;
  color: var(--text-1);
  font-weight: 500;
}

.todo-desc {
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 2px;
}

.todo-count {
  font-size: 19px;
  font-weight: 700;
  color: var(--brand-600);
  font-variant-numeric: tabular-nums;
}

.todo-item.zero .todo-count {
  color: #c2cbd9;
}

.todo-arrow {
  color: #c2cbd9;
  font-size: 12px;
}

.todo-foot {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--line);
  font-size: 11.5px;
  color: var(--text-3);
  display: flex;
  align-items: center;
  gap: 6px;
}

.sys-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  padding: 10px 16px;
  border-radius: var(--radius);
  background: #fff;
  border: 1px solid var(--line);
  color: var(--text-3);
  font-size: 12px;
}

.sys-item {
  display: flex;
  align-items: center;
  gap: 6px;
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

.dot.ok {
  background: #17a673;
  box-shadow: 0 0 0 3px rgba(23, 166, 115, 0.16);
}

.sys-sep {
  width: 1px;
  height: 11px;
  background: var(--line-strong);
}

.sys-end {
  margin-left: auto;
  color: #a8b5c7;
}

@media (max-width: 768px) {
  .today {
    display: none;
  }
}
</style>
