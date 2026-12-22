<script setup>
// 【前端】【在线问诊】从体检报告发起咨询，附带本次报告的关联信息。
import { computed } from 'vue'
import UiIcon from './UiIcon.vue'
import { navigate, state } from '../store'
import { isArchivedReport, reportVisit } from '../report-consultation.mjs'

const props = defineProps({ record: { type: Object, required: true } })
const emit = defineEmits(['consult'])
const visit = computed(() => reportVisit(props.record, state.consultations))
const active = computed(() => visit.value && visit.value.status !== '已结束')
</script>

<template>
  <section v-if="isArchivedReport(record, state.appointments)" class="report-next" aria-label="体检后续问诊">
    <div>
      <strong v-if="active">这份报告已关联问诊 · {{ visit.status }}</strong>
      <strong v-else-if="visit">本次报告问诊已结束</strong>
      <strong v-else>{{ record.values?.recommendConsultation ? '体检医生建议问诊' : '对这份报告有疑问？' }}</strong>
      <p v-if="!visit">报告已存入档案。需要医生解读时，可选择带上这份报告发起问诊。</p>
      <p v-else>{{ active ? '可以在原会话中补充问题。' : '可回顾医生的回复和病历摘要。' }}</p>
    </div>
    <div class="report-actions">
      <button v-if="visit" type="button" class="btn btn-soft" @click="navigate('consultations',{consultation:visit.id})">
        {{ active ? '继续问诊' : '查看问诊记录' }}<UiIcon name="arrow" :size="15"/>
      </button>
      <button v-if="!active" type="button" class="btn" :class="{'btn-primary':!visit}" @click="emit('consult')">
        <UiIcon name="chat" :size="16"/>{{ visit ? '再次带报告问诊' : '带报告问诊' }}
      </button>
    </div>
  </section>
</template>

<style scoped>
.report-next{display:flex;gap:14px;align-items:center;justify-content:space-between;flex-wrap:wrap;margin-top:16px;padding:16px;background:#f2f7ff;border:1px solid #dbe8ff;border-radius:12px}
.report-next>div:first-child{flex:1 1 230px}
.report-next strong{font-size:15px;color:#194580}
.report-next p{margin:5px 0 0;color:#506985;font-size:13px;line-height:1.65}
.report-actions{display:flex;flex-wrap:wrap;gap:8px}
@media(max-width:640px){.report-actions{width:100%}.report-actions button{flex:1 1 135px;min-height:44px}}
</style>
