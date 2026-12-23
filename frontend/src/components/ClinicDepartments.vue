<script setup>
// 【前端】【科室管理】管理校内科室与院外合作机构的服务信息。
import {ref,computed} from 'vue'
import UiIcon from './UiIcon.vue'
import TableAction from './TableAction.vue'
import StatusTag from './StatusTag.vue'
import {state,navigate} from '../store'
defineEmits(['edit','toggle'])
const kind=defineModel('kind',{type:String,required:true})
const search=ref('')
const rows=computed(()=>state.hospitals.filter(h=>(h.kind||'campus')===kind.value&&(!search.value||[h.name,h.description,h.address].join(' ').includes(search.value))))
// 【前端】【校医院科室】校内按接诊科室统计医生，院外按聘用来源关联医生。
const doctors=id=>state.users.filter(u=>u.role==='医生'&&(kind.value==='campus'?u.enabled&&u.hospitalId===id:u.externalHospitalId===id||u.hospitalId===id))
</script>
<template><div class="clinic-directory"><section class="panel"><div class="tabs"><button :class="{active:kind==='campus'}" @click="kind='campus'">校医院科室</button><button :class="{active:kind==='external'}" @click="kind='external'">院外协作机构</button></div><div class="filters"><label class="filter-field grow">{{kind==='campus'?'查找科室':'查找协作机构'}}<div class="search-input"><UiIcon name="search" :size="16"/><input v-model="search" :aria-label="kind==='campus'?'查找科室':'查找协作机构'" placeholder="搜索名称、服务或地点"/></div></label></div></section>
 <p class="section-explanation">{{kind==='campus'?'面向同一校园提供服务。科室与医生、检查项目、开放排班相互关联。':'院外机构可关联外聘医生，也可用于转诊建议，不向学生开放直接预约。外聘医生在校内科室排班。'}}</p>
 <div class="clinic-card-grid"><article v-for="h in rows" :key="h.id" class="panel clinic-card" :data-clinic-id="h.id"><div class="clinic-card-top"><span class="soft-icon blue"><UiIcon name="hospital" :size="23"/></span><StatusTag :value="h.enabled?'启用':'停用'"/></div><h2>{{h.name}}</h2><p class="clinic-description">{{h.description||(kind==='campus'?'校内健康服务科室。具体服务项目和到场安排见开放排班。':'院外进一步就诊的协作机构。')}}</p><dl><div><dt>服务地点</dt><dd>{{h.address}}</dd></div><div><dt>服务时间</dt><dd>{{h.hours}}</dd></div><div><dt>联系方式</dt><dd>{{h.phone}}</dd></div></dl><div class="clinic-staff"><span>{{kind==='campus'?'服务医生':'外聘医生'}}</span><strong>{{doctors(h.id).map(u=>u.name).join('、')||'尚未分配'}}</strong><TableAction @click="navigate('doctors',{hospital:h.id})" icon="users">管理医生</TableAction></div><div class="clinic-card-actions"><button v-if="kind==='campus'" class="btn btn-soft btn-small" @click="navigate('schedules',{hospital:h.id})">查看排班</button><TableAction @click="$emit('edit',h)" icon="edit" tone="neutral">编辑资料</TableAction><TableAction @click="$emit('toggle',h)" :icon="h.enabled?'close':'check'" :tone="h.enabled?'danger':'neutral'">{{h.enabled?'停用':'启用'}}</TableAction></div></article></div><section v-if="!rows.length" class="panel empty-state"><UiIcon name="hospital" :size="34"/><h3>暂无匹配的{{kind==='campus'?'科室':'机构'}}</h3><p>可调整搜索条件，或新增需要维护的资料。</p></section></div></template>
