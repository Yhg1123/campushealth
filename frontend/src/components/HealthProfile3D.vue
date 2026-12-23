<script setup>
// 【前端】【健康画像】加载人物模型并驱动渲染、旋转和动作切换，离开页面时释放资源。
import {computed,onBeforeUnmount,onMounted,ref,watch} from 'vue'
import * as THREE from 'three'
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js'
import {MeshoptDecoder} from 'three/addons/libs/meshopt_decoder.module.js'
import {createHealthAvatarRig} from '../health-avatar-rig.mjs'
import maleModel from '../models/campus-male.glb?url'
import femaleModel from '../models/campus-female.glb?url'
import neutralModel from '../models/campus-neutral.glb?url'

const props=defineProps({
  gender:{type:String,default:'未填写'},
  dimensions:{type:Array,default:()=>[]},
  portrait:{type:Object,required:true},
  build:{type:Object,default:null},
  activeDimension:{type:String,default:''}
})
const emit=defineEmits(['focusDimension'])
// 【前端】 【健康画像】根据性别选择展示模型，姿态由 portrait 提供。
const variant = props.gender === '女' ? 'female' : props.gender === '男' ? 'male' : 'neutral'
const modelUrl = {male:maleModel, female:femaleModel, neutral:neutralModel}[variant]

const viewport=ref(null),autoRotate=ref(true),rendererReady=ref(false),rendererError=ref(false),dragging=ref(false),yawValue=ref(0)
const pose=computed(()=>props.portrait.pose)
function dimensionLabel(d) {
  const {highlights} = props.portrait
  const rank = highlights.includes(d.id) ? (highlights.length > 1 ? '并列最低分，' : '最低分，') : ''
  return `${d.label} ${d.score??'—'}分，${rank}定位到评分依据`
}

let scene, camera, renderer, turntable, figure, rig, motion, resizeObserver, visibilityObserver
let frameId, lastTime, dragStart, visible = true, elapsed = 0, resumeAt = 0
const shadows = []
const footPosition = new THREE.Vector3()

// 在骨骼解算空间之外调整比例，保留触地位置和手臂目标。
function resizeFigure() {
  if (!figure) return
  const {width=1,height=1} = props.build || {}
  figure.scale.set(width, height, width)
  requestFrame()
}
function requestFrame() {
  if (!frameId && visible && renderer && rig) frameId = requestAnimationFrame(renderFrame)
}
function rotateBy(degrees) {
  if (!turntable) return
  turntable.rotation.y += THREE.MathUtils.degToRad(degrees)
  resumeAt = elapsed + 4
  requestFrame()
}
function beginDrag(event) {
  if (!rig || event.button !== 0 || !event.isPrimary) return
  dragStart = {x:event.clientX, yaw:turntable.rotation.y, id:event.pointerId}
  dragging.value = true
  event.currentTarget.setPointerCapture(event.pointerId)
}
function moveDrag(event) {
  if (dragStart?.id !== event.pointerId) return
  turntable.rotation.y = dragStart.yaw + (event.clientX - dragStart.x)*.015
  requestFrame()
}
function endDrag(event) {
  if (dragStart?.id !== event.pointerId) return
  dragging.value = false
  dragStart = null
  resumeAt = elapsed + 4
}
function handleKey(event) {
  if (event.key === 'ArrowLeft') rotateBy(-24)
  else if (event.key === 'ArrowRight') rotateBy(24)
  else if (event.key === ' ') autoRotate.value = !autoRotate.value
  else return
  event.preventDefault()
  requestFrame()
}

// 脚底接触阴影和人物共用旋转坐标系。抬脚时，阴影在地面上变淡。
function addShadow(foot) {
  const geometry = new THREE.PlaneGeometry(2, 2, 20, 20)
  const position = geometry.attributes.position, colors = []
  for (let i = 0; i < position.count; i++) {
    const r = position.getX(i)**2 + position.getY(i)**2
    colors.push(1, 1, 1, Math.max(0, 1-r)**3)
  }
  geometry.setAttribute('color', new THREE.Float32BufferAttribute(colors, 4))
  const material = new THREE.MeshBasicMaterial({color:0x345c9d, transparent:true, opacity:.19, vertexColors:true, depthWrite:false})
  const mesh = new THREE.Mesh(geometry, material)
  mesh.rotation.x = -Math.PI/2
  mesh.scale.set(foot ? .21 : .61, foot ? .32 : .46, 1)
  turntable.add(mesh)
  if (foot) shadows.push({foot, mesh})
}
function resizeRenderer() {
  if (!renderer || !viewport.value) return
  const {width, height} = viewport.value.getBoundingClientRect()
  if (!width || !height) return
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2))
  renderer.setSize(width, height, false)
  camera.aspect = width / height
  camera.zoom = Math.min(1, camera.aspect / .76)
  camera.updateProjectionMatrix()
  requestFrame()
}
// 【前端】【健康画像】每帧更新人物姿态和画面，受用户减少动态效果的偏好控制。
function renderFrame(now) {
  frameId = null
  const delta = lastTime ? Math.min((now - lastTime)/1000, .06) : 0
  lastTime = now
  elapsed += delta
  if (autoRotate.value && !dragging.value && elapsed >= resumeAt) {
    // 正面停留久一些，转过侧面和背面时平滑加速。
    turntable.rotation.y -= delta * (.14 + .24*(1 - Math.cos(turntable.rotation.y)))
  }
  yawValue.value = Math.round(THREE.MathUtils.radToDeg(turntable.rotation.y)*10)/10
  rig.update(pose.value, delta, elapsed, !motion.matches)
  for (const {foot, mesh} of shadows) {
    turntable.worldToLocal(foot.getWorldPosition(footPosition))
    mesh.position.set(footPosition.x, 0, footPosition.z + .045)
    mesh.material.opacity = .35 * Math.max(0, 1 - (footPosition.y - .12)*4)
  }
  renderer.render(scene, camera)
  rendererReady.value = true
  if (!motion.matches || autoRotate.value) requestFrame()
}
function dispose(object) {
  object.traverse(node => {
    node.geometry?.dispose()
    node.skeleton?.dispose()
    node.material?.dispose()
  })
}
function onMotionChange(event) {
  autoRotate.value = !event.matches
  lastTime = null
  resumeAt = 0
  requestFrame()
}
// 【前端】【健康画像】初始化场景并加载人物模型，骨骼动作由 health-avatar-rig 实现。
function initialize() {
  try {
    motion = window.matchMedia('(prefers-reduced-motion: reduce)')
    motion.addEventListener('change', onMotionChange)
    onMotionChange(motion)
    scene = new THREE.Scene()
    camera = new THREE.PerspectiveCamera(22, 1, .1, 30)
    camera.position.set(0, 1.67, 5.48)
    camera.lookAt(0, .94, 0)
    renderer = new THREE.WebGLRenderer({canvas:viewport.value, alpha:true, antialias:true})
    scene.add(new THREE.HemisphereLight(0xfff9ff, 0xffe3e5, 1.52))
    const key = new THREE.DirectionalLight(0xfff0da, 2.42)
    key.position.set(-3, 4.1, 3)
    const fill = new THREE.DirectionalLight(0xa7caff, .76)
    fill.position.set(2.8, 1.6, 1)
    const rim = new THREE.DirectionalLight(0xc8edff, 3.1)
    rim.position.set(2, 2.2, -3.2)
    turntable = new THREE.Group()
    turntable.rotation.y = .34
    scene.add(key, fill, rim, turntable)
    resizeRenderer()
    resizeObserver = new ResizeObserver(resizeRenderer)
    resizeObserver.observe(viewport.value)
    visibilityObserver = new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting
      lastTime = null
      requestFrame()
    })
    visibilityObserver.observe(viewport.value)
    new GLTFLoader().setMeshoptDecoder(MeshoptDecoder).load(modelUrl, ({scene:model}) => {
      if (!scene) return dispose(model)
      const bounds = new THREE.Box3().setFromObject(model)
      const scale = 1.88 / (bounds.max.y - bounds.min.y)
      model.scale.setScalar(scale)
      model.position.y = -bounds.min.y * scale
      figure = new THREE.Group()
      turntable.add(figure)
      figure.add(model)
      rig = createHealthAvatarRig(model, figure)
      resizeFigure()
      addShadow()
      addShadow(rig.bones.RightFoot)
      addShadow(rig.bones.LeftFoot)
      requestFrame()
    }, undefined, () => { rendererError.value = true })
  } catch {
    rendererError.value = true
  }
}

watch(()=>props.build, resizeFigure)
watch(pose, () => {
  // 切换记录时从正面展示新动作，保留手动暂停及减少动态效果设置。
  if (autoRotate.value && turntable && !dragging.value) {
    turntable.rotation.y = .34
    resumeAt = elapsed + 2
  }
  requestFrame()
})
onMounted(initialize)
onBeforeUnmount(() => {
  cancelAnimationFrame(frameId)
  resizeObserver?.disconnect()
  visibilityObserver?.disconnect()
  motion?.removeEventListener('change', onMotionChange)
  if (scene) dispose(scene)
  renderer?.dispose()
  scene = renderer = rig = null
})
</script>

<template>
  <aside class="assessment-portrait health-profile-3d" :data-tone="portrait.tone" :data-model="variant" :data-pose="pose" :data-render-ready="rendererReady" :data-auto-rotate="autoRotate" :data-yaw="yawValue" aria-label="三维健康状态画像">
    <div class="h3d-heading">
      <h3>健康状态画像</h3>
      <span class="h3d-status" role="status"><i></i>{{portrait.label}}</span>
    </div>
    <p class="h3d-source">{{portrait.source}}</p>
    <div class="h3d-stage" :class="{dragging}" @pointerdown="beginDrag" @pointermove="moveDrag" @pointerup="endDrag" @pointercancel="endDrag" @lostpointercapture="endDrag">
      <canvas ref="viewport" class="h3d-canvas" tabindex="0" role="application" aria-label="三维人物，可拖动旋转。方向键调整视角，空格键暂停或继续旋转" @keydown="handleKey"></canvas>
      <div v-if="rendererError" class="h3d-loading">暂时无法显示三维人物，仍可查看下方评分。</div>
      <div v-else-if="!rendererReady" class="h3d-loading"><i></i>正在载入三维人物</div>
    </div>
    <div v-if="!rendererError" class="h3d-drag-cue">
      <svg width="22" height="16" viewBox="0 0 24 16" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M9 12.5C5 12 2 10.4 2 8c0-2.8 4.6-5 10-5s10 2.2 10 5c0 2.4-3.2 4-7 4.5M6 9.5l3.5 3-4 2"/>
      </svg>
      左右拖动查看
    </div>
    <div class="h3d-dimensions" role="group" aria-label="健康维度分数">
      <button v-for="d in dimensions" :key="d.id" type="button" :class="{active:activeDimension===d.id,priority:portrait.highlights.includes(d.id)}" :aria-label="dimensionLabel(d)" @click="emit('focusDimension',d.id)">
        <i :class="d.id"></i><span>{{d.label}}</span><strong>{{d.score??'—'}}</strong>
      </button>
    </div>
    <p class="h3d-note"><template v-if="build">体型参考 {{build.date}} 的体检记录<br></template>姿态仅作示意，不用于医学判断</p>
  </aside>
</template>

<style scoped>
.assessment-portrait.health-profile-3d {
  padding: 16px 13px 12px;
  background: linear-gradient(155deg, #f4faff, #e3edff 48%, #f5faff 85%);
}
.h3d-heading, .h3d-status, .h3d-drag-cue, .h3d-dimensions button {
  display: flex;
  align-items: center;
}
.h3d-heading { justify-content: space-between; gap: 6px; flex-wrap: wrap }
.h3d-heading h3 { font-size: 16px; margin: 0; color: #193957 }
.h3d-status {
  gap: 6px; padding: 5px 9px; border-radius: 20px;
  background: #e1edff; color: #265dc3; font-size: 11px; font-weight: 600;
}
.h3d-status i, .h3d-dimensions i { width: 6px; height: 6px; border-radius: 50%; background: currentColor }
.h3d-source { margin: 4px 0 0; color: #506687; font-size: 12px; line-height: 1.5; overflow-wrap: anywhere }
[data-tone="attention"] .h3d-status { color: #985000; background: #ffedcd }
[data-tone="positive"] .h3d-status { color: #12684f; background: #d8f6ee }
[data-tone="neutral"] .h3d-status { color: #506687; background: #e5ecf6 }
[data-tone="attention"] .h3d-stage::before { border-color: #fff9ec; box-shadow: 0 0 0 16px #ffefcd45 }
.h3d-stage {
  height: 272px; position: relative; isolation: isolate;
  cursor: grab; touch-action: pan-y; user-select: none;
  background: radial-gradient(ellipse closest-side at 50% 46%, #fff 0%, #ffffffb3 58%, transparent);
}
.h3d-stage.dragging { cursor: grabbing }
.h3d-stage::before {
  content: ''; position: absolute; top: 47%; left: 50%; transform: translate(-50%, -50%);
  width: min(92%, 218px); aspect-ratio: 1; border-radius: 50%;
  border: 1px solid #ffffffbf; box-shadow: 0 0 0 16px #ffffff29; pointer-events: none;
}
.h3d-canvas { position: absolute; inset: 0; width: 100%; height: 100%; display: block; outline: none }
.h3d-canvas:focus-visible { box-shadow: inset 0 0 0 2px #548af1; border-radius: 12px }
.h3d-loading {
  position: absolute; inset: 0; display: grid; align-content: center; justify-items: center;
  gap: 10px; padding: 20px; text-align: center; color: #526d90; font-size: 12px; pointer-events: none;
}
.h3d-loading i { width: 22px; height: 22px; border: 2px solid #dbe8ff; border-top-color: #477ee9; border-radius: 50%; animation: h3d-spinner .9s linear infinite }
@keyframes h3d-spinner { to { transform: rotate(360deg) } }
.h3d-drag-cue { justify-content: center; color: #506e97; font-size: 11px; gap: 4px }
.h3d-dimensions { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 6px; margin-top: 11px }
.h3d-dimensions button {
  min-width: 0; min-height: 34px; gap: 5px; padding: 5px 7px;
  border: 1px solid #dce8fa; border-radius: 9px;
  background: #ffffffcf; color: #456188; font-size: 11px; cursor: pointer;
}
.h3d-dimensions button.priority { border-color: #a6c5ff; background: #f6faff }
[data-tone="attention"] .h3d-dimensions button.priority:not(:hover, .active) { border-color: #f2d09b; background: #fffbf3; color: #814704 }
.h3d-dimensions button:hover, .h3d-dimensions button.active { border-color: #94bafa; color: #235bbe }
.h3d-dimensions i { flex: none; color: #568efa }
.h3d-dimensions i.activity { color: #24b2c3 }
.h3d-dimensions i.nutrition { color: #2db490 }
.h3d-dimensions i.recovery { color: #9983e9 }
.h3d-dimensions strong { margin-left: auto; color: #16395e; font-size: 13px }
.h3d-note { text-align: center; margin: 10px 0 0; color: #506687; font-size: 11px; line-height: 1.6 }
@media (max-width: 600px) {
  .h3d-stage { height: 255px }
  .h3d-dimensions button { min-height: 40px }
}
@media (max-width: 360px) {
  .assessment-portrait.health-profile-3d { padding-inline: 8px }
  .h3d-dimensions button { gap: 3px; padding-inline: 4px; font-size: 10px }
  .h3d-dimensions i { display: none }
}
@media (prefers-reduced-motion: reduce) { .h3d-loading i { animation: none } }
</style>
