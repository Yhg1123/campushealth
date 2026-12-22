<script setup>
// 【前端】【活动海报】根据海报配置渲染背景图和底色，供预览和展示共用。
import { computed, ref, watch } from 'vue'
import { bannerImage } from '../banner-media'

const props = defineProps({ theme: String, imageUrl: String, eager: Boolean })
const failed = ref(false)
const source = computed(() => failed.value ? bannerImage(props.theme) : props.imageUrl || bannerImage(props.theme))
watch(() => [props.theme,props.imageUrl], () => { failed.value = false })
</script>

<template>
  <img class="banner-photo" :src="source" alt="" :loading="eager ? 'eager' : 'lazy'" :fetchpriority="eager ? 'high' : 'auto'" @error="failed = true" />
  <span class="banner-shade" aria-hidden="true"></span>
</template>
