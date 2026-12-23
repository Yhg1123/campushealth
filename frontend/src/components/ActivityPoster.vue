<script setup>
// 【前端】【活动海报】在工作台呈现活动主图、标题与查看详情入口。
import BannerBackdrop from './BannerBackdrop.vue'
import UiIcon from './UiIcon.vue'
defineProps({banner:Object,preview:Boolean})
defineEmits(['action','details'])
// 【前端】 【活动海报】区分体检活动、问卷提醒和公告，按类型显示入口。
const labels={booking:'体检活动',survey:'问卷提醒',notice:'校园公告'}
</script>
<template>
 <section class="activity-poster photo-banner" :class="[banner.theme,{'full-poster':banner.presentation==='poster'}]">
  <BannerBackdrop :theme="banner.theme" :image-url="banner.imageUrl" eager/>
  <button v-if="banner.presentation==='poster'" type="button" class="poster-expand" aria-label="查看完整海报" @click="$emit('details',banner)"><UiIcon name="image" :size="15"/>查看海报</button>
  <div class="banner-content">
   <span class="eyebrow">{{banner.kind?labels[banner.kind]:'校园健康服务'}}<span v-if="banner.deadline" class="poster-deadline">{{banner.deadline.slice(5).replace('-','/')}} 截止</span></span>
   <h2>{{banner.title}}</h2><p v-if="banner.subtitle">{{banner.subtitle}}</p>
   <div class="poster-actions"><button type="button" class="btn hero-cta" :disabled="preview" @click="$emit('action',banner)">{{banner.actionText||banner.buttonText||{booking:'预约我的体检',survey:'立即填写问卷',notice:'查看公告'}[banner.kind]||'预约我的体检'}}<UiIcon name="arrow" :size="14"/></button><button v-if="banner.kind!=='notice'&&(banner.content||banner.imageUrl)" class="poster-details" type="button" :disabled="preview" @click="$emit('details',banner)">活动详情</button></div>
  </div>
 </section>
</template>
<style scoped>
.activity-poster{position:relative;overflow:hidden;border-radius:12px;min-height:265px;padding:28px;display:flex;align-items:center;background:#163c52;color:#fff}.activity-poster h2{font-size:24px;line-height:1.5;margin:15px 0 10px;max-width:420px}.activity-poster p{font-size:12px;line-height:1.8;margin:0 0 17px;max-width:400px}.eyebrow{display:flex;align-items:center;gap:10px;font-size:10px;letter-spacing:2px}.poster-deadline{font-size:10px;letter-spacing:0;padding:4px 7px;border:1px solid #ffffff40;border-radius:5px}.poster-actions{display:flex;gap:15px;align-items:center}.poster-details{border:0;background:none;color:#fff;font-size:11px;cursor:pointer;padding:8px 0}.full-poster{align-items:flex-end;min-height:300px}.full-poster :deep(.banner-photo){object-fit:contain;object-position:center;background:#122b42}.full-poster :deep(.banner-shade){background:linear-gradient(0deg,#0b2035f0,transparent 85%)}.full-poster .banner-content{padding-top:80px}.full-poster h2{font-size:20px;margin:8px 0}.full-poster p{margin-bottom:10px}.poster-expand{position:absolute;right:14px;top:14px;z-index:2;display:flex;align-items:center;gap:6px;background:#0b2035aa;border:1px solid #ffffff45;border-radius:6px;padding:7px 9px;color:#fff;font-size:11px;cursor:pointer}.hero-cta:disabled{opacity:1;cursor:default}@media(max-width:600px){.activity-poster{padding:21px;min-height:235px}.activity-poster h2{font-size:20px}}
</style>
<style scoped>
.activity-poster.full-poster .banner-content{max-width:100%;padding:15px 17px;background:#0b2035d9;border:1px solid #ffffff26;border-radius:10px}
</style>
