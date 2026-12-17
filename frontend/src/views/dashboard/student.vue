<template>
  <div class="page-container home">
    <!-- 问候区 -->
    <section class="hero">
      <div class="hero-deco deco-1"></div>
      <div class="hero-deco deco-2"></div>
      <div class="hero-left">
        <div class="hero-greet">{{ greeting }}，{{ user?.name }}</div>
        <div class="hero-sub">{{ today }} · 今天也要照顾好自己</div>
        <div class="hero-chips">
          <span v-if="profile.studentNo" class="chip">学号 {{ profile.studentNo }}</span>
          <span v-if="profile.college" class="chip">{{ profile.college }}</span>
          <span v-if="profile.major" class="chip">{{ profile.major }}</span>
          <span class="chip" :class="rating ? 'chip-ok' : 'chip-tip'">
            {{ rating ? `健康评级 ${rating.level} 级` : '尚未生成健康评级' }}
          </span>
        </div>
        <div class="hero-actions">
          <el-button type="primary" :icon="Calendar" @click="$router.push('/student/appointment')">
            预约体检
          </el-button>
          <el-button class="ghost-btn" :icon="FirstAidKit" @click="$router.push('/student/prediction')">
            症状自测
          </el-button>
        </div>
      </div>
      <div class="hero-right">
        <div v-if="rating" class="hero-rating">
          <div class="ring" :style="{ background: levelColor(rating.level) }">
            <span class="ring-level">{{ rating.level }}</span>
            <span class="ring-score">{{ rating.score }} 分</span>
          </div>
          <div class="ring-caption">最近评级 · {{ (rating.createTime || '').slice(0, 10) || '—' }}</div>
        </div>
        <div v-else class="hero-rating empty">
          <el-icon :size="26"><TrendCharts /></el-icon>
          <span>完成一次体检即可生成评级</span>
        </div>
      </div>
    </section>

    <!-- 指标卡 -->
    <div class="stat-grid">
      <StatCard label="体检预约" :value="stat.appointmentCount || 0" unit="次" icon="Calendar" tone="primary" hint="查看预约与审核进度" to="/student/appointment" />
      <StatCard label="健康问诊" :value="stat.consultationCount || 0" unit="条" icon="ChatDotRound" tone="violet" hint="与校医院医生在线沟通" to="/student/consultation" />
      <StatCard label="健康档案" :value="stat.recordCount || 0" unit="份" icon="Document" tone="success" hint="历次体检指标留存" to="/student/health-record" />
      <StatCard label="问卷作答" :value="stat.answerCount || 0" unit="份" icon="Notebook" tone="warning" hint="查看医生点评结果" to="/student/my-survey" />
    </div>

    <!-- 轮播 + 服务入口 -->
    <el-row :gutter="16" class="row-block">
      <el-col :xs="24" :lg="16">
        <HeroCarousel :items="slides" />
      </el-col>
      <el-col :xs="24" :lg="8">
        <ServiceGrid :items="serviceEntries" />
      </el-col>
    </el-row>

    <!-- 校园健康活动 + 健康建议 / 我的预约 -->
    <el-row :gutter="16" class="row-block">
      <el-col :xs="24" :lg="16">
        <ActivityCards
          :items="activities"
          :signed="signed"
          :loading-id="joiningId"
          @join="signup"
          @detail="openActivity"
        />
      </el-col>
      <el-col :xs="24" :lg="8">
        <div class="side-stack">
          <div class="advice-card">
            <div class="advice-head">
              <div class="advice-title">健康建议</div>
              <span class="advice-badge" :style="{ background: rating ? levelSoft(rating.level) : '#eef2f7' }">
                {{ rating ? `${rating.level} 级` : '待评级' }}
              </span>
            </div>
            <p v-if="rating?.suggestion" class="advice-text">{{ rating.suggestion }}</p>
            <p v-else class="advice-text muted">完成体检后，校医院会依据体检指标生成健康评级与改善建议。</p>

            <ul class="advice-tips">
              <li><i>01</i>每周累计 150 分钟中等强度运动，久坐每小时起身活动 5 分钟。</li>
              <li><i>02</i>保证 23:00 前入睡，睡眠时长 7–8 小时，睡前减少屏幕使用。</li>
              <li><i>03</i>情绪持续低落超过两周，建议预约心理科医生做一次评估。</li>
            </ul>
            <div class="advice-foot">
              <span>评级时间：{{ rating?.createTime || '—' }}</span>
              <el-button link type="primary" @click="$router.push('/student/health-record')">查看档案</el-button>
            </div>
          </div>

          <div class="appoint-card">
            <div class="quick-title">我的预约</div>
            <div v-if="appointments.length" class="appoint-list">
              <div v-for="item in appointments" :key="item.id" class="appoint-item" @click="$router.push('/student/appointment')">
                <div class="appoint-main">
                  <div class="appoint-name">{{ item.checkupTypeName || '体检套餐' }}</div>
                  <div class="appoint-meta">{{ item.appointmentDate }} · {{ item.timeSlot || '待安排' }}</div>
                </div>
                <StatusTag kind="appointment" :value="item.status" />
              </div>
            </div>
            <div v-else class="appoint-empty">
              <span>还没有预约记录</span>
              <el-button link type="primary" @click="$router.push('/student/appointment')">去预约</el-button>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 最近体检指标 + 快捷入口 -->
    <el-row :gutter="16" class="row-block">
      <el-col :xs="24" :lg="16">
        <div class="metrics-card">
          <div class="page-header">
            <div>
              <div class="page-title">最近一次体检指标</div>
              <div class="page-subtitle">
                {{ latestRecord ? `体检日期 ${latestRecord.checkupDate || '—'} · ${latestRecord.hospitalName || '校医院'}` : '暂无体检记录' }}
              </div>
            </div>
            <el-button v-if="latestRecord" link type="primary" @click="$router.push('/student/health-record')">
              全部档案<el-icon class="el-icon--right"><ArrowRight /></el-icon>
            </el-button>
          </div>

          <div v-if="metrics.length" class="metric-list">
            <div v-for="m in metrics" :key="m.key" class="metric">
              <div class="metric-top">
                <span class="metric-label">{{ m.label }}</span>
                <span class="metric-value" :class="{ warn: !m.ok }">
                  {{ m.text }}<em>{{ m.unit }}</em>
                </span>
              </div>
              <div class="metric-bar">
                <div class="metric-fill" :class="{ warn: !m.ok }" :style="{ width: m.percent + '%' }"></div>
              </div>
              <div class="metric-range">参考范围 {{ m.range }}</div>
            </div>
          </div>
          <el-empty v-else description="还没有体检记录，预约一次体检即可生成指标" :image-size="76" />

          <div v-if="latestRecord" class="metric-extra">
            <span><i>血压</i>{{ latestRecord.bloodPressure || '—' }}</span>
            <span><i>身高 / 体重</i>{{ latestRecord.height ?? '—' }} cm / {{ latestRecord.weight ?? '—' }} kg</span>
            <span><i>过敏史</i>{{ latestRecord.allergy || '无' }}</span>
          </div>
        </div>
      </el-col>

      <el-col :xs="24" :lg="8">
        <div class="quick-card">
          <div class="quick-title">常用快捷操作</div>
          <div class="quick-grid">
            <div v-for="item in quicks" :key="item.title" class="quick-item" @click="$router.push(item.path)">
              <span class="quick-icon" :style="{ background: item.bg, color: item.color }">
                <el-icon :size="17"><component :is="item.icon" /></el-icon>
              </span>
              <span>{{ item.title }}</span>
            </div>
          </div>
          <div class="quick-tip">
            <el-icon :size="14"><InfoFilled /></el-icon>
            <span>体检前一天清淡饮食、避免熬夜，当日空腹 8 小时以上。</span>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 健康宣传 -->
    <ArticleWall :items="articles" @select="openArticle" />

    <div class="tips-bar">
      <el-icon :size="15"><InfoFilled /></el-icon>
      <span>体检前请空腹 8 小时以上并携带学生证；问卷提交后由医生审核，结果可在「我的问卷」查看；出现高热、剧烈疼痛等症状请直接前往校医院就诊。</span>
    </div>

    <!-- 活动详情 -->
    <el-dialog v-model="activityVisible" :title="currentActivity?.title || '活动详情'" width="520px" align-center>
      <div v-if="currentActivity" class="act-detail">
        <div class="act-detail-head">
          <span class="act-tag" :style="{ color: activityTone.color, background: activityTone.bg }">{{ currentActivity.tag }}</span>
          <span v-if="currentActivity.hot" class="act-hot">报名火热</span>
          <span class="act-detail-quota">已报名 {{ currentActivity.joined }} / {{ currentActivity.capacity }}</span>
        </div>
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="活动时间">
            {{ currentActivity.date }} {{ currentActivity.time }}
          </el-descriptions-item>
          <el-descriptions-item label="活动地点">{{ currentActivity.place }}</el-descriptions-item>
          <el-descriptions-item label="活动说明">{{ currentActivity.desc }}</el-descriptions-item>
        </el-descriptions>
        <p class="act-detail-tip">报名后请留意校医院短信与站内通知，如无法参加请提前一天取消。</p>
      </div>
      <template #footer>
        <el-button @click="activityVisible = false">关闭</el-button>
        <el-button
          type="primary"
          :disabled="currentActivity && signed.includes(currentActivity.id)"
          :loading="joiningId === currentActivity?.id"
          @click="signup(currentActivity)"
        >
          {{ currentActivity && signed.includes(currentActivity.id) ? '已报名' : '我要报名' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 宣传详情 -->
    <el-dialog v-model="articleVisible" :title="currentArticle?.category || '健康宣传'" width="600px" align-center>
      <div v-if="currentArticle" class="article-detail">
        <h3 class="article-detail-title">{{ currentArticle.title }}</h3>
        <div class="article-detail-meta">{{ currentArticle.minutes }} 分钟读完 · 校医院健康科普</div>
        <p v-for="(para, index) in currentArticle.content" :key="index" class="article-para">{{ para }}</p>
        <div class="article-tips">
          <div class="article-tips-title">可以立刻做的三件小事</div>
          <ul>
            <li v-for="(tip, index) in currentArticle.tips" :key="index">{{ tip }}</li>
          </ul>
        </div>
      </div>
      <template #footer>
        <el-button type="primary" @click="articleVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Calendar, FirstAidKit } from '@element-plus/icons-vue'
import { bannerList } from '@/api/basic'
import { latestRating, myRecords } from '@/api/health'
import { appointmentPage } from '@/api/service'
import { studentDashboard } from '@/api/survey'
import { getProfile } from '@/api/user'
import { getUser } from '@/utils/auth'
import StatCard from '@/components/StatCard.vue'
import StatusTag from '@/components/StatusTag.vue'
import HeroCarousel from '@/components/campus/HeroCarousel.vue'
import ServiceGrid from '@/components/campus/ServiceGrid.vue'
import ActivityCards from '@/components/campus/ActivityCards.vue'
import ArticleWall from '@/components/campus/ArticleWall.vue'
import { activities, articles, fallbackSlides, serviceEntries, toneMap } from '@/data/campus'

const router = useRouter()
const user = getUser()
const banners = ref([])
const profile = ref({})
const rating = ref(null)
const latestRecord = ref(null)
const appointments = ref([])
const stat = ref({})

const signed = ref([])
const joiningId = ref('')
const activityVisible = ref(false)
const currentActivity = ref(null)
const articleVisible = ref(false)
const currentArticle = ref(null)

const SIGNED_KEY = 'campus_signed_activities'

const today = computed(() => {
  const d = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()]
  return `${d.getFullYear()} 年 ${d.getMonth() + 1} 月 ${d.getDate()} 日 星期${week}`
})

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

/** 接口有数据用接口，否则用本地兜底轮播，保证首页始终有内容 */
const slides = computed(() => {
  const list = (banners.value || []).filter((item) => item && item.imageUrl)
  if (list.length) return list.slice(0, 5)
  return fallbackSlides
})

const quicks = [
  { title: '预约体检', path: '/student/appointment', icon: 'Calendar', color: '#2f7ae5', bg: '#eaf2fe' },
  { title: '在线问诊', path: '/student/consultation', icon: 'ChatDotRound', color: '#7a63f1', bg: '#f0edfe' },
  { title: '查看档案', path: '/student/health-record', icon: 'Document', color: '#17a673', bg: '#e7f7f1' },
  { title: '填写问卷', path: '/student/survey', icon: 'EditPen', color: '#d78912', bg: '#fdf3e3' }
]

const activityTone = computed(() => toneMap[currentActivity.value?.tone] || toneMap.primary)

function levelColor(level) {
  return (
    {
      A: 'linear-gradient(135deg, #17a673, #5fd3a9)',
      B: 'linear-gradient(135deg, #2f7ae5, #7ab3f5)',
      C: 'linear-gradient(135deg, #e39a1c, #f3cb7d)',
      D: 'linear-gradient(135deg, #e35b5b, #f29a9a)'
    }[level] || 'linear-gradient(135deg, #8d99ab, #c3cbd8)'
  )
}

function levelSoft(level) {
  return (
    {
      A: '#e7f7f1',
      B: '#eaf2fe',
      C: '#fdf3e3',
      D: '#fdecec'
    }[level] || '#eef2f7'
  )
}

const metrics = computed(() => {
  const r = latestRecord.value
  if (!r) return []
  const defs = [
    { key: 'bmi', label: 'BMI 体重指数', value: r.bmi, min: 14, max: 30, unit: '', range: '18.5 – 24.0', ok: (v) => v >= 18.5 && v <= 24 },
    { key: 'heartRate', label: '静息心率', value: r.heartRate, min: 40, max: 140, unit: ' 次/分', range: '60 – 100 次/分', ok: (v) => v >= 60 && v <= 100 },
    { key: 'bloodSugar', label: '空腹血糖', value: r.bloodSugar, min: 2, max: 12, unit: ' mmol/L', range: '3.9 – 6.1 mmol/L', ok: (v) => v >= 3.9 && v <= 6.1 },
    { key: 'vision', label: '左眼视力', value: r.visionLeft, min: 3.5, max: 5.3, unit: '', range: '≥ 5.0', ok: (v) => v >= 5.0 }
  ]
  return defs
    .filter((d) => d.value !== null && d.value !== undefined && d.value !== '')
    .map((d) => {
      const v = Number(d.value)
      const percent = Math.max(6, Math.min(100, ((v - d.min) / (d.max - d.min)) * 100))
      const text = d.key === 'vision' ? v.toFixed(1) : d.value
      return { ...d, percent, text, ok: d.ok(v) }
    })
})

function openActivity(item) {
  currentActivity.value = item
  activityVisible.value = true
}

function openArticle(item) {
  currentArticle.value = item
  articleVisible.value = true
}

async function signup(item) {
  if (!item || signed.value.includes(item.id)) return
  joiningId.value = item.id
  try {
    await new Promise((resolve) => setTimeout(resolve, 520))
    signed.value = [...signed.value, item.id]
    localStorage.setItem(SIGNED_KEY, JSON.stringify(signed.value))
    ElMessage.success(`已提交「${item.title}」报名，请留意校医院通知`)
    activityVisible.value = false
  } finally {
    joiningId.value = ''
  }
}

onMounted(async () => {
  try {
    signed.value = JSON.parse(localStorage.getItem(SIGNED_KEY) || '[]')
  } catch {
    signed.value = []
  }

  getProfile()
    .then((res) => {
      profile.value = res.data || {}
    })
    .catch(() => {})

  try {
    const [b, r, records, s, ap] = await Promise.all([
      bannerList(),
      latestRating(),
      myRecords(),
      studentDashboard(),
      appointmentPage({ pageNum: 1, pageSize: 5 })
    ])
    banners.value = b.data || []
    rating.value = r.data
    latestRecord.value = (records.data || [])[0] || null
    stat.value = s.data || {}
    appointments.value = (ap.data?.records || []).slice(0, 3)
  } catch {
    // 单个接口异常时页面仍可用：轮播回退本地素材，其余区块显示空态
  }
})
</script>

<style scoped>
.row-block {
  margin-bottom: 0;
}

/* ---------------- 问候区 ---------------- */
.hero {
  position: relative;
  overflow: hidden;
  border-radius: var(--radius-lg);
  padding: 26px 30px;
  color: #fff;
  background: linear-gradient(118deg, #12375f 0%, #1d5f9e 52%, #2f7ae5 100%);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  box-shadow: 0 14px 34px rgba(18, 55, 95, 0.24);
}

.hero-deco {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.deco-1 {
  width: 300px;
  height: 300px;
  right: -80px;
  top: -140px;
  background: radial-gradient(circle, rgba(255, 255, 255, 0.18), transparent 68%);
}

.deco-2 {
  width: 220px;
  height: 220px;
  right: 160px;
  bottom: -150px;
  background: radial-gradient(circle, rgba(140, 200, 255, 0.22), transparent 70%);
}

.hero-left {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.hero-greet {
  font-size: 23px;
  font-weight: 600;
  letter-spacing: 0.4px;
}

.hero-sub {
  font-size: 13px;
  opacity: 0.82;
  margin-top: 7px;
}

.hero-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}

.chip {
  padding: 4px 10px;
  border-radius: 20px;
  font-size: 12px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.16);
  color: #eaf3ff;
}

.chip-ok {
  background: rgba(95, 211, 169, 0.22);
  border-color: rgba(95, 211, 169, 0.4);
  color: #d6fbee;
}

.chip-tip {
  background: rgba(255, 214, 138, 0.18);
  border-color: rgba(255, 214, 138, 0.36);
  color: #ffefd0;
}

.hero-actions {
  margin-top: 18px;
  display: flex;
  gap: 10px;
}

.ghost-btn {
  background: rgba(255, 255, 255, 0.14);
  border-color: rgba(255, 255, 255, 0.28);
  color: #fff;
}

.ghost-btn:hover {
  background: rgba(255, 255, 255, 0.24);
  border-color: rgba(255, 255, 255, 0.4);
  color: #fff;
}

.hero-right {
  position: relative;
  z-index: 1;
  flex: none;
  text-align: center;
}

.hero-rating .ring {
  width: 118px;
  height: 118px;
  border-radius: 50%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #fff;
  box-shadow: 0 12px 26px rgba(6, 26, 51, 0.3), inset 0 0 0 6px rgba(255, 255, 255, 0.14);
}

.ring-level {
  font-size: 32px;
  font-weight: 700;
  line-height: 1;
}

.ring-score {
  font-size: 12px;
  opacity: 0.94;
  margin-top: 6px;
}

.ring-caption {
  font-size: 11.5px;
  color: rgba(234, 243, 255, 0.78);
  margin-top: 9px;
}

.hero-rating.empty {
  width: 150px;
  padding: 18px 10px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.12);
  border: 1px dashed rgba(255, 255, 255, 0.3);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  font-size: 11.5px;
  line-height: 1.6;
  color: rgba(255, 255, 255, 0.86);
}

/* ---------------- 右侧栏卡片 ---------------- */
.side-stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
  height: 100%;
}

.advice-card,
.appoint-card,
.quick-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 16px 18px;
}

.advice-card {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.advice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.advice-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text-1);
  display: flex;
  align-items: center;
  gap: 8px;
}

.advice-title::before,
.quick-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: linear-gradient(180deg, var(--brand-400), var(--brand-700));
}

.advice-badge {
  font-size: 11.5px;
  padding: 3px 9px;
  border-radius: 20px;
  color: #3d6b57;
}

.advice-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.9;
  color: var(--text-2);
  flex: 1;
  white-space: pre-wrap;
}

.advice-text.muted {
  color: var(--text-3);
}

.advice-tips {
  list-style: none;
  margin: 16px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.advice-tips li {
  display: flex;
  gap: 8px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-2);
}

.advice-tips i {
  font-style: normal;
  flex: none;
  font-size: 10.5px;
  color: var(--brand-600);
  background: var(--brand-100);
  border-radius: 5px;
  height: 18px;
  min-width: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-top: 2px;
}

.advice-foot {
  margin-top: 14px;
  padding-top: 10px;
  border-top: 1px dashed var(--line);
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11.5px;
  color: var(--text-3);
}

.quick-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-1);
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.appoint-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.appoint-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8fafd;
  cursor: pointer;
  transition: background 0.18s ease;
}

.appoint-item:hover {
  background: #f2f7ff;
}

.appoint-main {
  min-width: 0;
}

.appoint-name {
  font-size: 13px;
  color: var(--text-1);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 150px;
}

.appoint-meta {
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 3px;
}

.appoint-empty {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12.5px;
  color: var(--text-3);
  padding: 6px 2px;
}

/* ---------------- 快捷入口 ---------------- */
.quick-card {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10px;
}

.quick-item {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 12px;
  border-radius: 11px;
  background: #f8fafd;
  cursor: pointer;
  font-size: 13px;
  color: var(--text-2);
  transition: all 0.18s ease;
  border: 1px solid transparent;
}

.quick-item:hover {
  background: #f2f7ff;
  border-color: #dbe8fa;
  color: var(--brand-600);
  transform: translateY(-1px);
}

.quick-icon {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}

.quick-tip {
  margin-top: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f0f6ff;
  border: 1px solid #dceafc;
  color: #4a6b96;
  font-size: 12px;
  line-height: 1.7;
  display: flex;
  gap: 7px;
  align-items: flex-start;
}

/* ---------------- 体检指标 ---------------- */
.metrics-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 16px 18px;
  height: 100%;
}

.metric-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px 26px;
}

.metric-top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 8px;
}

.metric-label {
  font-size: 13px;
  color: var(--text-2);
}

.metric-value {
  font-size: 17px;
  font-weight: 600;
  color: var(--text-1);
  font-variant-numeric: tabular-nums;
}

.metric-value em {
  font-style: normal;
  font-size: 11.5px;
  font-weight: 400;
  color: var(--text-3);
}

.metric-value.warn {
  color: #d78912;
}

.metric-bar {
  height: 7px;
  border-radius: 8px;
  background: #eef2f8;
  overflow: hidden;
}

.metric-fill {
  height: 100%;
  border-radius: 8px;
  background: linear-gradient(90deg, #5fd3a9, #17a673);
  transition: width 0.6s ease;
}

.metric-fill.warn {
  background: linear-gradient(90deg, #f3cb7d, #e39a1c);
}

.metric-range {
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 6px;
}

.metric-extra {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px dashed var(--line);
  display: flex;
  flex-wrap: wrap;
  gap: 26px;
  font-size: 12.5px;
  color: var(--text-1);
}

.metric-extra i {
  font-style: normal;
  color: var(--text-3);
  margin-right: 7px;
}

/* ---------------- 底部提示 ---------------- */
.tips-bar {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 12px 16px;
  border-radius: var(--radius);
  background: #f0f6ff;
  border: 1px solid #dceafc;
  color: #4a6b96;
  font-size: 12.5px;
  line-height: 1.75;
}

/* ---------------- 弹窗 ---------------- */
.act-detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.act-tag {
  font-size: 11.5px;
  padding: 3px 9px;
  border-radius: 20px;
}

.act-hot {
  font-size: 11.5px;
  color: #d78912;
  background: #fdf3e3;
  border-radius: 20px;
  padding: 3px 9px;
}

.act-detail-quota {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.act-detail-tip {
  margin: 14px 0 0;
  font-size: 12px;
  color: var(--text-3);
  line-height: 1.7;
}

.article-detail-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  color: var(--text-1);
  line-height: 1.45;
}

.article-detail-meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-3);
}

.article-para {
  margin: 14px 0 0;
  font-size: 13.5px;
  line-height: 1.9;
  color: var(--text-2);
}

.article-tips {
  margin-top: 18px;
  padding: 14px 16px;
  border-radius: var(--radius);
  background: #f4f9ff;
  border: 1px solid #dceafc;
}

.article-tips-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--brand-700);
}

.article-tips ul {
  margin: 8px 0 0;
  padding-left: 18px;
  color: var(--text-2);
  font-size: 12.5px;
  line-height: 1.9;
}

@media (max-width: 992px) {
  .hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }

  .hero-right {
    align-self: flex-start;
  }

  .metric-list {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 640px) {
  .hero-greet {
    font-size: 19px;
  }

  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
