<script setup>
// 【前端】【活动海报】管理工作台活动和登录页轮播，处理图片与展示时间。
import {computed,ref,watch,nextTick} from 'vue'
import {state,saveEntity,toggleEntity,confirmAction,DEMO_DAY} from '../store'
import {api} from '../api.mjs'
import {bannerOptions} from '../banner-media'
import UiIcon from './UiIcon.vue'
import ActivityPoster from './ActivityPoster.vue'
import LoginPosterPreview from './LoginPosterPreview.vue'
import {loginOptions} from '../login-media'
import RecordDrawer from './RecordDrawer.vue'
const kind=ref(''),editor=ref(null),original=ref(null),busy=ref(false),uploading=ref(false),error=ref(''),fileInput=ref(null)
const errorPanel=ref(null)
watch(error,async value=>{if(value){await nextTick();errorPanel.value?.focus();errorPanel.value?.scrollIntoView({block:'nearest'})}})
const kinds=[{id:'booking',label:'体检活动',icon:'calendar',hint:'关联科室、项目与预约时段'},{id:'survey',label:'问卷提醒',icon:'clipboard',hint:'提醒填写，可自动隐藏已提交内容'},{id:'notice',label:'校园公告',icon:'bell',hint:'发布通知与完整活动说明'}]
const placement=ref('home'),mobilePreview=ref(false)
// 【前端】【活动与海报】根据展示位置切换工作台活动和登录页海报，两类列表分别维护。
const isLogin=computed(()=>placement.value==='login')
const entity=computed(()=>isLogin.value?'login-banners':'banners')
const collection=computed(()=>isLogin.value?state.loginBanners:state.banners)
const posters=computed(()=>isLogin.value||!kind.value?collection.value:collection.value.filter(b=>b.kind===kind.value))
const departments=computed(()=>state.hospitals.filter(h=>h.enabled&&h.kind==='campus'))
const types=computed(()=>state.examTypes.filter(t=>t.enabled))
const slots=computed(()=>state.schedules.filter(s=>s.status==='开放'&&s.date>=(state.serverDate||DEMO_DAY)&&(!editor.value.hospitalId||s.hospitalId===editor.value.hospitalId)&&(!editor.value.typeId||s.typeId===editor.value.typeId)))
const surveys=computed(()=>state.surveys.filter(s=>s.status==='已发布'))
const displayCount=computed(()=>collection.value.filter(b=>b.displayStatus==='展示中').length)
// 【前端】【登录页海报】编辑时按展示位置初始化图片、文案、展示期限和跳转设置。
function edit(row){
  error.value=''
  mobilePreview.value=false
  original.value=row||null
  if(row){editor.value={...row};return}
  const common={title:'',subtitle:'',sort:Math.min(20,collection.value.length+1),enabled:true,imageId:'',imageUrl:'',startsOn:'',endsOn:''}
  editor.value=isLogin.value
    ? {...common,label:'',secondLine:'',theme:'running'}
    : {...common,kind:kind.value||'booking',theme:'teal',presentation:'cover',hospitalId:'',typeId:'',scheduleId:'',surveyId:'',hideCompleted:true,content:'',buttonText:''}
}
function changeKind(value){editor.value.kind=value;editor.value.buttonText='';editor.value.actionText='';editor.value.scheduleId='';editor.value.hospitalId='';editor.value.typeId='';editor.value.surveyId=''}
function targetChanged(){editor.value.scheduleId=''}
function chooseSlot(){const s=state.schedules.find(s=>s.id===editor.value.scheduleId);if(s){editor.value.hospitalId=s.hospitalId;editor.value.typeId=s.typeId}}
function preset(){editor.value.imageId='';editor.value.imageUrl='';if(editor.value.presentation==='poster')editor.value.presentation='cover'}
async function upload(event){const file=event.target.files?.[0];event.target.value='';if(!file)return;error.value='';if(file.size>4*1024*1024){error.value='图片不能超过4MB。';return}uploading.value=true;try{const body=new FormData();body.append('file',file);const image=await api('/poster-images',{method:'POST',body,timeout:60000});editor.value.imageId=image.id;editor.value.imageUrl=image.url}catch(e){error.value=e.message}finally{uploading.value=false}}
// 【前端】 【活动与海报】保存海报时根据展示位置选择 banners 或 login-banners。
async function save(){error.value='';busy.value=true;try{await saveEntity(entity.value,original.value,editor.value);editor.value=null}catch(e){error.value=e.message}finally{busy.value=false}}
function toggle(row){
  const target=entity.value
  const hint=isLogin.value?'登录页海报对所有访客公开，展示时间以设置的日期为准。':'设置会同步到学生首页。'
  confirmAction(row.enabled?'停用这张海报':'启用这张海报',hint,()=>toggleEntity(target,row),'确认更改')
}
</script>
<template>
 <section class="poster-manager">
  <div class="poster-toolbar panel">
    <div>
      <div class="poster-placement" role="group" aria-label="展示位置">
        <button :aria-pressed="!isLogin" @click="placement='home'"><UiIcon name="home" :size="16"/>学生首页</button>
        <button :aria-pressed="isLogin" @click="placement='login'"><UiIcon name="image" :size="16"/>登录页</button>
      </div>
      <p v-if="isLogin && !displayCount">暂无海报展示，登录页仅显示平台名称和登录入口。</p>
      <p v-else>{{displayCount}} 张正在展示 · {{isLogin?'所有访客可见，按顺序每 5 秒切换':'可设置体检预约、问卷提醒和校园公告'}}</p>
    </div>
    <button class="btn btn-primary" @click="edit()"><UiIcon name="plus" :size="17"/>{{isLogin?'新建登录海报':'新建活动海报'}}</button>
  </div>
  <div v-if="!isLogin" class="poster-filters" aria-label="海报分类">
    <button :class="{active:!kind}" @click="kind=''">全部海报 <span>{{state.banners.length}}</span></button>
    <button v-for="k in kinds" :key="k.id" :class="{active:kind===k.id}" @click="kind=k.id"><UiIcon :name="k.icon" :size="15"/>{{k.label}}</button>
  </div>
  <div class="poster-grid">
    <article v-for="b in posters" :key="b.id" :data-banner-id="b.id" class="panel banner-card">
      <LoginPosterPreview v-if="isLogin" :banner="b"/>
      <ActivityPoster v-else :banner="b" preview/>
      <div class="poster-card-info">
        <div class="poster-card-status">
          <span class="poster-status" :class="{live:b.displayStatus==='展示中'}">{{b.displayStatus}}</span>
          <span>顺序 {{b.sort}}</span>
          <span>{{isLogin?(b.imageId?'自定义图片':loginOptions.find(o=>o.value===b.theme)?.label):kinds.find(k=>k.id===b.kind)?.label}}</span>
        </div>
        <p v-if="!isLogin">{{b.targetLabel}}</p>
        <small>{{b.startsOn||'即日起'}} — {{b.endsOn||'长期展示'}}<template v-if="b.kind==='survey'&&b.hideCompleted"> · 提交后隐藏</template></small>
        <div class="poster-card-actions">
          <button class="btn" @click="edit(b)"><UiIcon name="edit" :size="14"/>编辑</button>
          <button class="btn" @click="toggle(b)">{{b.enabled?'停用':'启用'}}</button>
        </div>
      </div>
    </article>
  </div>
  <div v-if="!posters.length" class="panel poster-empty">
    <UiIcon name="image" :size="30"/><h3>还没有此类海报</h3>
    <p>{{isLogin?'新建海报后，访客可在登录页看到公开内容。':'创建活动，让学生从首页直接预约或填写问卷。'}}</p>
    <button class="btn btn-primary" @click="edit()">创建海报</button>
  </div>
  <RecordDrawer v-if="editor" :title="(original?'编辑':'新建')+(isLogin?'登录海报':'活动海报')"
    :subtitle="isLogin?'登录前公开展示，请勿填写个人信息或上传含有隐私的图片。':'发布到学生健康首页'" @close="!busy&&!uploading&&(editor=null)">
   <form id="poster-editor" class="poster-editor" @submit.prevent="save">
    <p v-if="error" ref="errorPanel" class="form-error" role="alert" tabindex="-1">{{error}}</p>
    <fieldset v-if="!isLogin" :disabled="busy||uploading"><legend>01 · 活动用途</legend><div class="poster-kind-options"><button v-for="k in kinds" :key="k.id" type="button" :class="{selected:editor.kind===k.id}" :aria-pressed="editor.kind===k.id" @click="changeKind(k.id)"><UiIcon :name="k.icon" :size="19"/><strong>{{k.label}}</strong></button></div><p class="field-hint">{{kinds.find(k=>k.id===editor.kind).hint}}</p></fieldset>
    <fieldset :disabled="busy||uploading"><legend>{{isLogin?'01':'02'}} · 海报画面</legend>
      <template v-if="isLogin">
        <div class="poster-placement preview-controls" role="group" aria-label="登录页预览">
          <button type="button" :aria-pressed="!mobilePreview" @click="mobilePreview=false">电脑预览</button>
          <button type="button" :aria-pressed="mobilePreview" @click="mobilePreview=true">手机预览</button>
        </div>
        <LoginPosterPreview :banner="editor" :mobile="mobilePreview"/>
      </template>
      <ActivityPoster v-else :banner="{...editor,actionText:editor.buttonText,deadline:editor.endsOn}" preview/>
      <div class="poster-media-tools"><input ref="fileInput" type="file" accept="image/jpeg,image/png" aria-label="上传海报图片" @change="upload"/><button class="btn" type="button" @click="fileInput.click()"><UiIcon name="image" :size="15"/>{{uploading?'上传中…':editor.imageId?'更换海报':'上传海报图片'}}</button><span>JPG / PNG · 最大4MB</span><button v-if="editor.imageId" type="button" class="link-button" @click="preset">使用内置配图</button></div>
      <div class="poster-fields">
        <label>轮播配图
          <select aria-label="轮播配图" :value="editor.imageId?'uploaded':editor.theme" @change="editor.theme=$event.target.value;preset()">
            <option v-if="editor.imageId" disabled value="uploaded">已上传的图片</option>
            <option v-for="o in isLogin?loginOptions:bannerOptions" :value="o.value" :key="o.value">{{o.label}}</option>
          </select>
        </label>
        <template v-if="isLogin">
          <label>引导短语<input v-model="editor.label" maxlength="18" placeholder="例如：校园健康服务"/></label>
          <label>标题首行<input v-model="editor.title" required maxlength="12" placeholder="必填，最多 12 个字"/></label>
          <label>标题次行<input v-model="editor.secondLine" maxlength="12" placeholder="选填，最多 12 个字"/></label>
          <label class="wide">简短说明<input v-model="editor.subtitle" maxlength="70" placeholder="在电脑登录页的标题下方展示"/></label>
        </template>
        <template v-else>
          <label>展示样式<select aria-label="展示样式" v-model="editor.presentation"><option value="cover">背景配图 + 活动文案</option><option value="poster" :disabled="!editor.imageId">完整海报</option></select></label><label class="wide">活动标题<input v-model="editor.title" required maxlength="160" placeholder="例如：冬季健康体检预约开放"/></label><label class="wide">简短说明<input v-model="editor.subtitle" maxlength="300" placeholder="说明活动对象、地点或注意事项"/></label><label class="wide">公告与活动详情<textarea v-model="editor.content" maxlength="5000" rows="4" placeholder="可填写活动介绍、检查准备、报到地点与流程"></textarea></label>
        </template>
      </div>
    </fieldset>
    <fieldset v-if="!isLogin" :disabled="busy||uploading"><legend>03 · 关联服务</legend><div v-if="editor.kind==='booking'" class="poster-fields"><label>关联科室<select aria-label="关联科室" v-model="editor.hospitalId" @change="targetChanged"><option value="">全部校内科室</option><option v-for="h in departments" :key="h.id" :value="h.id">{{h.name}}</option></select></label><label>体检项目<select aria-label="体检项目" v-model="editor.typeId" @change="targetChanged"><option value="">全部体检项目</option><option v-for="t in types" :key="t.id" :value="t.id">{{t.name}}</option></select></label><label class="wide">指定预约时段<select aria-label="指定预约时段" v-model="editor.scheduleId" @change="chooseSlot"><option value="">不限定时段，学生自行选择日期</option><option v-for="s in slots" :key="s.id" :value="s.id">{{s.date}} {{s.start}}–{{s.end}} · {{state.hospitals.find(h=>h.id===s.hospitalId)?.name}} · {{state.examTypes.find(t=>t.id===s.typeId)?.name}}</option></select></label></div><div v-else-if="editor.kind==='survey'"><label class="poster-label">关联问卷<select aria-label="关联问卷" v-model="editor.surveyId" required><option value="" disabled>选择已发布的问卷</option><option v-for="s in surveys" :key="s.id" :value="s.id">{{s.title}} · V{{s.version}} · {{s.end}} 截止</option></select></label><p v-if="!surveys.length" class="field-hint">请先在问卷管理中发布问卷，再关联海报。</p><label class="poster-check"><input v-model="editor.hideCompleted" type="checkbox"/>学生提交后自动隐藏这张海报</label></div><p v-else class="field-hint">学生点击后阅读完整公告与海报。</p><label class="poster-label">按钮文案<input v-model="editor.buttonText" maxlength="30" :placeholder="{booking:'预约我的体检',survey:'立即填写问卷',notice:'查看公告'}[editor.kind]"/></label></fieldset>
    <fieldset :disabled="busy||uploading"><legend>{{isLogin?'02':'04'}} · 展示设置</legend><div class="poster-fields"><label>开始展示<input v-model="editor.startsOn" type="date" :max="editor.endsOn||undefined"/></label><label>结束展示<input v-model="editor.endsOn" type="date" :min="editor.startsOn||undefined"/></label><label>展示顺序<input v-model.number="editor.sort" type="number" required min="1" max="20"/></label><label>发布状态<select aria-label="发布状态" v-model="editor.enabled"><option :value="true">启用</option><option :value="false">停用，暂不展示</option></select></label></div><p class="field-hint">日期留空表示不限制。{{isLogin?'顺序数字越小越先展示，建议为每张海报设置不同的顺序。':'问卷关闭、到期或关联体检无开放排班时，会自动停止展示。'}}</p></fieldset>
   </form>
   <template #actions><button class="btn" :disabled="busy||uploading" @click="editor=null">取消</button><button class="btn btn-primary" type="submit" form="poster-editor" :disabled="busy||uploading">{{busy?'保存中…':'保存'}}</button></template>
  </RecordDrawer>
 </section>
</template>
<style scoped>
.poster-toolbar{display:flex;justify-content:space-between;align-items:center;padding:20px 24px;gap:16px;margin-bottom:18px}
.poster-toolbar p{font-size:13px;line-height:1.6;color:#647d9b;margin:10px 0 0}
.poster-toolbar>.btn{flex:none}
.poster-placement{display:inline-flex;gap:4px;padding:4px;background:#eff4fb;border-radius:10px}
.poster-placement button{display:flex;align-items:center;justify-content:center;gap:7px;border:0;background:transparent;border-radius:7px;color:#536f91;font-size:14px;font-weight:500;padding:10px 18px;cursor:pointer}
.poster-placement button:hover{color:#245dce}
.poster-placement button[aria-pressed=true]{color:#1e5edb;background:white;box-shadow:0 1px 4px #1b4d951f;font-weight:600}
.poster-card-status+small{display:block;margin-top:10px}
.preview-controls{margin-bottom:14px}
.preview-controls button{font-size:12px;padding:7px 12px}
.poster-filters{display:flex;gap:8px;margin:24px 0 17px;flex-wrap:wrap}.poster-filters button{display:flex;align-items:center;gap:7px;background:transparent;border:1px solid transparent;border-radius:8px;color:#7287a1;padding:10px 15px;cursor:pointer}.poster-filters button.active{background:#fff;border-color:#dce7f8;color:#2e6eed}.poster-filters span{font-size:11px;background:#edf3fe;border-radius:4px;padding:2px 5px}.poster-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:22px}.banner-card{padding:16px;overflow:hidden}.poster-card-info{padding:16px 4px 3px}.poster-card-status{display:flex;gap:12px;align-items:center;font-size:11px;color:#95a2b5}.poster-status{background:#f2f4f8;color:#8191a5;padding:5px 8px;border-radius:5px}.poster-status.live{background:#eaf7f3;color:#208e79}.poster-card-info p{font-size:13px;color:#536f91;margin:16px 0 7px;line-height:1.6}.poster-card-info small{color:#9cabbc;font-size:11px}.poster-card-actions{display:flex;gap:8px;justify-content:flex-end;margin-top:15px}.poster-card-actions .btn{padding:7px 13px;font-size:12px}.poster-empty{text-align:center;padding:50px;color:#8da0b8}.poster-empty p{margin:15px 0 22px;font-size:13px}.poster-editor fieldset{border:0;border-bottom:1px solid #e9eef6;padding:0 0 24px;margin:0 0 24px;min-width:0}.poster-editor legend{font-weight:600;color:#294a6d;margin:0 0 17px;font-size:13px}.poster-kind-options{display:grid;grid-template-columns:repeat(3,1fr);gap:10px}.poster-kind-options button{display:flex;align-items:center;gap:8px;justify-content:center;padding:16px 8px;background:#f7f9fd;border:1px solid #e4ebf6;border-radius:9px;color:#7489a4;cursor:pointer}.poster-kind-options strong{font-size:12px;font-weight:500}.poster-kind-options button.selected{border-color:#92b3f6;background:#eff5ff;color:#2f6fed}.poster-fields{display:grid;grid-template-columns:1fr 1fr;gap:17px 16px}.poster-fields label,.poster-label{display:flex;flex-direction:column;gap:9px;font-size:12px;color:#5f7898}.poster-fields .wide{grid-column:1/-1}.poster-label{margin-top:17px}.poster-fields input,.poster-fields select,.poster-fields textarea,.poster-label input,.poster-label select{width:100%;min-width:0;padding:11px 12px;border:1px solid #dce5f3;border-radius:7px;background:#fff;color:#29496c;font:inherit}.field-hint{font-size:11px;line-height:1.8;color:#92a3b9;margin:11px 0 0}.poster-media-tools{display:flex;align-items:center;gap:10px;flex-wrap:wrap;margin:15px 0 20px}.poster-media-tools input{position:absolute;width:1px;height:1px;opacity:0;pointer-events:none}.poster-media-tools span{font-size:10px;color:#97a6ba}.poster-media-tools .btn{padding:9px 12px;font-size:12px}.poster-check{display:flex;align-items:center;gap:8px;font-size:12px;color:#607b9e;margin-top:15px}.poster-check input{width:15px;height:15px;accent-color:#2f6fed}.poster-editor :deep(.activity-poster){min-height:215px}.poster-editor :deep(.activity-poster h2){font-size:21px}.poster-editor .form-error{position:sticky;bottom:0;background:#fff0ef;padding:12px;border-radius:7px}.poster-editor :disabled{cursor:wait}@media(max-width:1100px){.poster-grid{grid-template-columns:1fr}}@media(max-width:600px){.poster-toolbar{align-items:flex-start;flex-direction:column;padding:20px}.poster-toolbar>.btn{width:100%}.poster-fields{grid-template-columns:1fr}.poster-fields .wide{grid-column:auto}.poster-kind-options{gap:6px}.poster-kind-options button{flex-direction:column}.banner-card{padding:10px}.poster-filters button{padding:9px 10px}}
</style>
