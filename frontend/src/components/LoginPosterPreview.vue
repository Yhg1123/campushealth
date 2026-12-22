<script setup>
// 【前端】【登录轮播】预览登录页海报的背景与文字配置。
import { computed } from 'vue'
import { loginScene } from '../login-media'

const props = defineProps({ banner: { type: Object, required: true }, mobile: Boolean })
const scene = computed(() => loginScene(props.banner))
</script>

<template>
  <div class="login-preview" :class="{ mobile }">
    <img :src="scene.src" :style="{objectPosition:mobile ? scene.mobilePosition : scene.position}" alt="" />
    <div class="shade" :style="{opacity:scene.shade}"></div>
    <div class="story" :style="{'--line-length':scene.lineLength}">
      <span v-if="scene.label">{{scene.label}}</span>
      <strong>{{scene.title || '在这里输入标题'}}<br v-if="scene.secondLine"/>{{scene.secondLine}}</strong>
      <p v-if="scene.subtitle && !mobile">{{scene.subtitle}}</p>
    </div>
    <div class="form-sample" aria-hidden="true">
      <b>欢迎登录</b><i></i><i></i><i></i>
    </div>
  </div>
</template>

<style scoped>
.login-preview { container-type:inline-size; isolation:isolate; position:relative; display:flex; align-items:center; justify-content:space-between; aspect-ratio:2; padding:6%; color:white; background:#244862; border-radius:12px; overflow:hidden }
img,.shade { position:absolute; inset:0; width:100%; height:100%; object-fit:cover; z-index:-2 }
.shade { z-index:-1; background:linear-gradient(105deg,#06182d,#0a2340ed 48%,#10284185) }
.story { width:58%; overflow-wrap:anywhere }
.story span { display:block; font-size:clamp(9px,2cqw,13px); letter-spacing:.13em; margin-bottom:2cqw }
.story strong { display:block; font-size:calc(54cqw / var(--line-length)); line-height:1.35; color:white }
.story p { margin:2cqw 0 0; font-size:clamp(10px,2.3cqw,15px); line-height:1.6; color:#f0f4fc }
.form-sample { width:32%; border-radius:2cqw; padding:3cqw; background:white; box-shadow:0 2px 16px #102e5026; color:#173654; font-size:2.3cqw }
.form-sample i { display:block; margin-top:2.8cqw; height:4cqw; border:1px solid #dce6f5; border-radius:.7cqw }
.form-sample i:last-child { background:#306eee; border:0 }
.mobile { width:min(100%,235px); aspect-ratio:9/16; padding:18px; margin:auto; flex-direction:column; align-items:stretch; justify-content:center; gap:24px }
.mobile .story,.mobile .form-sample { width:100% }
.mobile .story strong { font-size:calc(92cqw / var(--line-length)) }
.mobile .story span { font-size:5cqw }
.mobile .form-sample { font-size:7cqw; padding:9cqw; border-radius:5cqw }
.mobile .form-sample i { height:11cqw; margin-top:8cqw; border-radius:2cqw }
</style>
