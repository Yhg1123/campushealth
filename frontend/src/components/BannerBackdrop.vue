<script setup>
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
