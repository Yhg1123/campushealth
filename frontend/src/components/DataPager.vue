<script setup>
// 【前端】【列表分页】在各业务列表中切换页码并显示当前数据范围。
import { computed, watch } from 'vue'
import UiIcon from './UiIcon.vue'
// 【前端】功能模块 · 前端表单与数据展示组件优化
const props=defineProps({total:Number,page:{type:Number,default:1},size:{type:Number,default:6}})
const emit=defineEmits(['update:page'])
const pages=computed(()=>Math.max(1,Math.ceil(props.total/props.size)))
const visiblePages=computed(()=>{
 const selected=[...new Set([1,props.page-1,props.page,props.page+1,pages.value])].filter(n=>n>=1&&n<=pages.value).sort((a,b)=>a-b)
 const result=[]
 for(const n of selected){const previous=result.at(-1);if(typeof previous==='number'&&n-previous===2)result.push(previous+1);else if(typeof previous==='number'&&n-previous>2)result.push(`gap-${n}`);result.push(n)}
 return result
})
watch(pages,n=>{if(props.page>n)emit('update:page',n)})
</script>
<template><div class="table-foot"><span>共 {{total}} 条记录<span v-if="total">，每页 {{size}} 条</span></span><div class="pagination"><button :disabled="page<=1" aria-label="上一页" @click="emit('update:page',page-1)"><UiIcon name="chevron" :size="13" style="transform:rotate(180deg)"/></button><template v-for="n in visiblePages" :key="n"><button v-if="typeof n==='number'" :class="{active:page===n}" :aria-label="`第${n}页`" :aria-current="page===n?'page':undefined" @click="emit('update:page',n)">{{n}}</button><span v-else class="pagination-gap" aria-hidden="true">…</span></template><button :disabled="page>=pages" aria-label="下一页" @click="emit('update:page',page+1)"><UiIcon name="chevron" :size="13"/></button></div></div></template>
