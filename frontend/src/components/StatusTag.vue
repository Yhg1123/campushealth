<script setup>
// 【前端】【状态展示】将业务状态映射为统一的文字标签和颜色。
import {computed} from 'vue'
const props=defineProps({ value: String })
const label=computed(()=>props.value==='模拟已归档'?'已归档':props.value)
const colors={待复核:'amber',建议复诊:'amber',暂不需要复诊:'green',未到检:'amber',已改期:'blue',已过期:'gray',已拒绝:'red',已到场:'green',待确认:'amber',已确认:'blue',已取消:'gray',已完成:'green',待接诊:'amber',进行中:'blue',已结束:'gray',已撤销:'gray',待审核:'amber',已退回:'red',已通过:'green',已发布:'green',草稿:'gray',已关闭:'gray',启用:'green',停用:'gray',开放:'green',关闭:'gray',资料待补充:'amber',已归档:'green',预置记录:'blue',模拟已归档:'amber',习惯较稳定:'green',建议调整:'blue',优先关注:'amber',持续关注:'amber'}
</script>
<template><span class="status-tag" :class="colors[value]||'blue'">{{label}}</span></template>
