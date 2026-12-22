<script setup>
// 【前端】【活动海报】展开单条校园活动，展示活动说明与相关信息。
import RecordDrawer from './RecordDrawer.vue'
defineProps({poster:Object})
defineEmits(['close','action'])
</script>
<template>
 <RecordDrawer :title="poster.title" :subtitle="poster.targetLabel" @close="$emit('close')">
  <div class="poster-detail"><img v-if="poster.imageUrl" :src="poster.imageUrl" :alt="poster.title"/><p v-if="poster.subtitle" class="poster-lead">{{poster.subtitle}}</p><p v-if="poster.content" class="poster-copy">{{poster.content}}</p><p v-if="poster.startsOn||poster.endsOn" class="poster-dates">展示日期：{{poster.startsOn||'即日起'}} 至 {{poster.endsOn||'长期有效'}}</p></div>
  <template v-if="poster.kind!=='notice'" #actions><button class="btn btn-primary" @click="$emit('action',poster)">{{poster.actionText||'查看活动'}}</button></template>
 </RecordDrawer>
</template>
<style scoped>
.poster-detail img{display:block;width:100%;height:auto;border-radius:10px}.poster-lead{font-size:16px;color:#294965;line-height:1.8;margin:22px 0 15px}.poster-copy{white-space:pre-wrap;overflow-wrap:anywhere;line-height:1.9;color:#56718e;font-size:14px}.poster-dates{border-top:1px solid #e7edf5;padding-top:18px;margin-top:22px;color:#8b9bb0;font-size:12px}
</style>
