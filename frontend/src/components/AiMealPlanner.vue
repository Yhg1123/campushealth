<script setup>
// 【前端】【健康食谱】学生主动选择偏好后生成三餐，结果仅在当前页面保留。
import {ref,nextTick} from 'vue'
import {aiStatus,generateMealPlan} from '../store'
import UiIcon from './UiIcon.vue'
import RecordDrawer from './RecordDrawer.vue'

// 【前端】【AI食谱】选择用餐场景、口味和要避开的食材，仅发送本次选择。
const scenes=['校园食堂','自己做饭'], tastes=['家常','清淡','微辣']
const foods=['牛奶','鸡蛋','花生','坚果','大豆','小麦','鱼虾','猪肉','牛羊肉']
const labels={breakfast:'早餐',lunch:'午餐',dinner:'晚餐'}
const open=ref(false), busy=ref(false), error=ref(''), meals=ref(null), panel=ref(null)
const scene=ref(scenes[0]),taste=ref(tastes[0]),avoid=ref([])
async function top(){
 await nextTick()
 panel.value?.closest('.record-drawer-body')?.scrollTo({top:0})
 panel.value?.focus({preventScroll:true})
}
function edit(){meals.value=null;error.value='';top()}
// 【前端】【AI 定制三餐】生成早餐、午餐、晚餐，失败时保留上一次成功的搭配。
async function generate(){
 if(busy.value||!aiStatus.configured)return
 busy.value=true;error.value=''
 try{meals.value=await generateMealPlan({scene:scene.value,taste:taste.value,avoid:[...avoid.value]})}
 catch(e){error.value=e.message||'生成失败，请稍后再试。'}
 finally{busy.value=false;top()}
}
</script>
<template>
 <button type="button" class="meal-trigger" @click="open=true"><UiIcon name="sparkles" :size="17"/>AI 定制三餐</button>
 <RecordDrawer v-if="open" title="AI 定制三餐" subtitle="一人份 · 早餐、午餐和晚餐" @close="open=false">
  <div ref="panel" class="meal-planner" tabindex="-1" :aria-busy="busy">
   <p v-if="error" role="alert" class="meal-error">{{error}}<span v-if="meals"> 仍显示上一次生成的食谱。</span></p>
   <template v-if="!meals">
    <div class="meal-choices">
     <fieldset :disabled="busy"><legend>今天在哪儿吃？</legend><div>
      <label v-for="v in scenes" :key="v"><input v-model="scene" type="radio" name="meal-scene" :value="v"><span>{{v}}</span></label>
     </div></fieldset>
     <fieldset :disabled="busy"><legend>喜欢什么口味？</legend><div>
      <label v-for="v in tastes" :key="v"><input v-model="taste" type="radio" name="meal-taste" :value="v"><span>{{v}}</span></label>
     </div></fieldset>
     <fieldset :disabled="busy"><legend>想避开哪些食材？<small>可多选</small></legend><div>
      <label v-for="v in foods" :key="v"><input v-model="avoid" type="checkbox" :value="v"><span>{{v}}</span></label>
     </div></fieldset>
    </div>
    <p v-if="aiStatus.configured" class="meal-info">点击生成后，只将以上选择发送给 DeepSeek，不包含健康档案、问卷或问诊记录。</p>
    <p v-else class="meal-info">AI 服务暂未配置。关闭后可查看页面上的图文食谱。</p>
   </template>
   <template v-else>
    <div class="meal-summary"><UiIcon name="leaf" :size="18"/>{{scene}} · {{taste}}<span v-if="avoid.length">已选忌口 {{avoid.join('、')}}</span></div>
    <article v-for="(label,key) in labels" :key="key" :aria-label="label">
     <h3><span>{{label}}</span>{{meals[key].name}}</h3>
     <ul><li v-for="(item,i) in meals[key].ingredients" :key="i">{{item}}</li></ul>
     <strong>{{scene==='校园食堂'?'食堂点餐':'制作步骤'}}</strong>
     <ol><li v-for="(step,i) in meals[key].steps" :key="i">{{step}}</li></ol>
    </article>
   </template>
   <p class="meal-info">AI 食谱仅供日常搭配参考，不能保证排除过敏原。如有食物过敏，请核实配料、调味品和加工环境。</p>
   <p v-if="busy" role="status" class="meal-info">正在搭配三餐，可以先收起窗口，稍后在本页查看。</p>
  </div>
  <template #actions>
   <button v-if="meals" class="btn" type="button" :disabled="busy" @click="edit">调整偏好</button>
   <button v-else class="btn" type="button" @click="open=false">收起</button>
   <button class="btn meal-generate" type="button" :disabled="busy||!aiStatus.configured" @click="generate"><UiIcon name="sparkles" :size="16"/>{{busy?'生成中…':meals?'换一份':'生成三餐'}}</button>
  </template>
 </RecordDrawer>
</template>
<style scoped>
.meal-trigger,.btn.meal-generate{display:inline-flex;align-items:center;justify-content:center;gap:7px;padding:11px 16px;border:1px solid #315e43;border-radius:10px;background:#315e43;color:white;font-size:14px;white-space:nowrap;cursor:pointer}
.meal-trigger:hover,.btn.meal-generate:enabled:hover{background:#234c34;color:white}
.meal-generate:disabled{opacity:.6;cursor:wait}
.meal-planner{outline:none;color:#253f30;overflow-wrap:anywhere}
.meal-choices,.meal-planner article{padding:21px;background:#fff;border:1px solid #e0e9df;border-radius:15px}
fieldset{border:0;padding:0;margin:0;min-width:0}
fieldset+fieldset{margin-top:24px}
legend,.meal-planner h3{padding:0;margin:0 0 13px;font-size:16px;font-weight:650}
legend small{margin-left:8px;color:#657768;font-size:12px;font-weight:400}
fieldset div,.meal-planner ul,.meal-summary{display:flex;flex-wrap:wrap;gap:9px;align-items:center}
label{cursor:pointer;position:relative}
input{position:absolute;opacity:0;inset:0;width:100%;height:100%;cursor:pointer}
label span{display:block;border-radius:9px;padding:10px 17px;border:1px solid #d9e2dc;color:#495b50;font-size:14px}
input:checked+span{color:#235631;background:#eaf4e5;border-color:#67926b;font-weight:600}
input:focus-visible+span{outline:2px solid #2459ac;outline-offset:2px}
.meal-info,.meal-error{font-size:13px;line-height:1.7;color:#5c6c65;margin:13px 2px 0}
.meal-error{margin:0 0 14px;color:#973521}
.meal-summary{font-weight:600;font-size:15px}
.meal-summary span{font-size:13px;font-weight:400}
.meal-planner article{margin-top:14px;font-size:14px;line-height:1.7}
.meal-planner h3 span{font-size:13px;display:inline-block;margin-right:10px;border-radius:6px;padding:2px 9px;background:#e9f4e5;color:#315e43}
.meal-planner ul{padding:0;list-style:none;margin:0 0 12px}
.meal-planner ul li{background:#f4f6f2;color:#43564c;border-radius:7px;padding:4px 9px;font-size:13px}
.meal-planner ol{padding-left:20px;margin:4px 0 0;color:#42554a}
@media(max-width:600px){.meal-choices,.meal-planner article{padding:15px}label span{padding:10px 13px}.meal-trigger{width:100%}}
</style>
