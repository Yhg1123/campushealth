<script setup>
import { computed, watch } from 'vue'
import UiIcon from './UiIcon.vue'
const props=defineProps({total:Number,page:{type:Number,default:1},size:{type:Number,default:6}})
const emit=defineEmits(['update:page'])
const pages=computed(()=>Math.max(1,Math.ceil(props.total/props.size)))
watch(pages,n=>{if(props.page>n)emit('update:page',n)})
</script>
<template><div class="table-foot"><span>共 {{total}} 条记录<span v-if="total">，每页 {{size}} 条</span></span><div class="pagination"><button :disabled="page<=1" aria-label="上一页" @click="emit('update:page',page-1)"><UiIcon name="chevron" :size="13" style="transform:rotate(180deg)"/></button><button v-for="n in pages" :key="n" :class="{active:page===n}" :aria-label="`第${n}页`" @click="emit('update:page',n)">{{n}}</button><button :disabled="page>=pages" aria-label="下一页" @click="emit('update:page',page+1)"><UiIcon name="chevron" :size="13"/></button></div></div></template>
