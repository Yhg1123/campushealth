<script setup>
// 【前端】【记录详情】在侧边抽屉中展示选中记录，关闭后保留原列表上下文。
import {ref,onMounted,onUnmounted,nextTick} from 'vue'
import UiIcon from './UiIcon.vue'
defineProps({title:String,subtitle:String})
const emit=defineEmits(['close']),panel=ref(null)
let previous,overflow
onMounted(async()=>{previous=document.activeElement;overflow=document.body.style.overflow;document.body.style.overflow='hidden';await nextTick();panel.value?.focus()})
onUnmounted(()=>{document.body.style.overflow=overflow;previous?.focus?.()})
function keys(event){if(event.key==='Escape'){event.stopPropagation();emit('close')}if(event.key==='Tab'){const items=[...panel.value.querySelectorAll('button,a[href],select,input,textarea,summary')].filter(e=>!e.disabled);if(!items.length){event.preventDefault();return}const first=items[0],last=items.at(-1);if(event.shiftKey&&(document.activeElement===first||document.activeElement===panel.value)){last.focus();event.preventDefault()}else if(!event.shiftKey&&document.activeElement===last){first.focus();event.preventDefault()}}}
</script>
<template><Teleport to="body"><div class="record-drawer-backdrop" @click.self="$emit('close')"><section ref="panel" class="record-drawer" role="dialog" aria-modal="true" :aria-label="title" tabindex="-1" @keydown="keys"><header><div><h2>{{title}}</h2><p v-if="subtitle">{{subtitle}}</p></div><button class="icon-button" aria-label="关闭详情" @click="$emit('close')"><UiIcon name="close"/></button></header><div class="record-drawer-body"><slot/></div><footer v-if="$slots.actions"><slot name="actions"/></footer></section></div></Teleport></template>
