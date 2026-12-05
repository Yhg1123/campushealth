<script setup>
import {computed, ref} from 'vue'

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
const manualMode=ref('auto'),yawOffset=ref(0),dragging=ref(false),autoRotate=ref(true)
const dragStart=ref({x:0,yaw:0})
const latestFollowup=computed(()=>props.followups?.[0]||null)
const sourceText=computed(()=>[props.concern,latestFollowup.value?.note].filter(Boolean).join(' '))
const inferredPose=computed(()=>{
  const text=sourceText.value
  if(/头痛|头疼|头晕|偏头痛|脑袋|头部/.test(text))return 'head'
  if(/腹|胃|肚子|恶心|反胃/.test(text))return 'abdomen'
  if(/膝|腿|脚踝|关节|脚痛|扭伤/.test(text))return 'knee'
  if(/疲惫|疲劳|乏力|很累|困倦|睡眠不足/.test(text))return 'tired'
  if(/压力|紧张|焦虑|烦躁|心烦/.test(text))return 'stress'
  if(latestFollowup.value?.trend==='加重')return 'tired'
  if(latestFollowup.value?.trend==='好转')return 'recover'
  return 'rest'
})
const pose=computed(()=>manualMode.value==='auto'?inferredPose.value:manualMode.value)
const poseLabel=computed(()=>({rest:'舒展状态',recover:'恢复状态',tired:'疲惫状态',head:'头部不适',abdomen:'腹部不适',knee:'膝腿不适',stress:'压力紧绷'}[pose.value]))
const statusSource=computed(()=>manualMode.value==='auto'?(props.concern?.trim()||latestFollowup.value?'根据本人填写的健康自述':'可点选状态查看动作'):'状态预览 · 不会保存到健康记录')

function chooseMode(id){manualMode.value=id}
function rotateBy(degrees){yawOffset.value+=degrees}
function beginDrag(event){
  if(event.button!==undefined&&event.button!==0)return
  dragging.value=true;autoRotate.value=false
  dragStart.value={x:event.clientX,yaw:yawOffset.value}
  event.currentTarget.setPointerCapture?.(event.pointerId)
}
function moveDrag(event){if(dragging.value)yawOffset.value=dragStart.value.yaw+(event.clientX-dragStart.value.x)*.75}
function endDrag(){if(dragging.value){dragging.value=false;autoRotate.value=true}}
function handleKey(event){
  if(event.key==='ArrowLeft'){event.preventDefault();rotateBy(-28)}
  if(event.key==='ArrowRight'){event.preventDefault();rotateBy(28)}
  if(event.key===' '){event.preventDefault();autoRotate.value=!autoRotate.value}
}
</script>

<template>
  <aside class="assessment-portrait health-profile-3d" :data-pose="pose" aria-label="可交互的三维健康状态画像">
    <div class="h3d-heading">
      <div><span>3D HEALTH PROFILE</span><h3>生活状态画像</h3></div>
      <span class="h3d-status" :class="pose"><i></i>{{poseLabel}}</span>
    </div>
    <p class="h3d-source">{{statusSource}}</p>
    <div class="h3d-scene" :class="{dragging}" tabindex="0" role="application" aria-label="三维人物，可拖动旋转；键盘左右方向键可调整视角，空格键可暂停或继续自动旋转" @pointerdown="beginDrag" @pointermove="moveDrag" @pointerup="endDrag" @pointercancel="endDrag" @keydown="handleKey">
      <div class="h3d-backdrop"></div>
      <div class="h3d-floor"><span></span><i></i></div>
      <div class="h3d-turntable" :class="{paused:!autoRotate}" aria-hidden="true">
        <div class="h3d-yaw" :style="{transform:`rotateY(${yawOffset}deg)`}">
          <div class="h3d-person" :class="`pose-${pose}`">
            <div class="h3d-person-back"></div>
            <div class="h3d-head">
              <span class="h3d-hair-back"></span>
              <span class="h3d-face">
                <i class="h3d-brow left"></i><i class="h3d-brow right"></i>
                <i class="h3d-eye left"></i><i class="h3d-eye right"></i>
                <i class="h3d-nose"></i><i class="h3d-mouth"></i>
              </span>
              <span class="h3d-hair"></span><span class="h3d-ear left"></span><span class="h3d-ear right"></span>
            </div>
            <span class="h3d-neck"></span>
            <div class="h3d-torso">
              <span class="h3d-torso-front"></span><span class="h3d-torso-back"></span>
              <span class="h3d-torso-side left"></span><span class="h3d-torso-side right"></span>
              <i class="h3d-collar"></i><i class="h3d-shirt-seam"></i>
            </div>
            <span class="h3d-hip"></span>
            <div class="h3d-arm left"><span class="h3d-upper"></span><i class="h3d-elbow"></i><span class="h3d-forearm"></span><b class="h3d-hand"></b></div>
            <div class="h3d-arm right"><span class="h3d-upper"></span><i class="h3d-elbow"></i><span class="h3d-forearm"></span><b class="h3d-hand"></b></div>
            <div class="h3d-leg left"><span class="h3d-thigh"></span><i class="h3d-kneecap"></i><span class="h3d-calf"></span><b class="h3d-shoe"></b></div>
            <div class="h3d-leg right"><span class="h3d-thigh"></span><i class="h3d-kneecap"></i><span class="h3d-calf"></span><b class="h3d-shoe"></b></div>
            <span class="h3d-alert head"></span><span class="h3d-alert abdomen"></span><span class="h3d-alert knee"></span>
            <span class="h3d-breath"></span>
          </div>
        </div>
      </div>
      <span class="h3d-drag-cue"><i>↔</i>拖动旋转</span>
      <div class="h3d-rotate-controls" @pointerdown.stop>
        <button type="button" aria-label="向左旋转人物" title="向左旋转" @click="rotateBy(-35)">↶</button>
        <button type="button" :aria-label="autoRotate?'暂停自动旋转':'继续自动旋转'" :title="autoRotate?'暂停自动旋转':'继续自动旋转'" @click="autoRotate=!autoRotate">{{autoRotate?'Ⅱ':'▶'}}</button>
        <button type="button" aria-label="向右旋转人物" title="向右旋转" @click="rotateBy(35)">↷</button>
      </div>
    </div>
    <div class="h3d-mode-heading"><span>状态体验</span><button v-if="manualMode!=='auto'" type="button" @click="chooseMode('auto')">恢复跟随记录</button></div>
    <div class="h3d-modes" role="group" aria-label="选择人物状态">
      <button v-for="item in modes" :key="item.id" type="button" :class="{active:manualMode===item.id}" :aria-pressed="manualMode===item.id" @click="chooseMode(item.id)">{{item.label}}</button>
    </div>
    <div class="h3d-dimensions" role="group" aria-label="健康维度分数">
      <button v-for="d in dimensions" :key="d.id" type="button" :class="{active:activeDimension===d.id}" :aria-label="`${d.label} ${d.score??'—'}分，定位到评分依据`" @click="emit('focusDimension',d.id)"><i :class="d.id"></i><span>{{d.label}}</span><strong>{{d.score??'—'}}</strong></button>
    </div>
    <p class="h3d-note">姿态只用于展示自述状态，不代表医学诊断；状态体验不会写入健康档案。</p>
  </aside>
</template>

<style scoped>
.health-profile-3d{--h3d-blue:#4d8af4;--h3d-skin:#edc8b0;--h3d-shirt:#8db4ec;--h3d-shirt-dark:#527eaf;--h3d-alert:#ec7979;--h3d-pose-head:0deg;--h3d-pose-body:0deg;--h3d-arm-left:-9deg;--h3d-arm-right:9deg;--h3d-elbow-left:4deg;--h3d-elbow-right:-4deg;--h3d-leg-left:0deg;--h3d-leg-right:0deg;--h3d-head-y:0px;min-height:430px;color:#193957}
.h3d-heading{display:flex;align-items:center;justify-content:space-between;gap:8px;position:relative;z-index:2}.h3d-heading>div>span{font-size:9px;letter-spacing:2.1px;color:#6686b1}.h3d-heading h3{font-size:15px;margin:4px 0 0;color:#193957}.h3d-status{display:inline-flex;align-items:center;gap:6px;padding:5px 8px;border-radius:99px;background:#edf4ff;color:#3573da;font-size:10px;white-space:nowrap}.h3d-status i{width:6px;height:6px;border-radius:50%;background:currentColor;box-shadow:0 0 0 3px rgba(70,130,225,.12)}.h3d-status.head,.h3d-status.abdomen,.h3d-status.knee,.h3d-status.stress,.h3d-status.tired{background:#fff3ed;color:#cb735e}.h3d-status.recover{background:#eaf7f2;color:#29987d}.h3d-source{position:relative;z-index:2;margin:5px 0 0;font-size:10px;color:#8294ac;min-height:14px}
.h3d-scene{height:232px;position:relative;overflow:hidden;perspective:850px;transform-style:preserve-3d;touch-action:pan-y;cursor:grab;outline:none;isolation:isolate}.h3d-scene:focus-visible{border-radius:12px;box-shadow:0 0 0 2px rgba(55,117,239,.45)}.h3d-scene.dragging{cursor:grabbing}.h3d-backdrop{position:absolute;inset:5px 0 15px;border-radius:48% 48% 40% 40%;background:radial-gradient(ellipse at 50% 48%,rgba(255,255,255,.9) 0,rgba(242,248,255,.76) 45%,rgba(229,240,253,.15) 78%,transparent 100%);z-index:-1}.h3d-floor{position:absolute;left:50%;bottom:12px;width:176px;height:46px;transform:translateX(-50%) rotateX(70deg);border:1px solid rgba(74,131,194,.2);border-radius:50%;box-shadow:0 0 0 11px rgba(111,166,226,.035),inset 0 0 13px rgba(85,149,210,.1)}.h3d-floor span{position:absolute;inset:8px 24px;border:1px dashed rgba(71,135,202,.17);border-radius:50%}.h3d-floor i{position:absolute;width:100%;height:1px;top:50%;background:linear-gradient(90deg,transparent,rgba(77,138,204,.2),transparent)}.h3d-turntable{position:absolute;inset:3px 0 0;transform-style:preserve-3d;animation:h3d-turn 24s linear infinite;z-index:1}.h3d-turntable.paused{animation-play-state:paused}.h3d-yaw,.h3d-person{position:absolute;inset:0;transform-style:preserve-3d}.h3d-yaw{transition:transform .12s linear}.h3d-person{width:126px;height:218px;left:50%;top:5px;inset:5px auto auto 50%;transform:translateX(-50%) rotateX(4deg);transform-origin:50% 100%;transition:filter .35s ease}.h3d-person-back{position:absolute;left:38px;top:62px;width:50px;height:92px;border-radius:21px 21px 16px 16px;background:linear-gradient(90deg,#628db8,#9bbbe3 48%,#5a80a8);transform:translateZ(-11px);opacity:.9;box-shadow:inset 0 0 12px rgba(29,68,109,.18)}
.h3d-head{position:absolute;left:42px;top:7px;width:43px;height:51px;border-radius:48% 48% 45% 45%;transform:translateY(var(--h3d-head-y)) rotateZ(var(--h3d-pose-head)) translateZ(11px);transform-style:preserve-3d;background:radial-gradient(ellipse at 32% 30%,#ffe4d0 0,#edc5ad 48%,#c99074 100%);box-shadow:inset -4px -2px 6px rgba(134,83,61,.17),4px 0 0 #d5a88e,0 3px 6px rgba(45,72,109,.12);transition:transform .45s cubic-bezier(.2,.75,.25,1)}.h3d-hair-back{position:absolute;inset:-2px -2px 6px;border-radius:54% 54% 44% 44%;background:linear-gradient(110deg,#243a51,#475e72 65%,#1d3044);transform:translateZ(-8px)}.h3d-face{position:absolute;inset:3px 2px 0;border-radius:48%;transform:translateZ(9px);background:linear-gradient(110deg,rgba(255,237,222,.88),transparent 62%);transition:filter .3s}.h3d-hair{position:absolute;left:0;top:-2px;width:43px;height:20px;border-radius:58% 45% 38% 20%;background:linear-gradient(118deg,#20364c,#40576a 68%,#21374b);transform:translateZ(14px);box-shadow:inset 0 -3px 4px rgba(14,32,49,.22)}.h3d-ear{position:absolute;top:22px;width:8px;height:13px;border-radius:50%;background:#d8a88d;transform:translateZ(1px)}.h3d-ear.left{left:-3px}.h3d-ear.right{right:-3px}.h3d-eye{position:absolute;top:22px;width:3px;height:4px;border-radius:50%;background:#344b5b;transition:all .25s}.h3d-eye.left{left:12px}.h3d-eye.right{right:11px}.h3d-brow{position:absolute;top:18px;width:8px;height:2px;border-radius:3px;background:#6b4d42}.h3d-brow.left{left:9px;transform:rotate(-9deg)}.h3d-brow.right{right:8px;transform:rotate(9deg)}.h3d-nose{position:absolute;left:20px;top:25px;width:4px;height:8px;border-right:1px solid rgba(133,83,67,.55);border-radius:50%;transform:translateZ(1px)}.h3d-mouth{position:absolute;left:16px;top:37px;width:11px;height:4px;border-bottom:1.5px solid #a86d68;border-radius:50%;transition:all .25s}.h3d-neck{position:absolute;left:56px;top:50px;width:17px;height:25px;border-radius:6px;background:linear-gradient(90deg,#c28e75,#f0cbb3 52%,#d09a7e);transform:translateZ(4px)}
.h3d-torso{position:absolute;left:29px;top:66px;width:68px;height:85px;transform:rotateZ(var(--h3d-pose-body)) translateZ(8px);transform-origin:50% 12%;transform-style:preserve-3d;transition:transform .45s cubic-bezier(.2,.75,.25,1)}.h3d-torso-front,.h3d-torso-back{position:absolute;inset:0;border-radius:21px 21px 15px 15px;clip-path:polygon(21% 0,79% 0,100% 17%,88% 70%,79% 100%,21% 100%,12% 70%,0 17%);background:linear-gradient(100deg,#709bd0 0,#b4cef1 27%,#92b5e7 58%,#608abf 100%);box-shadow:inset 4px 1px 8px rgba(255,255,255,.58),inset -7px -3px 10px rgba(44,85,137,.22)}.h3d-torso-front{transform:translateZ(13px)}.h3d-torso-back{transform:rotateY(180deg) translateZ(13px);background:linear-gradient(90deg,#577da9,#9dbbe1 50%,#52779f)}.h3d-torso-side{position:absolute;top:10px;width:26px;height:65px;border-radius:50%;background:linear-gradient(90deg,#567ea9,#7298c5);transform-style:preserve-3d}.h3d-torso-side.left{left:-3px;transform:rotateY(-90deg) translateZ(9px)}.h3d-torso-side.right{right:-3px;transform:rotateY(90deg) translateZ(9px)}.h3d-collar{position:absolute;left:24px;top:3px;width:20px;height:15px;border-bottom:2px solid rgba(244,249,255,.8);border-radius:0 0 50% 50%;transform:translateZ(15px)}.h3d-shirt-seam{position:absolute;left:33px;top:18px;height:61px;border-left:1px solid rgba(236,245,255,.34);transform:translateZ(14px)}.h3d-hip{position:absolute;left:39px;top:141px;width:48px;height:28px;border-radius:10px 10px 18px 18px;background:linear-gradient(90deg,#4d729d,#799fc9 42%,#4c709a);transform:translateZ(7px)}
.h3d-arm{position:absolute;top:73px;width:22px;height:80px;transform-style:preserve-3d;transform-origin:50% 7px;transition:transform .45s cubic-bezier(.2,.75,.25,1)}.h3d-arm.left{left:22px;transform:rotateZ(var(--h3d-arm-left)) translateZ(7px)}.h3d-arm.right{right:22px;transform:rotateZ(var(--h3d-arm-right)) translateZ(6px)}.h3d-upper,.h3d-forearm{position:absolute;left:3px;width:16px;border-radius:99px;background:linear-gradient(90deg,#bb8a75,#f0c9b1 48%,#d09d82);box-shadow:inset -3px 0 3px rgba(138,85,65,.2),3px 0 0 rgba(194,143,119,.65)}.h3d-upper{top:0;height:39px;transform:translateZ(2px)}.h3d-elbow{position:absolute;left:3px;top:33px;width:17px;height:17px;border-radius:50%;background:radial-gradient(circle at 30% 28%,#f1cbb4,#c9957c);transform:translateZ(3px)}.h3d-forearm{top:39px;height:34px;transform-origin:50% 5px;transform:rotateZ(var(--h3d-elbow-left)) translateZ(4px)}.h3d-arm.right .h3d-forearm{transform:rotateZ(var(--h3d-elbow-right)) translateZ(4px)}.h3d-hand{position:absolute;left:3px;top:68px;width:17px;height:17px;border-radius:48% 48% 55% 55%;background:linear-gradient(90deg,#c18d74,#f0c9b0 55%,#d3a086);transform:translateZ(5px)}
.h3d-leg{position:absolute;top:158px;width:27px;height:78px;transform-style:preserve-3d;transform-origin:50% 4px;transition:transform .45s cubic-bezier(.2,.75,.25,1)}.h3d-leg.left{left:37px;transform:rotateZ(var(--h3d-leg-left)) translateZ(7px)}.h3d-leg.right{right:37px;transform:rotateZ(var(--h3d-leg-right)) translateZ(-1px)}.h3d-thigh,.h3d-calf{position:absolute;left:2px;width:23px;border-radius:13px;background:linear-gradient(90deg,#4f7198,#8fafd4 43%,#5d81a8);box-shadow:inset -4px 0 5px rgba(32,69,107,.2)}.h3d-thigh{top:0;height:38px;transform:translateZ(3px)}.h3d-kneecap{position:absolute;left:6px;top:32px;width:16px;height:17px;border-radius:50%;background:radial-gradient(circle at 30% 30%,#91b3da,#5f84ad);transform:translateZ(6px)}.h3d-calf{top:43px;height:32px;transform:translateZ(2px)}.h3d-shoe{position:absolute;left:-4px;top:67px;width:31px;height:13px;border-radius:10px 14px 5px 5px;background:linear-gradient(180deg,#f7f9fc,#cad8e9);transform:translateZ(7px);box-shadow:0 3px 0 #7e98b5}
.h3d-alert{position:absolute;display:none;width:17px;height:17px;border:1px solid rgba(226,106,106,.45);border-radius:50%;background:radial-gradient(circle,rgba(255,112,112,.36),rgba(255,112,112,.03) 70%);box-shadow:0 0 0 5px rgba(235,113,113,.07);animation:h3d-pulse 1.7s ease-in-out infinite;z-index:8}.h3d-alert.head{left:82px;top:21px}.h3d-alert.abdomen{left:55px;top:105px}.h3d-alert.knee{left:39px;top:177px}.h3d-breath{position:absolute;left:42px;top:89px;width:43px;height:42px;border:1px solid rgba(238,122,104,.34);border-radius:50%;opacity:0;transform:translateZ(18px);transition:opacity .2s}
.h3d-person.pose-tired{--h3d-pose-head:13deg;--h3d-head-y:5px;--h3d-pose-body:8deg;--h3d-arm-left:-3deg;--h3d-arm-right:4deg;filter:saturate(.78)}.pose-tired .h3d-eye{height:2px;top:24px}.pose-tired .h3d-mouth{height:6px;border:1px solid #a86d68;border-top:0;top:35px}.pose-tired .h3d-breath{opacity:.7;border-color:rgba(109,151,194,.3);animation:h3d-breathe 4s ease-in-out infinite}.h3d-person.pose-head{--h3d-pose-head:-12deg;--h3d-arm-left:-112deg;--h3d-arm-right:7deg;--h3d-elbow-left:0deg;--h3d-pose-body:4deg}.pose-head .h3d-alert.head{display:block}.pose-head .h3d-brow{top:19px}.pose-head .h3d-mouth{width:8px;left:17px}.h3d-person.pose-abdomen{--h3d-pose-body:9deg;--h3d-pose-head:8deg;--h3d-arm-left:-49deg;--h3d-arm-right:47deg;--h3d-elbow-left:95deg;--h3d-elbow-right:-96deg}.pose-abdomen .h3d-alert.abdomen{display:block}.pose-abdomen .h3d-breath{opacity:.8;animation:h3d-breathe 2.5s ease-in-out infinite}.h3d-person.pose-knee{--h3d-pose-body:-4deg;--h3d-arm-left:-10deg;--h3d-arm-right:40deg;--h3d-leg-left:-3deg;--h3d-leg-right:13deg}.pose-knee .h3d-alert.knee{display:block}.pose-knee .h3d-leg.right .h3d-kneecap{background:radial-gradient(circle,#ffd8a5,#e8a75d);box-shadow:0 0 12px rgba(228,154,83,.55)}.h3d-person.pose-stress{--h3d-pose-head:-4deg;--h3d-pose-body:4deg;--h3d-arm-left:-131deg;--h3d-arm-right:131deg;--h3d-elbow-left:15deg;--h3d-elbow-right:-15deg}.pose-stress .h3d-alert.head{display:block;left:71px;top:21px}.pose-stress .h3d-breath{opacity:.8;animation:h3d-breathe 1.8s ease-in-out infinite}.h3d-person.pose-recover{--h3d-pose-head:-2deg;--h3d-pose-body:-1deg;filter:saturate(1.06)}.pose-recover .h3d-breath{opacity:.55;border-color:rgba(54,174,140,.42);animation:h3d-breathe 4.6s ease-in-out infinite}
.h3d-drag-cue{position:absolute;left:50%;bottom:3px;transform:translateX(-50%);display:flex;align-items:center;gap:4px;color:#7b91ad;font-size:9px;white-space:nowrap;z-index:3;pointer-events:none}.h3d-drag-cue i{font-style:normal;font-size:14px;color:#4381d3}.h3d-rotate-controls{position:absolute;right:3px;bottom:1px;z-index:4;display:flex;gap:4px}.h3d-rotate-controls button{width:25px;height:25px;border:1px solid #dce8f6;background:rgba(255,255,255,.88);border-radius:8px;color:#587ba7;font-size:13px;cursor:pointer;box-shadow:0 2px 7px rgba(43,81,126,.06)}.h3d-rotate-controls button:hover{border-color:#9abcf0;color:#2869d5;background:white}
.h3d-mode-heading{display:flex;align-items:center;justify-content:space-between;margin:0 0 7px;color:#647d9b;font-size:10px}.h3d-mode-heading button{border:0;background:transparent;color:#3475ef;font-size:10px;cursor:pointer}.h3d-modes{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:5px}.h3d-modes button{min-width:0;padding:6px 3px;border:1px solid #dfe9f6;border-radius:7px;background:rgba(255,255,255,.88);color:#637b98;font-size:9px;white-space:nowrap;cursor:pointer;transition:all .18s ease}.h3d-modes button:first-child{grid-column:span 2}.h3d-modes button.active{border-color:#8fb5f0;background:#edf4ff;color:#2865ca;box-shadow:0 2px 7px rgba(49,104,188,.09)}.h3d-modes button:hover{border-color:#adc8eb}.h3d-note{text-align:center;color:#8999ae;font-size:9px;line-height:1.55;margin:7px 0 0}
.h3d-dimensions{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:5px;margin-top:6px}.h3d-dimensions button{min-width:0;height:26px;display:flex;align-items:center;gap:6px;padding:3px 7px;border:1px solid #e2ebf6;border-radius:7px;background:rgba(255,255,255,.72);color:#6f849f;font-size:9px;text-align:left;cursor:pointer;transition:all .16s}.h3d-dimensions button:hover,.h3d-dimensions button.active{border-color:#9bbcf0;background:#eff5ff;color:#326ed0}.h3d-dimensions i{width:6px;height:6px;border-radius:50%;background:#4d86e8;flex:none}.h3d-dimensions i.activity{background:#32a5ad}.h3d-dimensions i.nutrition{background:#32a787}.h3d-dimensions i.recovery{background:#8d77d2}.h3d-dimensions strong{margin-left:auto;color:#193957;font-size:10px}
@keyframes h3d-turn{from{transform:rotateY(0deg)}to{transform:rotateY(360deg)}}@keyframes h3d-pulse{0%,100%{transform:scale(.82);opacity:.6}50%{transform:scale(1.25);opacity:1}}@keyframes h3d-breathe{0%,100%{transform:translateZ(18px) scale(.88);opacity:.35}50%{transform:translateZ(18px) scale(1.08);opacity:.82}}
@media(max-width:1050px){.health-profile-3d{min-height:390px}.h3d-scene{height:200px}.h3d-mode-heading{margin-top:0}}
@media(max-width:600px){.health-profile-3d{min-height:390px}.h3d-scene{height:215px}.h3d-modes button{font-size:10px;padding:7px 3px}}
@media(prefers-reduced-motion:reduce){.h3d-turntable{animation:none!important}.h3d-alert,.h3d-breath{animation:none!important}.h3d-head,.h3d-torso,.h3d-arm,.h3d-leg,.h3d-modes button{transition:none!important}}
</style>
