<script setup>
import {computed,ref} from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import {state,currentUser,routeQuery,navigate,userName,aiStatus,explainAssessment,openForm,confirmAction} from '../store'
const emit=defineEmits(['consult'])
const historyKind=ref('all'),selectedId=ref(''),activeDimensionId=ref(''),portraitTilt=ref({x:0,y:0})
const entries=computed(()=>state.assessments.filter(a=>a.studentId===currentUser.value.id).sort((a,b)=>Number(!!a.isSimulated)-Number(!!b.isSimulated)||b.date.localeCompare(a.date)||(b.reviewedAt||'').localeCompare(a.reviewedAt||'')||b.id.localeCompare(a.id)))
const selected=computed(()=>routeQuery.value.assessment?entries.value.find(a=>a.id===routeQuery.value.assessment):entries.value.find(a=>a.id===selectedId.value)||entries.value[0])
const history=computed(()=>entries.value.filter(a=>historyKind.value==='all'||(historyKind.value==='simulated'?a.isSimulated:!a.isSimulated)))
const mySubmissions=computed(()=>state.submissions.filter(s=>s.studentId===currentUser.value.id))
const pending=computed(()=>mySubmissions.value.filter(s=>!s.isSimulated&&s.status==='待审核'&&s.surveySnapshot?.assessmentEnabled))
const returned=computed(()=>mySubmissions.value.find(s=>!s.isSimulated&&s.status==='已退回'&&s.surveySnapshot?.assessmentEnabled))
const available=computed(()=>state.surveys.find(s=>s.status==='已发布'&&s.assessmentMethod==='campus-lifestyle-v1'&&s.start<=state.serverDate&&s.end>=state.serverDate&&!mySubmissions.value.some(v=>v.surveyId===s.id&&!v.isSimulated&&['待审核','已通过'].includes(v.status))))
const dimensions=computed(()=>selected.value?.dimensions||[])
const incomplete=computed(()=>selected.value?.score==null||dimensions.value.some(d=>d.score==null))
const priorities=computed(()=>dimensions.value.filter(d=>d.score==null||d.score<80).sort((a,b)=>(a.score??-1)-(b.score??-1)))
const seriesKey=a=>`${a.surveySnapshot?.seriesCode||a.surveySnapshot?.title||a.rule}:${a.ruleSnapshot?.scoringMethod||'legacy'}:${JSON.stringify((a.questionSnapshot||[]).filter(q=>q.scoring).map(q=>[q.id,q.options,q.scoring]))}`
const trend=computed(()=>selected.value?entries.value.filter(a=>!!a.isSimulated===!!selected.value.isSimulated&&seriesKey(a)===seriesKey(selected.value)&&a.score!=null).sort((a,b)=>a.date.localeCompare(b.date)||a.id.localeCompare(b.id)).slice(-8):[])
const scoreColor=computed(()=>selected.value?.score==null?'#91a1b9':selected.value.score>=80?'#279b83':selected.value.score>=60?'#3475ef':'#d69931')
const source=computed(()=>mySubmissions.value.find(s=>s.id===selected.value?.submissionId))
function choose(a){selectedId.value=a.id;navigate('assessments',{assessment:a.id})}
function fillSurvey(){navigate('surveys',available.value?{survey:available.value.id}:{})}
function consult(){emit('consult',{subject:'生活习惯评估与后续服务咨询',content:'希望了解生活习惯评估的含义，并咨询适合自己的作息、活动与后续服务安排。'})}
function focusDimension(id){activeDimensionId.value=id;document.querySelector(`[data-dimension="${id}"]`)?.scrollIntoView({behavior:'smooth',block:'center'})}
function tiltPortrait(event){if(event.pointerType==='touch'||window.matchMedia('(prefers-reduced-motion: reduce)').matches)return;const rect=event.currentTarget.getBoundingClientRect();portraitTilt.value={x:-((event.clientY-rect.top)/rect.height-.5)*9,y:((event.clientX-rect.left)/rect.width-.5)*13}}
function resetPortraitTilt(){portraitTilt.value={x:0,y:0}}
function aiExplain(){const a=selected.value;if(!a)return;confirmAction('AI辅助解读',`${a.isSimulated?'当前记录为系统预置内容，不代表你的真实健康情况。':''}将本次保存的问卷和评估发给DeepSeek生成参考解释，系统会移除姓名与账号等身份信息。`,async()=>{const result=await explainAssessment(a);openForm({title:'AI评估解读 · 参考内容',description:result.text,submitText:'知道了',onSubmit:()=>{}});return false},'生成解读')}
</script>
<template>
 <div class="risk-dashboard">
  <div v-if="pending.length" class="assessment-pending"><span class="soft-icon amber"><UiIcon name="clock"/></span><div><strong>{{pending.length}}份健康问卷正在等待审核</strong><p>由指定医生核对后生成评估；下方结果不会提前使用尚未审核的回答。</p></div><button class="btn btn-small" @click="navigate('surveys',{submission:pending[0].id})">查看审核进度</button></div>
  <div v-if="returned" class="assessment-pending"><UiIcon name="info"/><div><strong>有一份问卷需要补充</strong><p>{{returned.comment}}</p></div><button class="btn btn-small" @click="navigate('surveys',{submission:returned.id})">查看修改意见</button></div>
  <template v-if="selected">
   <div v-if="selected.isSimulated" class="simulation-banner"><UiIcon name="info" :size="20"/><p><strong>系统预置评估记录，不代表你的真实健康情况</strong>这条记录用于展示维度、建议和历史变化。你可填写自己的问卷，经医生审核后查看个人结果。</p><button v-if="available" class="btn btn-small" @click="fillSurvey">填写我的问卷</button></div>
   <section class="panel assessment-hero" aria-label="生活习惯评估概览"><div class="assessment-score"><div class="assessment-ring" :style="{background:`conic-gradient(${scoreColor} ${selected.score??0}%,#eaf0f9 0)`}"><div><strong>{{selected.score??'—'}}</strong><span>生活习惯参考分</span></div></div><p>0–100分 · 分值越高习惯越稳定</p></div><div class="assessment-summary"><div class="assessment-heading"><span class="guide-eyebrow">MY HEALTH INSIGHTS</span><StatusTag :value="selected.isSimulated?'预置记录':selected.status"/></div><h2>{{selected.level}}</h2><p>{{incomplete?'部分资料尚未补充完整，未生成综合分值。建议先补齐问卷信息，再与医生沟通。':dimensions.length?(priorities.length?`本次建议优先关注${priorities.slice(0,2).map(d=>d.label).join('、')}，从适合自己的一项小调整开始。`:'本次填写反映的生活习惯较稳定，可以继续保持并定期回顾。'):selected.risk}}</p><div class="assessment-source"><span><UiIcon name="calendar" :size="15"/>{{selected.date}}</span><span>{{selected.surveySnapshot?.title||'历史健康问卷'}} · V{{selected.surveySnapshot?.version||'—'}}</span><span>{{selected.isSimulated?'系统预置记录':'审核医生：'+userName(selected.reviewerId)}}</span></div><div class="assessment-actions"><button class="btn btn-primary" @click="navigate('surveys',{submission:selected.submissionId})">查看原始问卷<UiIcon name="arrow" :size="15"/></button><button class="btn" @click="consult">咨询医生</button><button v-if="aiStatus.configured" class="link-button" @click="aiExplain">AI辅助解读</button></div></div><aside v-if="dimensions.length" class="assessment-portrait" aria-label="生活方式画像"><div class="portrait-heading"><div><span>3D HEALTH PROFILE</span><h3>生活方式画像</h3></div><UiIcon name="pulse" :size="18"/></div><div class="portrait-stage" :style="{'--portrait-tilt-x':portraitTilt.x+'deg','--portrait-tilt-y':portraitTilt.y+'deg'}" @pointermove="tiltPortrait" @pointerleave="resetPortraitTilt"><span class="portrait-orbit portrait-orbit-one"></span><span class="portrait-orbit portrait-orbit-two"></span><span class="portrait-glow"></span><img src="/images/health-profile-portrait-v1.png" alt="中性三维人物画像插图，可随鼠标轻微转动，仅用于展示生活习惯维度"/></div><div class="portrait-dimensions"><button v-for="d in dimensions" :key="d.id" :class="{active:activeDimensionId===d.id}" :aria-pressed="activeDimensionId===d.id" @click="focusDimension(d.id)"><span :class="'portrait-dot '+d.id"></span><span>{{d.label}}</span><strong>{{d.score??'—'}}</strong></button></div><p class="portrait-note">依据问卷信息整理 · 不用于疾病诊断</p></aside></section>
   <section v-if="dimensions.length" class="dimension-grid" aria-label="四维生活习惯评估"><article v-for="d in dimensions" :id="'dimension-'+d.id" :key="d.id" class="panel dimension-card" :class="{highlighted:activeDimensionId===d.id}" :data-dimension="d.id"><div><span class="soft-icon" :class="d.score>=80?'':d.score>=60?'blue':'amber'"><UiIcon :name="{sleep:'clock',activity:'pulse',nutrition:'leaf',recovery:'heart'}[d.id]" :size="20"/></span><StatusTag :value="d.level"/></div><h3>{{d.label}}</h3><strong>{{d.score??'—'}}<small>/100</small></strong><div class="dimension-track"><span :style="{width:(d.score??0)+'%',background:d.score>=80?'#279b83':d.score>=60?'#3475ef':'#d69931'}"></span></div><p>{{d.advice}}</p><details><summary>查看评分依据</summary><div v-for="e in d.evidence" :key="e.questionId" class="dimension-evidence"><strong>{{e.title}}</strong><p>{{e.answer}} · {{e.score}}分</p></div></details></article></section>
   <div v-else class="notice"><UiIcon name="info" :size="17"/><p>这条历史评估未保存四维指标，保留原有分值与说明。填写新的四维问卷后可查看各维度结果。</p></div>
   <div class="assessment-columns"><section class="panel"><div class="panel-head"><div><h2>接下来可以怎么做</h2><p>按本次回答的关注点选择适合自己的行动</p></div><UiIcon name="leaf" :size="20"/></div><div class="panel-body"><article v-for="(d,i) in priorities.slice(0,3)" :key="d.id" class="assessment-action"><span>{{String(i+1).padStart(2,'0')}}</span><div><h3>{{d.label}}<small>{{d.score??'—'}}分 · {{d.level}}</small></h3><p>{{d.score==null?'请先补充这一维度的问卷信息，再与医生讨论。':d.advice}}</p></div></article><p v-if="!priorities.length" class="front-note">{{dimensions.length?'保持已有的规律，从一项容易做到的小目标开始，定期回顾变化。':selected.risk}}</p><div class="assessment-help"><UiIcon name="chat" :size="18"/><p>如果持续不适或困扰影响日常生活，可以联系医生了解后续服务。</p><button class="link-button" @click="consult">联系医生</button></div></div></section>
    <section class="panel assessment-trend"><div class="panel-head"><div><h2>{{selected.isSimulated?'历史变化':'我的评估变化'}}</h2><p>仅比较同一问卷系列、相同评分配置及相同来源的数据</p></div><span class="table-count">{{trend.length}}次</span></div><div class="panel-body"><div v-if="trend.length" class="assessment-trend-bars" role="group" aria-label="评估历史分值"><button v-for="a in trend" :key="a.id" :class="{selected:a.id===selected.id}" :aria-label="`查看${a.date}评估，${a.score}分，${a.isSimulated?'预置记录':'本人填写'}`" @click="choose(a)"><strong>{{a.score}}</strong><span class="assessment-bar-space"><span :style="{height:Math.max(3,a.score)+'%'}"></span></span><time>{{a.date.slice(5)}}</time><small>V{{a.surveySnapshot?.version||'—'}}</small></button></div><p v-else class="front-note">暂时没有可比较的记录；资料不足的评估不会当作0分展示。</p><p class="assessment-trend-note">{{selected.isSimulated?'当前选择的是系统预置记录，不代表实际改善效果。':'分值反映每次自述的生活习惯，不能推断疾病发生概率。'}}</p></div></section></div>
   <section class="panel assessment-explanation"><div class="panel-head"><div><h2>评估依据与说明</h2><p>{{selected.rule}}</p></div><UiIcon name="shield" :size="19"/></div><div class="panel-body"><p>{{selected.explanation}}</p><div v-if="dimensions.length" class="assessment-rule-notes"><span>四维各占25%</span><span>80–100：习惯较稳定</span><span>60–79：建议调整</span><span>0–59：优先关注</span></div><p class="front-note">本项目的题目、选项分值及分档为自定参考规则，未经临床验证，不是疾病风险概率，也不能代替诊断。公开健康资料仅作为一般生活方式信息来源。</p><section class="assessment-reference-visual" role="group" aria-label="公开健康资料中的一般生活方式建议">
 <div class="reference-visual-heading"><div><span class="guide-eyebrow">DAILY HEALTH GUIDE</span><h3>日常生活参考</h3><p>把常用建议直接放在这里，方便对照查看</p></div><span class="reference-source-chip">CDC · WHO</span></div>
 <div class="reference-visual-grid">
  <article class="reference-card sleep-reference">
   <div class="reference-card-heading"><span class="reference-icon"><UiIcon name="clock" :size="18"/></span><span>睡眠</span><small>CDC · 18–60岁</small></div>
   <div class="reference-stat"><strong>7<span>小时</span><b>+</b></strong><span>每晚建议时长</span></div>
   <div class="reference-meter" role="img" aria-label="成人每晚睡眠建议为7小时或以上"><span class="reference-meter-fill"></span><i></i></div>
   <div class="reference-meter-labels"><span>0</span><strong>7小时</strong><span>10小时</span></div>
   <p>成年人每晚睡眠建议随年龄而变化。</p>
  </article>
  <article class="reference-card activity-reference">
   <div class="reference-card-heading"><span class="reference-icon"><UiIcon name="pulse" :size="18"/></span><span>身体活动</span><small>WHO · 成人</small></div>
   <div class="reference-stat"><strong>150–300<span>分钟</span></strong><span>中等强度有氧 / 周</span></div>
   <div class="activity-meter" role="img" aria-label="每周150到300分钟中等强度有氧活动建议"><span></span><i></i></div>
   <div class="reference-meter-labels"><span>0</span><strong>建议范围</strong><span>300分钟</span></div>
   <p>也可选择高强度活动折算；每周安排至少2天力量活动。</p>
  </article>
  <article class="reference-card nutrition-reference">
   <div class="reference-card-heading"><span class="reference-icon"><UiIcon name="leaf" :size="18"/></span><span>健康饮食</span><small>WHO · 适龄人群</small></div>
   <div class="diet-visual"><div class="diet-plate" role="img" aria-label="蔬菜和水果摄入量图示"><span></span><span></span><span></span><span></span></div><div class="diet-stat"><strong>400<small>g+</small></strong><span>蔬菜水果 / 日</span></div></div>
   <div class="diet-salt"><span>食盐参考上限</span><strong>&lt; 5g <small>/ 日</small></strong></div>
   <p>鼓励多样化饮食；具体需要因个人情况而异。</p>
  </article>
 </div>
 <p class="reference-visual-note">以上为CDC与WHO公开的一般健康建议，仅作生活方式参考，不参与本项目评分。</p>
</section><small class="assessment-provenance">来源提交：{{selected.submissionId}}<span v-if="source?.reviewedAt"> · {{selected.isSimulated?'系统预置':'医生审核'}}：{{source.reviewedAt}}</span></small></div></section>
  </template>
  <section v-else class="panel assessment-empty"><span class="soft-icon blue"><UiIcon name="chart" :size="28"/></span><h2>{{routeQuery.assessment?'未找到可查看的评估':'先了解自己，再安排下一步'}}</h2><p>{{routeQuery.assessment?'这条记录不存在或不在你的授权范围内。':pending.length?'你的问卷已提交，请等待指定医生审核。':'完成健康问卷，经医生核对后，在这里查看各维度结果、依据和建议。'}}</p><button class="btn btn-primary" @click="fillSurvey">{{pending.length?'查看健康问卷':'填写健康问卷'}}</button></section>
  <section class="panel assessment-history"><div class="panel-head"><div><h2>历史评估记录</h2><p>可选择任意一条记录查看当时的答案与规则</p></div><label class="filter-field">记录来源<select v-model="historyKind" aria-label="评估记录来源"><option value="all">全部记录</option><option value="real">本人真实填写</option><option value="simulated">预置记录</option></select></label></div><div class="table-wrap"><table><thead><tr><th>评估日期</th><th>问卷 / 版本</th><th>分值</th><th>关注程度</th><th>记录来源</th><th>操作</th></tr></thead><tbody><tr v-for="a in history" :key="a.id" :data-assessment-id="a.id" :class="{selected:selected?.id===a.id}"><td>{{a.date}}</td><td>{{a.surveySnapshot?.title||'历史问卷'}}<small>V{{a.surveySnapshot?.version||'—'}}</small></td><td><strong>{{a.score??'—'}}</strong></td><td><StatusTag :value="a.level"/></td><td><span v-if="a.isSimulated" class="simulation-pill">预置记录</span><span v-else>本人填写 · 已审核</span></td><td><button class="link-button" @click="choose(a)">查看详情</button></td></tr></tbody></table></div><div v-if="!history.length" class="empty-state"><p>暂无此类评估记录。</p></div></section>
 </div>
</template>
