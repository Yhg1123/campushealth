<script setup>
import {computed,onBeforeUnmount,onMounted,ref,watch} from 'vue'
import * as THREE from 'three'
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js'

const props=defineProps({
  dimensions:{type:Array,default:()=>[]},
  concern:{type:String,default:''},
  followups:{type:Array,default:()=>[]},
  activeDimension:{type:String,default:''}
})
const emit=defineEmits(['focusDimension'])

const modes=[
  {id:'auto',label:'跟随记录'},
  {id:'rest',label:'舒展'},
  {id:'tired',label:'疲惫'},
  {id:'head',label:'头部不适'},
  {id:'abdomen',label:'腹部不适'},
  {id:'knee',label:'膝腿不适'},
  {id:'stress',label:'压力紧绷'}
]
const viewport=ref(null),manualMode=ref('auto'),autoRotate=ref(true),rendererReady=ref(false),rendererError=ref(false),dragging=ref(false),yawValue=ref(0)
const latestFollowup=computed(()=>props.followups?.[0]||null)
const selfReportText=computed(()=>[props.concern,latestFollowup.value?.note].filter(Boolean).join(' '))
const inferredPose=computed(()=>{
  if(/头痛|头疼|头晕|偏头痛|脑袋|头部/.test(selfReportText.value))return 'head'
  if(/腹|胃|肚子|恶心|反胃/.test(selfReportText.value))return 'abdomen'
  if(/膝|腿|脚踝|关节|脚痛|扭伤/.test(selfReportText.value))return 'knee'
  if(/疲惫|疲劳|乏力|很累|困倦|睡眠不足/.test(selfReportText.value))return 'tired'
  if(/压力|紧张|焦虑|烦躁|心烦/.test(selfReportText.value))return 'stress'
  if(latestFollowup.value?.trend==='加重')return 'tired'
  if(latestFollowup.value?.trend==='好转')return 'recover'
  return 'rest'
})
const pose=computed(()=>manualMode.value==='auto'?inferredPose.value:manualMode.value)
const poseLabels={rest:'舒展状态',recover:'恢复状态',tired:'疲惫状态',head:'头部不适',abdomen:'腹部不适',knee:'膝腿不适',stress:'压力紧绷'}
const poseLabel=computed(()=>poseLabels[pose.value]||poseLabels.rest)
const statusSource=computed(()=>manualMode.value==='auto'?(props.concern?.trim()||latestFollowup.value?'根据本人填写的健康自述':'选择状态查看人物动作'):'动作预览 · 不会写入档案')
const profileBadge=computed(()=>manualMode.value==='auto'?(latestFollowup.value?`最近跟进 · ${latestFollowup.value.trend}`:props.concern?.trim()?'已读取当前关注':'等待个人记录'):'手动预览')

let scene,camera,renderer,turntable,model,mixer,clock,frameId,resizeObserver,focusAura,focusCore,focusRing,baseFloor,haloRing
let bones={},poseValues=new Map(),poseOffsets=new Map(),dragStart=null,mediaMotion
const poseTargets={
  rest:{},
  recover:{Spine2:{x:-.025},Head:{x:-.02}},
  tired:{Hips:{x:.025},Spine:{x:.08},Spine1:{x:.1},Spine2:{x:.075},Neck:{x:.06},Head:{x:.09,z:-.06},LeftArm:{x:-.06,z:-.08},RightArm:{x:-.06,z:.08},LeftUpLeg:{z:-.035},RightUpLeg:{z:.035}},
  head:{Spine2:{x:.075},Neck:{x:.035},Head:{z:-.16},RightArm:{x:-.18,z:-.32},RightForeArm:{x:.1,z:-.8}},
  abdomen:{Spine:{x:.08},Spine1:{x:.15},Spine2:{x:.16},Neck:{x:.08},Head:{x:.045},LeftArm:{x:-.12,z:.42},LeftForeArm:{x:-.12,z:-.42},RightArm:{x:-.12,z:-.42},RightForeArm:{x:-.12,z:.42}},
  knee:{Spine1:{x:-.055},Spine2:{x:-.07},Head:{x:.03},RightArm:{x:.02,z:.22},LeftUpLeg:{x:.05,z:-.035},LeftLeg:{x:-.12},RightUpLeg:{x:.07,z:.045},RightLeg:{x:-.42}},
  stress:{Spine2:{x:.045},Neck:{z:.035},Head:{z:.08},LeftArm:{x:-.34,z:.42},LeftForeArm:{x:.08,z:-.7},RightArm:{x:-.34,z:-.42},RightForeArm:{x:.08,z:.7}}
}
const zeroRotation={x:0,y:0,z:0}

function chooseMode(id){manualMode.value=id}
function syncYaw(){if(turntable)yawValue.value=Math.round(THREE.MathUtils.radToDeg(turntable.rotation.y)*10)/10}
function rotateBy(degrees){if(!turntable)return;turntable.rotation.y+=THREE.MathUtils.degToRad(degrees);syncYaw();if(!autoRotate.value)renderer?.render(scene,camera)}
function beginDrag(event){
  if(event.button!==undefined&&event.button!==0)return
  if(!turntable)return
  dragging.value=true;autoRotate.value=false
  dragStart={x:event.clientX,yaw:turntable.rotation.y}
  event.currentTarget.setPointerCapture?.(event.pointerId)
}
function moveDrag(event){if(dragging.value&&dragStart&&turntable){turntable.rotation.y=dragStart.yaw+(event.clientX-dragStart.x)*.008;syncYaw()}}
function endDrag(){dragging.value=false;dragStart=null;if(!mediaMotion?.matches)autoRotate.value=true}
function handleKey(event){
  if(event.key==='ArrowLeft'){event.preventDefault();rotateBy(-24)}
  if(event.key==='ArrowRight'){event.preventDefault();rotateBy(24)}
  if(event.key===' '){event.preventDefault();autoRotate.value=!autoRotate.value}
}
function addSoftRing(radius,tube,color,opacity,rotation){
  const ring=new THREE.Mesh(new THREE.TorusGeometry(radius,tube,8,128),new THREE.MeshBasicMaterial({color,transparent:true,opacity,depthWrite:false}))
  ring.rotation.set(...rotation);scene.add(ring);return ring
}
function resizeRenderer(){
  if(!renderer||!viewport.value)return
  const {width,height}=viewport.value.getBoundingClientRect()
  if(!width||!height)return
  renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,1.8));renderer.setSize(width,height,false)
  camera.aspect=width/height;camera.updateProjectionMatrix()
}
function setAvatarPose(delta){
  const wanted=poseTargets[pose.value]||{}
  for(const [name,bone] of Object.entries(bones)){
    const previous=poseOffsets.get(name)
    if(previous)bone.quaternion.multiply(previous.clone().invert())
    const target=wanted[name]||zeroRotation
    let current=poseValues.get(name)
    if(!current){current={x:0,y:0,z:0};poseValues.set(name,current)}
    current.x=THREE.MathUtils.damp(current.x,target.x||0,5.5,delta)
    current.y=THREE.MathUtils.damp(current.y,target.y||0,5.5,delta)
    current.z=THREE.MathUtils.damp(current.z,target.z||0,5.5,delta)
    const offset=new THREE.Quaternion().setFromEuler(new THREE.Euler(current.x,current.y,current.z,'XYZ'))
    poseOffsets.set(name,offset)
    bone.quaternion.multiply(offset)
  }
}
function placeFocusAura(time){
  if(!focusAura||!model)return
  const targetName={head:'head',stress:'head',abdomen:'abdomen',knee:'knee',tired:'abdomen'}[pose.value]
  const targetBone=targetName==='head'?bones.Head:targetName==='knee'?(bones.RightLeg||bones.LeftLeg):targetName==='abdomen'?(bones.Spine1||bones.Spine):null
  const visible=!!targetBone
  focusAura.visible=visible;focusRing.visible=visible;focusCore.visible=visible
  if(!visible)return
  model.updateMatrixWorld(true)
  const offset=targetName==='head'?new THREE.Vector3(.04,.01,.12):targetName==='knee'?new THREE.Vector3(0,-.025,.1):new THREE.Vector3(0,.04,.14)
  focusAura.position.copy(targetBone.localToWorld(offset.clone()))
  focusRing.position.copy(focusAura.position);focusCore.position.copy(focusAura.position)
  const pulse=.92+Math.sin(time*3.2)*.08
  focusAura.scale.setScalar(pulse);focusRing.scale.setScalar(1+Math.sin(time*2.7)*.04)
  focusAura.material.opacity=.17+Math.sin(time*3.2)*.04;focusRing.material.opacity=.68+Math.sin(time*2.7)*.14
}
function renderFrame(){
  frameId=requestAnimationFrame(renderFrame)
  if(!renderer||!scene||!camera)return
  const delta=Math.min(clock.getDelta(),.05),time=clock.elapsedTime
  mixer?.update(delta)
  setAvatarPose(delta)
  if(turntable&&autoRotate.value&&!dragging.value){turntable.rotation.y+=delta*.34;syncYaw()}
  if(haloRing)haloRing.rotation.z+=delta*.09
  placeFocusAura(time)
  renderer.render(scene,camera)
}
function loadModel(){
  const loader=new GLTFLoader()
  loader.load('/models/campus-health-avatar.glb',gltf=>{
    if(!scene)return
    model=gltf.scene
    model.traverse(node=>{
      if(node.isBone)bones[node.name]=node
      if(node.isMesh){node.castShadow=true;node.receiveShadow=true;node.frustumCulled=true}
    })
    const bounds=new THREE.Box3().setFromObject(model),size=bounds.getSize(new THREE.Vector3()),center=bounds.getCenter(new THREE.Vector3())
    const scale=1.88/(size.y||1)
    model.scale.setScalar(scale);model.position.set(-center.x*scale,-bounds.min.y*scale,-center.z*scale)
    turntable.add(model)
    const idle=gltf.animations.find(clip=>clip.name.toLowerCase()==='idle')
    if(idle){mixer=new THREE.AnimationMixer(model);const action=mixer.clipAction(idle);action.setLoop(THREE.LoopRepeat,Infinity);action.play()}
    const markerMaterial=new THREE.MeshBasicMaterial({color:0xff976f,transparent:true,opacity:.19,wireframe:true,depthWrite:false})
    focusAura=new THREE.Mesh(new THREE.SphereGeometry(.15,22,16),markerMaterial);focusAura.visible=false;scene.add(focusAura)
    focusCore=new THREE.Mesh(new THREE.SphereGeometry(.038,16,12),new THREE.MeshBasicMaterial({color:0xffbd96,transparent:true,opacity:.88,depthWrite:false}));focusCore.visible=false;scene.add(focusCore)
    focusRing=new THREE.Mesh(new THREE.TorusGeometry(.145,.006,8,56),new THREE.MeshBasicMaterial({color:0xffaa84,transparent:true,opacity:.75,depthWrite:false}));focusRing.visible=false;scene.add(focusRing)
    rendererReady.value=true
  },undefined,()=>{rendererError.value=true})
}
function initialize(){
  try{
    if(!viewport.value)return
    mediaMotion=window.matchMedia('(prefers-reduced-motion: reduce)')
    if(mediaMotion.matches)autoRotate.value=false
    mediaMotion.addEventListener('change',onMotionChange)
    scene=new THREE.Scene()
    camera=new THREE.PerspectiveCamera(31,1,.1,30);camera.position.set(0,1.05,4.55);camera.lookAt(0,1.02,0)
    renderer=new THREE.WebGLRenderer({canvas:viewport.value,alpha:true,antialias:true,powerPreference:'high-performance'})
    renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,1.8));renderer.outputColorSpace=THREE.SRGBColorSpace;renderer.toneMapping=THREE.ACESFilmicToneMapping;renderer.toneMappingExposure=1.18
    scene.add(new THREE.HemisphereLight(0xe8f4ff,0x283a54,2.1))
    const key=new THREE.DirectionalLight(0xfff4e9,3.3);key.position.set(-2.6,4.1,4);scene.add(key)
    const fill=new THREE.DirectionalLight(0x71d7ef,2.2);fill.position.set(2.8,2.6,-2.8);scene.add(fill)
    const rim=new THREE.PointLight(0x76bfff,9,7);rim.position.set(0,2.2,-2.2);scene.add(rim)
    turntable=new THREE.Group();scene.add(turntable)
    const floorMaterial=new THREE.MeshBasicMaterial({color:0x54cae2,transparent:true,opacity:.08,side:THREE.DoubleSide,depthWrite:false})
    baseFloor=new THREE.Mesh(new THREE.CircleGeometry(.72,64),floorMaterial);baseFloor.rotation.x=-Math.PI/2;baseFloor.position.y=.018;scene.add(baseFloor)
    addSoftRing(.66,.006,0x54d4e6,.48,[Math.PI/2,0,0])
    haloRing=addSoftRing(.54,.004,0x4aa0ed,.23,[.28,0,.22]);haloRing.position.set(0,1.12,-.3)
    addSoftRing(.78,.003,0x47a9d6,.15,[.15,0,-.12]).position.set(0,1.12,-.38)
    clock=new THREE.Clock();resizeRenderer()
    resizeObserver=new ResizeObserver(resizeRenderer);resizeObserver.observe(viewport.value.parentElement)
    loadModel();renderFrame()
  }catch{rendererError.value=true}
}
watch(pose,()=>{if(renderer&&scene&&camera&&!autoRotate.value)renderer.render(scene,camera)})
onMounted(initialize)
function onMotionChange(event){autoRotate.value=!event.matches}
onBeforeUnmount(()=>{
  if(frameId)cancelAnimationFrame(frameId)
  resizeObserver?.disconnect();mixer?.stopAllAction();renderer?.dispose()
  mediaMotion?.removeEventListener('change',onMotionChange)
  scene?.traverse(object=>{if(object.geometry)object.geometry.dispose();if(Array.isArray(object.material))object.material.forEach(m=>m.dispose());else object.material?.dispose()})
  scene=null;renderer=null
})
</script>

<template>
  <aside class="assessment-portrait health-profile-3d" :data-pose="pose" :data-render-ready="rendererReady" :data-auto-rotate="autoRotate" :data-yaw="yawValue" aria-label="三维健康状态画像">
    <div class="h3d-heading">
      <div><span>MY HEALTH PROFILE</span><h3>健康状态画像</h3></div>
      <span class="h3d-status" :class="pose"><i></i>{{poseLabel}}</span>
    </div>
    <div class="h3d-subline"><span>{{statusSource}}</span><span>{{profileBadge}}</span></div>
    <div class="h3d-stage" :class="{dragging}" @pointerdown="beginDrag" @pointermove="moveDrag" @pointerup="endDrag" @pointercancel="endDrag">
      <div class="h3d-stage-light"></div>
      <canvas ref="viewport" class="h3d-canvas" tabindex="0" role="application" aria-label="真实三维人物模型，可拖动环绕旋转；方向键调整视角，空格键暂停或继续自动旋转" @keydown="handleKey"></canvas>
      <div v-if="!rendererReady&&!rendererError" class="h3d-loading"><i></i><span>正在载入三维人物</span></div>
      <div v-if="rendererError" class="h3d-loading h3d-load-error"><span>当前浏览器未能开启三维画面，仍可查看并切换状态说明。</span></div>
      <div class="h3d-region-chip" :class="pose" v-if="['head','abdomen','knee','stress'].includes(pose)"><i></i>{{{head:'头部状态',abdomen:'腹部状态',knee:'膝腿状态',stress:'紧张状态'}[pose]}}</div>
      <div class="h3d-rotate-controls" @pointerdown.stop>
        <button type="button" aria-label="向左旋转人物" title="向左旋转" @click="rotateBy(-32)">↶</button>
        <button type="button" :aria-label="autoRotate?'暂停自动旋转':'继续自动旋转'" :title="autoRotate?'暂停自动旋转':'继续自动旋转'" @click="autoRotate=!autoRotate">{{autoRotate?'Ⅱ':'▶'}}</button>
        <button type="button" aria-label="向右旋转人物" title="向右旋转" @click="rotateBy(32)">↷</button>
      </div>
      <span class="h3d-drag-cue"><i>↔</i>拖动人物查看不同角度</span>
    </div>
    <div class="h3d-state-head"><span>状态表现</span><button v-if="manualMode!=='auto'" type="button" @click="chooseMode('auto')">恢复跟随记录</button></div>
    <div class="h3d-modes" role="group" aria-label="选择人物状态">
      <button v-for="item in modes" :key="item.id" type="button" :class="{active:manualMode===item.id}" :aria-pressed="manualMode===item.id" @click="chooseMode(item.id)">{{item.label}}</button>
    </div>
    <div class="h3d-dimensions" role="group" aria-label="健康维度分数">
      <button v-for="d in dimensions" :key="d.id" type="button" :class="{active:activeDimension===d.id}" :aria-label="`${d.label} ${d.score??'—'}分，定位到评分依据`" @click="emit('focusDimension',d.id)"><i :class="d.id"></i><span>{{d.label}}</span><strong>{{d.score??'—'}}</strong></button>
    </div>
    <p class="h3d-note">动作依据个人自述或手动选择，仅作状态表达，不作医学判断。</p>
    <p class="h3d-credit">人物模型：Quaternius · CC0 1.0</p>
  </aside>
</template>

<style scoped>
.health-profile-3d{min-height:505px;padding:17px 15px 13px!important;color:#ecf4ff!important;background:linear-gradient(160deg,#0b1d31 0%,#12314d 55%,#0b263b 100%)!important;border-color:#284764!important;box-shadow:inset 0 1px rgba(255,255,255,.05),0 12px 32px rgba(10,36,61,.16)}
.h3d-heading{display:flex;align-items:center;justify-content:space-between;gap:8px;position:relative;z-index:3}.h3d-heading>div>span{font-size:9px;letter-spacing:2.2px;color:#7caedb}.h3d-heading h3{font-size:16px;margin:4px 0 0;color:#f3f8ff}.h3d-status{display:inline-flex;align-items:center;gap:6px;padding:6px 9px;border:1px solid rgba(121,170,218,.2);border-radius:99px;background:rgba(115,160,211,.11);color:#a6ceff;font-size:10px;white-space:nowrap}.h3d-status i{width:6px;height:6px;border-radius:50%;background:currentColor;box-shadow:0 0 0 3px rgba(112,169,236,.15)}.h3d-status.head,.h3d-status.abdomen,.h3d-status.knee,.h3d-status.stress,.h3d-status.tired{color:#ffb39b;background:rgba(219,112,84,.12);border-color:rgba(234,136,105,.22)}.h3d-status.recover{color:#7de0c7;background:rgba(67,188,153,.11);border-color:rgba(67,188,153,.2)}.h3d-subline{display:flex;justify-content:space-between;gap:8px;margin:7px 0 0;color:#8faaca;font-size:10px}.h3d-subline span:last-child{color:#78b3d1;white-space:nowrap}
.h3d-stage{height:252px;position:relative;overflow:hidden;isolation:isolate;border:1px solid rgba(120,169,213,.16);border-radius:15px;margin:8px 0 11px;background:radial-gradient(ellipse at 50% 47%,rgba(35,86,126,.58),rgba(12,36,59,.34) 46%,rgba(9,28,46,.15) 75%,transparent 100%);cursor:grab;touch-action:pan-y}.h3d-stage.dragging{cursor:grabbing}.h3d-stage-light{position:absolute;left:50%;top:22%;width:145px;height:165px;transform:translateX(-50%);border-radius:50%;background:radial-gradient(ellipse,rgba(84,185,235,.16),rgba(70,134,191,.06) 55%,transparent 78%);filter:blur(4px);pointer-events:none}.h3d-canvas{position:absolute;inset:0;width:100%;height:100%;display:block;outline:none}.h3d-canvas:focus-visible{box-shadow:inset 0 0 0 2px #6bb7ff;border-radius:14px}.h3d-loading{position:absolute;inset:0;display:flex;flex-direction:column;gap:9px;align-items:center;justify-content:center;color:#9bb6d3;font-size:10px;pointer-events:none}.h3d-loading i{width:23px;height:23px;border:2px solid rgba(117,177,224,.18);border-top-color:#64c9df;border-radius:50%;animation:h3d-spinner .8s linear infinite}.h3d-load-error{padding:20px;text-align:center;line-height:1.7;color:#ffd0c2}.h3d-region-chip{position:absolute;top:11px;left:11px;display:flex;align-items:center;gap:6px;padding:6px 8px;border:1px solid rgba(255,177,143,.23);border-radius:999px;background:rgba(27,45,62,.76);backdrop-filter:blur(7px);color:#ffc3a9;font-size:9px}.h3d-region-chip i{width:6px;height:6px;border-radius:50%;background:#ff926d;box-shadow:0 0 10px #ff916b}.h3d-rotate-controls{position:absolute;right:9px;bottom:28px;z-index:2;display:flex;gap:5px}.h3d-rotate-controls button{width:28px;height:28px;border:1px solid rgba(158,193,224,.25);border-radius:9px;background:rgba(17,42,66,.74);backdrop-filter:blur(7px);color:#c0def4;font-size:14px;cursor:pointer}.h3d-rotate-controls button:hover{border-color:#72b9ee;background:rgba(42,91,128,.84);color:white}.h3d-drag-cue{position:absolute;bottom:8px;left:50%;transform:translateX(-50%);z-index:2;display:flex;align-items:center;gap:5px;color:#92abc5;font-size:9px;white-space:nowrap;pointer-events:none}.h3d-drag-cue i{font-style:normal;color:#72c7e4;font-size:13px}
.h3d-state-head{display:flex;align-items:center;justify-content:space-between;margin:0 0 7px;color:#a8bfd6;font-size:10px}.h3d-state-head button{border:0;background:transparent;color:#79b7fa;font-size:10px;cursor:pointer}.h3d-modes{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:5px}.h3d-modes button{min-width:0;padding:6px 2px;border:1px solid rgba(144,179,211,.16);border-radius:7px;background:rgba(197,222,245,.045);color:#9eb6ce;font-size:9px;white-space:nowrap;cursor:pointer;transition:all .18s ease}.h3d-modes button:first-child{grid-column:span 2}.h3d-modes button.active{border-color:rgba(102,174,255,.65);background:rgba(68,132,212,.22);color:#d8ebff;box-shadow:inset 0 0 12px rgba(102,174,255,.07)}.h3d-modes button:hover{border-color:rgba(118,188,239,.5);color:#f5f9ff}.h3d-dimensions{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:5px;margin-top:8px}.h3d-dimensions button{min-width:0;height:25px;display:flex;align-items:center;gap:6px;padding:3px 7px;border:1px solid rgba(151,184,215,.15);border-radius:7px;background:rgba(209,229,245,.045);color:#9cb4cc;font-size:9px;text-align:left;cursor:pointer;transition:all .16s}.h3d-dimensions button:hover,.h3d-dimensions button.active{border-color:rgba(115,174,245,.6);background:rgba(63,118,188,.2);color:#e4f1ff}.h3d-dimensions i{width:6px;height:6px;border-radius:50%;background:#75a8fb;flex:none}.h3d-dimensions i.activity{background:#46c5d0}.h3d-dimensions i.nutrition{background:#43c6a2}.h3d-dimensions i.recovery{background:#a78bee}.h3d-dimensions strong{margin-left:auto;color:#f3f8ff;font-size:10px}.h3d-note{text-align:center;color:#92a9c0;font-size:9px;line-height:1.5;margin:8px 0 0}.h3d-credit{text-align:right;color:#6f8aa5;font-size:8px;margin:3px 0 0}
@keyframes h3d-spinner{to{transform:rotate(360deg)}}
@media(max-width:1050px){.health-profile-3d{min-height:470px}.h3d-stage{height:225px}}
@media(max-width:600px){.health-profile-3d{min-height:0;padding:15px!important}.h3d-stage{height:265px}.h3d-modes button{font-size:10px;padding:7px 3px}}
@media(prefers-reduced-motion:reduce){.h3d-loading i{animation:none!important}.h3d-modes button,.h3d-dimensions button{transition:none!important}}
</style>
