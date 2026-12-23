// 【后端测试】【接口测试】在临时 MySQL 库中启动后端，按角色执行跨模块断言并清理环境。
import {testConsultationClosure} from './test-consultation-closure.mjs'
import {testRiskReviews} from './test-risk-reviews.mjs'
import {testAssistantProgress} from './test-assistant-progress.mjs'
import {testPosters} from './test-posters.mjs'
import {testAssistant} from './test-assistant.mjs'
import {testAttendance} from './test-attendance.mjs'
import {assertDepartmentCatalog} from './test-department-catalog.mjs'
import {startAiTestProvider} from './ai-test-provider.mjs'
import assert from 'node:assert/strict'
import {spawn} from 'node:child_process'
import {mkdir,writeFile,readFile} from 'node:fs/promises'
import {openSync,closeSync} from 'node:fs'
import {join} from 'node:path'
import {randomBytes} from 'node:crypto'
import net from 'node:net'
import {root,jar,buildBackend} from './build.mjs'
import {ensureDatabase,databaseQuery} from './database.mjs'

const checks=[],testName='campus_health_test_'+randomBytes(6).toString('hex'),outDir=join(root,'backend','target')
let child,config,port,fixture,created=false
const delay=ms=>new Promise(done=>setTimeout(done,ms))
const mark=name=>{checks.push(name);console.log('PASS '+name)}
async function available(p){return new Promise(done=>{const s=net.createServer();s.on('error',()=>done(false));s.listen(p,'127.0.0.1',()=>s.close(()=>done(true)))})}
async function start(){const fd=openSync(join(outDir,'integration-server.log'),'a');try{child=spawn('java',['-Dfile.encoding=UTF-8','-Duser.timezone=Asia/Shanghai','-jar',jar],{cwd:root,windowsHide:true,stdio:['ignore',fd,fd],env:{...process.env,CAMPUS_API_PORT:String(port),CAMPUS_MEDIA_ROOT:join(outDir,testName,'media'),CAMPUS_DB_URL:`jdbc:mysql://127.0.0.1:${config.port}/${testName}?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true`,CAMPUS_DB_USER:config.user,CAMPUS_DB_PASSWORD:config.password,CAMPUS_INITIAL_PASSWORD:'Campus@2026',CAMPUS_PROJECT_ID:'integration-test',CAMPUS_HEALTH_INSTANCE:testName,DEEPSEEK_API_KEY:'isolated-ai-fixture',DEEPSEEK_BASE_URL:fixture.url,DEEPSEEK_MODEL:'fixture-chat',CAMPUS_AI_TEST_MODE:'true'}})}finally{closeSync(fd)}for(let i=0;i<120;i++){if(child.exitCode!==null)throw Error('测试后端启动失败，查看 backend/target/integration-server.log');try{const r=await fetch(`http://127.0.0.1:${port}/api/health`,{signal:AbortSignal.timeout(800)});if(r.ok){const health=await r.json();if(health.instanceId===testName&&health.pid===child.pid)return}}catch{}await delay(300)}throw Error('测试后端启动超时')}
async function stop(){if(child&&child.exitCode===null){child.kill();for(let i=0;i<50&&child.exitCode===null;i++)await delay(100)}}
class Client{
 constructor(){this.cookie='';this.csrf=''}
 async request(path,{method='GET',body,headers={},expect=200}={}){const r=await fetch(`http://127.0.0.1:${port}/api`+path,{method,headers:{...(this.cookie?{Cookie:this.cookie}:{}),...(this.csrf?{'X-CSRF-Token':this.csrf}:{}),...(body!==undefined?{'Content-Type':'application/json'}:{}),...headers},...(body!==undefined?{body:JSON.stringify(body)}:{}),signal:AbortSignal.timeout(10000)});const value=await r.json();assert.equal(r.status,expect,`${method} ${path}: ${JSON.stringify(value)}`);return {value,response:r}}
 async login(username,password='Campus@2026',headers={}){const{value,response}=await this.request('/auth/login',{method:'POST',body:{username,password},headers});this.cookie=response.headers.getSetCookie()[0].split(';')[0];this.csrf=value.csrfToken;this.user=value.user;return this}
 async get(path='/workspace'){return(await this.request(path)).value}
 async post(path,body,expect=200){return(await this.request(path,{method:'POST',body,expect})).value}
 async put(path,body,expect=200){return(await this.request(path,{method:'PUT',body,expect})).value}
}
try{
 config=await ensureDatabase();fixture=await startAiTestProvider();await buildBackend();await mkdir(outDir,{recursive:true})
 assert.match(testName,/^campus_health_test_[0-9a-f]+$/)
 await databaseQuery(`CREATE DATABASE ${testName} CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; GRANT ALL PRIVILEGES ON ${testName}.* TO 'campus_health'@'127.0.0.1'`);created=true
 for(let p=18080;p<18100;p++)if(await available(p)){port=p;break}assert.ok(port);await start()
 // 【后端测试】【账号权限】准备学生、医生及管理员测试身份，核对登录后的可见数据。
 // 【后端测试】测试入口 · 账号管理与角色权限测试
 const anonymous=new Client();await anonymous.request('/workspace',{expect:401})
 await anonymous.post('/auth/login',{username:'DEMO-S001',password:'wrong'},401)
 const admin=await new Client().login('DEMO-A001'),s1=await new Client().login('DEMO-S001'),s2=await new Client().login('DEMO-S002'),d1=await new Client().login('DEMO-D001'),d2=await new Client().login('DEMO-D002')
 // 【后端测试】【健康食谱】校验角色、偏好白名单、模型请求内容以及三餐结构。
 const prefs={scene:'校园食堂',taste:'清淡',avoid:['牛奶','花生']}
 await d1.post('/ai/recipes',prefs,403)
 await admin.post('/ai/recipes',prefs,403)
 await s2.post('/ai/recipes',{...prefs,studentId:'S001'},400)
 await s2.post('/ai/recipes',{...prefs,avoid:['其他']},400)
 assert.equal(fixture.calls.length,0)
 const menu=await s2.post('/ai/recipes',prefs)
 assert.equal(menu.breakfast.name,'小米粥配玉米和红薯')
 assert.equal(menu.lunch.ingredients.length,3)
 assert.match(menu.dinner.steps[0],/番茄豆腐/)
 assert.deepEqual(JSON.parse(fixture.calls[0].messages[1].content),prefs)
 assert.equal(fixture.calls[0].response_format.type,'json_object')
 await s2.post('/ai/recipes',prefs,429)
 mark('AI 食谱仅学生可用、只发送所选偏好、分餐展示并限制重复请求')
 // 旧版样例为已到场待录入，不受执行测试时的本地时刻影响。
 await databaseQuery("UPDATE "+testName+".appointments SET arrived_at=NOW(),arrived_by='D001' WHERE id='YY20261129003'")
 // 【后端测试】【管理概览】管理端工作台查询登记学生及服务端时间。
 const initial=await admin.get(),students=initial.users.filter(u=>u.role==='学生')
 assert.deepEqual(students.map(s=>s.name).sort(),['翁子衡','徐锦康','冯靖宸','刘勇志','王子煜','陈键'].sort());assert.equal(initial.serverDate,new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Shanghai'}).format(new Date()));assert.match(initial.serverTime,/^\d{2}:\d{2}:\d{2}$/)
 mark('真实MySQL迁移初始化、六位组员资料与密码登录')
 // 【后端测试】【工作台】同时读两个学生，公共排班一致，个人资料与历史记录严格按本人返回。
 const [compressed,plain,otherStudent]=await Promise.all([
  s1.request('/workspace',{headers:{'Accept-Encoding':'gzip'}}),
  s1.request('/workspace',{headers:{'Accept-Encoding':'identity'}}),
  s2.get()
 ])
 assert.equal(compressed.response.headers.get('content-encoding'),'gzip')
 assert.equal(plain.response.headers.get('content-encoding'),null)
 assert.deepEqual(compressed.value.schedules,plain.value.schedules)
 assert.deepEqual(compressed.value.schedules,otherStudent.schedules)
 // 【后端测试】【健康首页】并发读取两个学生的工作台，验证个人数据互不混入。
 for(const [student,home] of [[s1,compressed.value],[s2,otherStudent]]){
  assert.equal(home.profile.id,student.user.id)
  assert.deepEqual(home.authorizedStudentIds,[student.user.id])
  for(const key of ['appointments','consultations','submissions','records','assessments','referrals','riskReviews']){
   assert.ok(home[key].every(item=>item.studentId===student.user.id),key)
  }
  for(const banner of home.banners.filter(b=>b.submissionId))assert.ok(home.submissions.some(a=>a.id===banner.submissionId))
 }
 mark('工作台压缩前后排班一致，并发读取时个人资料、答卷与档案各自独立')
 assert.ok(initial.logs.some(l=>l.action==='登录系统'&&l.detail==='以管理员身份登录校园健康平台'))
 assert.deepEqual((await s1.get()).logs,[])
 assert.deepEqual((await d1.get()).logs,[])
 const numbers=new Set()
 for(const a of initial.appointments){
  const slot=initial.schedules.find(s=>s.id===a.scheduleId)
  assert.ok(a.appointmentNumber.startsWith((slot.date+slot.start).replace(/[-:]/g,'')))
  assert.match(a.appointmentNumber,/^[0-9]{14,}$/)
  numbers.add(a.appointmentNumber)
 }
 assert.equal(numbers.size,initial.appointments.length)
 const catalogIds=assertDepartmentCatalog(initial)
 assert.ok(catalogIds.length>=100)
 for(const slot of initial.schedules.filter(s=>s.id.startsWith('CAT11_')))assert.ok(!initial.schedules.some(other=>other.id!==slot.id&&other.doctorId===slot.doctorId&&other.date===slot.date&&other.status==='开放'&&other.start<slot.end&&other.end>slot.start),'新增排班不得重复占用同一医生的时间')
 assert.equal(Number(await databaseQuery(`SELECT COUNT(*) FROM ${testName}.service_catalog_references`)),3)
 assert.equal(initial.users.filter(u=>u.name.endsWith('接诊组')).length,3)
 mark('科室服务目录每科五类服务与充足未来排班、同科室医生关联、时长容量和来源记录')
 await testAttendance({admin,student:s1,doctor:d1,other:d2,databaseQuery,schema:testName,mark})
 // 【后端测试】【个人资料】单独更新性别时，其他健康信息保持不变。
 const profileBefore=await s1.get();assert.equal(profileBefore.profile.medicalHistory,'');assert.equal(profileBefore.profile.currentConcern,'');assert.deepEqual(profileBefore.healthFollowups,[])
 const healthContext={name:profileBefore.profile.name,phone:profileBefore.profile.phone,gender:'未填写',birth:'',allergy:'无',emergency:'',medicalHistory:'隔离测试：既往情况，仅供接口验证。',currentConcern:'隔离测试：近几天持续观察的情况。'}
 await s1.put('/profile',healthContext);let ownProfile=await s1.get();assert.equal(ownProfile.profile.medicalHistory,healthContext.medicalHistory);assert.equal(ownProfile.profile.currentConcern,healthContext.currentConcern);assert.equal((await admin.get('/admin/students/S001/profile')).medicalHistory,undefined)
 const peerBefore=(await s2.get()).profile
 for(const gender of ['男','女','其他','未填写']){
  assert.deepEqual(await s1.put('/profile/gender',{gender}),{gender})
  assert.deepEqual((await s1.get()).profile,{...ownProfile.profile,gender})
 }
 await admin.put('/profile/gender',{gender:'女'},403)
 await d1.put('/profile/gender',{gender:'男'},403)
 await s1.put('/profile/gender',{gender:'无效'},400)
 await s1.put('/profile/gender',{gender:'女',userId:peerBefore.id},400)
 assert.deepEqual((await s2.get()).profile,peerBefore)
 assert.deepEqual((await s1.get()).profile,ownProfile.profile)
 mark('学生独立保存性别，保留健康背景并校验身份与字段范围')
 // 【后端测试】【健康跟进】检查学生记录的提交条件和工作台回显。
 await admin.post('/health-followups',{trend:'差不多',note:'越权测试'},403);await s1.post('/health-followups',{trend:'未知状态',note:'无效趋势'},400);await s1.post('/health-followups',{trend:'好转',note:''},400)
 await s1.post('/health-followups',{trend:'好转',note:'隔离测试：今天的情况有所减轻。'});ownProfile=await s1.get();assert.equal(ownProfile.healthFollowups.length,1);assert.equal(ownProfile.healthFollowups[0].trend,'好转');assert.equal((await s2.get()).healthFollowups.length,0)
 mark('个人既往情况与当前关注写入MySQL、自我记录保存及学生间数据隔离')
 // 【后端测试】【问诊管理】管理员读取预置问诊及 AI 交接数据，核对预置标记。
 const dialogueExamples=initial.consultations.filter(c=>c.id.startsWith('CDLG_'));assert.equal(dialogueExamples.length,12);assert.ok(dialogueExamples.every(c=>c.isSimulated&&c.status==='已结束'&&!c.aiEnabled&&c.messages.length===7));assert.ok(dialogueExamples.every(c=>c.messages.filter(m=>m.sender==='AI助手').length===2&&c.messages.filter(m=>m.sender==='AI助手').every(m=>m.model==='local-example'&&m.content.startsWith('课程模拟 · AI候诊示例'))));assert.ok(dialogueExamples.every(c=>c.aiBrief?.example&&c.aiBrief.text.includes('课程模拟交接示例')));assert.ok((await s1.get()).consultations.filter(c=>c.id.startsWith('CDLG_S001_')).length===2)
 mark('课程模拟多轮问诊、预置AI回复与交接摘要明确标识，全部只读且不调用模型')
 const impersonation=await anonymous.post('/auth/login',{username:'DEMO-S001',password:'Campus@2026',role:'admin'});assert.equal(impersonation.user.role,'student')
 const staffPassword='Init9'+randomBytes(12).toString('hex')
 // 【后端测试】【人员与账号】验证医生和管理员的建号权限及角色限制。
 for(const [role,label,username] of [['doctor','医生','ASSIGNEDDOC001'],['admin','管理员','ASSIGNEDADMIN001']]){
  const person={name:'分配账号测试'+label,phone:'18812345678',department:'校医院',hospitalId:'H001'}
  const denied=await anonymous.request('/auth/register',{method:'POST',expect:400,body:{
   ...person,role,username,password:staffPassword,confirmPassword:staffPassword
  }})
  assert.match(denied.value.message,/仅限学生/)
  assert.equal(denied.response.headers.get('set-cookie'),null)
  const payload={...person,role:label,number:username,enabled:true,initialPassword:staffPassword}
  await anonymous.post('/admin/users',payload,401)
  await s1.post('/admin/users',payload,403)
  await d1.post('/admin/users',payload,403)
  assert.ok(!(await admin.get()).users.some(u=>u.number===username),'拒绝的申请不能生成账号')
  if(role==='doctor'){
   // 【后端测试】【医生管理】验证接诊科室与外聘来源，停用或解除关联前检查业务限制。
   await admin.post('/admin/users',{...payload,hospitalId:'H002'},400)
   await admin.post('/admin/users',{...payload,externalHospitalId:'H001'},400)
   payload.externalHospitalId='H002'
  } else await admin.post('/admin/users',{...payload,externalHospitalId:'H002'},400)
  const assignedId=(await admin.post('/admin/users',payload)).id
  if(role==='doctor'){
   const directory=await admin.get(), linked=directory.users.find(u=>u.id===assignedId), partner=directory.hospitals.find(h=>h.id==='H002')
   assert.equal(linked.externalHospitalId,partner.id)
   const visit=(await s1.get()).doctorAvailability.find(d=>d.id===assignedId)
   assert.equal(visit.externalHospitalName,partner.name)
   assert.equal(visit.hospitalId,'H001')
   await admin.post('/admin/hospitals/H002/status',{version:partner.version,enabled:false},409)
   await admin.put('/admin/users/'+assignedId,{...linked,externalHospitalId:''})
   const afterUnlink=await admin.get()
   assert.ok(!afterUnlink.users.find(u=>u.id===assignedId).externalHospitalId)
   const change=afterUnlink.logs.find(l=>l.action==='更新账号'&&l.target===assignedId)
   assert.ok(change.detail.includes(linked.name)&&change.detail.includes('所属院外机构'))
   assert.ok(!change.detail.includes(staffPassword)&&!change.detail.includes(linked.phone))
   mark('外聘医生关联、解除、校内接诊边界与协作机构停用保护')
  }
  const assigned=await new Client().login(username,staffPassword)
  assert.equal(assigned.user.role,role)
  assert.equal(assigned.user.mustChangePassword,true)
  assert.equal(assigned.user.hospitalId,role==='doctor'?'H001':'')
 }
 mark('拒绝公开注册医生及管理员，只有管理员能分配账号，首次登录须改密')
 // 【后端测试】【健康档案】核对学生和管理员读取档案时的权限范围。
 // 【后端测试】【授权健康档案】比较各角色获取学生资料和健康档案时的可见范围。
 await s1.request('/admin/students/S002/profile',{expect:403});assert.equal((await admin.get('/admin/students/S002/profile')).id,'S002')
 await s1.post('/appointments',{scheduleId:'SC003'},409).then(value=>assert.match(value.message,/院外/));await admin.post('/admin/schedules',{hospitalId:'H002',typeId:'E001',doctorId:'D002',date:initial.serverDate,start:'00:00',end:'23:59',capacity:2,status:'开放'},400)
 mark('自动识别数据库身份、科室预约范围及档案访问控制')

 const simulated=initial.submissions.filter(s=>s.id.startsWith('CHSIM_'));assert.equal(simulated.length,18);assert.ok(simulated.every(s=>s.status==='模拟已归档'));assert.equal(initial.assessments.filter(a=>a.id.startsWith('CHPG_')&&a.isSimulated&&a.dimensions.length===4).length,18)
 const lifestyle=initial.surveys.find(s=>s.id==='CHLIFE_V3');assert.equal(lifestyle.questions.length,10);assert.equal(lifestyle.assessmentMethod,'campus-lifestyle-v1');assert.ok(lifestyle.questions.filter(q=>q.scoring).every(q=>q.required&&q.type==='单选'))
 const lifestyleAnswers={sleep_duration:'7小时及以上',sleep_regular:'6至7天',activity_minutes:'不足30分钟',active_breaks:'很少',meals:'2至3天',vegetables:'6至7天',stress_frequency:'几乎没有',recovery:'经常',support:[],note:''}
 const fakeMethod={...lifestyle,id:null,seriesCode:'',title:'四维配置校验',assessmentEnabled:false};await admin.post('/surveys',fakeMethod,400)
 for(const mutate of [v=>v.questions.filter(q=>q.scoring?.dimension==='nutrition').forEach(q=>delete q.scoring),v=>v.questions[0].scoring.scores[0]=-1,v=>v.questions[0].scoring.scores.pop(),v=>v.questions[0].required=false]){const v=structuredClone({...fakeMethod,assessmentEnabled:true});mutate(v);await admin.post('/surveys',v,400)}

 const lifestyleSubmission=await s2.post('/surveys/CHLIFE_V3/submissions',{version:3,answers:lifestyleAnswers,isSimulated:true,score:100,dimensions:[{id:'activity',score:100}]})
 let lifecycle=(await s2.get()).submissions.find(s=>s.id===lifestyleSubmission.id);assert.equal(lifecycle.isSimulated,false);assert.equal(lifecycle.status,'待审核');assert.ok(!(await s2.get()).assessments.some(a=>a.submissionId===lifecycle.id))
 await d2.post('/submissions/'+lifecycle.id+'/review',{approve:true},403);await d1.post('/submissions/'+lifecycle.id+'/review',{approve:true,comment:'隔离库四维评分验证。'})
 // 【后端测试】【评级与风险提示】核对学生本人评估的分值、维度和来源。
 const result=(await s2.get()).assessments.find(a=>a.submissionId===lifecycle.id);assert.equal(result.score,72);assert.equal(result.isSimulated,false);assert.deepEqual(result.dimensions.map(d=>d.score),[100,25,75,88]);assert.equal(result.dimensions.find(d=>d.id==='recovery').evidence[0].score,100);assert.equal(result.ruleSnapshot.weights.activity,25);assert.equal(result.surveySnapshot.seriesCode,'CHLIFE')
 const cloned=structuredClone(lifestyle);cloned.id=null;cloned.seriesCode='';cloned.title='独立新版四维问卷';cloned.questions[0].scoring.scores=[5,10,15];const copy=await admin.post('/surveys',cloned);await admin.post('/surveys/'+copy.id+'/publish');assert.equal((await s2.get()).assessments.find(a=>a.id===result.id).dimensions[0].score,100)
 const feedback=initial.surveys.find(s=>s.id==='CH_SERVICE'),feedbackAnswers=Object.fromEntries(feedback.questions.map(q=>[q.id,q.type==='多选'?[q.options[0]]:q.type==='文本'?'反馈验证':q.options[0]]));const feedbackSubmission=await s2.post('/surveys/'+feedback.id+'/submissions',{version:1,answers:feedbackAnswers});await d1.post('/submissions/'+feedbackSubmission.id+'/review',{approve:true});const afterFeedback=await s2.get();assert.ok(!afterFeedback.assessments.some(a=>a.submissionId===feedbackSubmission.id));assert.equal(afterFeedback.records.find(r=>r.sourceId===feedbackSubmission.id).type,'问卷反馈')
 mark('模拟数据明确标识且不阻止真实填写、四维正反向评分、配置校验与审核权限')
 mark('问卷评分快照保持、客户端不能伪造分数或模拟标记、服务反馈不生成健康风险')

 const own=await s1.get();assert.equal(own.users.filter(u=>u.role==='学生').length,1);assert.ok(own.appointments.every(a=>a.studentId==='S001'));assert.ok(own.records.every(a=>a.studentId==='S001'));assert.ok(!JSON.stringify(own).includes('徐锦康'))
 await s1.request('/health-records/S002',{expect:403});await s1.post('/admin/hospitals',{name:'unauthorized'},403)
 await s1.request('/consultations',{method:'POST',body:{subject:'test',content:'test'},headers:{'X-CSRF-Token':''},expect:403})
 for(const origin of ['null','https://browser-preview.example',`http://127.0.0.1:${port}`]){
  const compatible=await new Client().login('DEMO-S001','Campus@2026',{Origin:origin});assert.equal((await compatible.get()).profile.id,'S001')
  await compatible.request('/consultations',{method:'POST',body:{subject:'test',content:'test'},headers:{Origin:origin,'X-CSRF-Token':''},expect:403})
  await compatible.request('/auth/logout',{method:'POST',headers:{Origin:origin}});await compatible.request('/workspace',{expect:401})
 }
 await anonymous.request('/auth/login',{method:'POST',body:{username:'DEMO-A001',password:'wrong'},headers:{Origin:'null'},expect:401})
 mark('学生数据隔离、角色越权、CSRF及取消来源拦截后的登录与退出')
 // 【后端测试】【体检预约】验证最后一个名额的并发争抢和取消后的名额释放。
 // 【后端测试】测试入口 · 体检预约业务异常场景测试
 const date=new Date(initial.serverDate+'T12:00:00Z');date.setUTCDate(date.getUTCDate()+3);const future=date.toISOString().slice(0,10)
 const schedule=await admin.post('/admin/schedules',{hospitalId:'H001',typeId:'E001',doctorId:'D001',date:future,start:'19:30',end:'20:30',capacity:1,status:'开放'})
 const booked=await Promise.all([s1,s2].map(async client=>{try{return{client,result:await client.post('/appointments',{scheduleId:schedule.id,studentId:'S006'})}}catch(e){assert.match(e.message,/409/);return null}}))
 const winners=booked.filter(Boolean);assert.equal(winners.length,1);const winner=winners[0].client,loser=winner===s1?s2:s1,booking=winners[0].result.id
 let workspace=await admin.get(),ap=workspace.appointments.find(a=>a.id===booking);assert.equal(workspace.schedules.find(s=>s.id===schedule.id).reserved,1);assert.equal(ap.studentId,winner.user.id)
 await loser.post(`/appointments/${booking}/cancel`,{reason:'越权测试',version:ap.version},403)
 // 【后端测试】【预约管理】确认预约时校验版本，取消后核对剩余名额。
 await admin.post(`/appointments/${booking}/confirm`,{version:ap.version});await admin.post(`/appointments/${booking}/confirm`,{version:ap.version},409)
 ap=(await winner.get()).appointments.find(a=>a.id===booking)
 await winner.post(`/appointments/${booking}/cancel`,{reason:'自动化测试取消',version:ap.version});await winner.post(`/appointments/${booking}/cancel`,{reason:'重复取消',version:ap.version},409)
 workspace=await admin.get();assert.equal(workspace.schedules.find(s=>s.id===schedule.id).reserved,0);assert.equal(workspace.appointments.find(a=>a.id===booking).status,'已取消')
 mark('并发抢最后名额、禁止超额、预约确认版本冲突与取消释放')
 // 同一学生同时预约不同科室，最后只能占用一个重叠时段。
 const overlapDate=new Date(date)
 overlapDate.setUTCDate(overlapDate.getUTCDate()+35)
 const testSlot=(hospitalId,doctorId,start,end)=>admin.post('/admin/schedules',{
  hospitalId,doctorId,typeId:'E001',date:overlapDate.toISOString().slice(0,10),start,end,capacity:3,status:'开放'
 })
 const early=await testSlot('H001','D001','08:00','09:00')
 const otherCampus=initial.schedules.find(s=>s.id.startsWith('CAT11_')&&s.hospitalId!=='H001')
 // 【后端测试】【体检排班】在尚无排班的日期同时插入两名医生，核实两个时段都已提交。
 const independent=[]
 for(let i=1;i<=5;i++){
  const day=new Date(overlapDate)
  day.setUTCDate(day.getUTCDate()+i)
  const create=(hospitalId,doctorId)=>admin.post('/admin/schedules',{
   hospitalId,doctorId,typeId:'E001',date:day.toISOString().slice(0,10),start:'14:00',end:'14:30',capacity:3,status:'开放'
  })
  independent.push(...await Promise.all([create('H001','D001'),create(otherCampus.hospitalId,otherCampus.doctorId)]))
 }
 const createdIds=new Set(independent.map(slot=>slot.id))
 assert.equal(createdIds.size,10)
 assert.equal((await admin.get()).schedules.filter(slot=>createdIds.has(slot.id)).length,10)
 mark('不同医生同日同时段并发排班，连续五组均保存两笔')
 const late=await testSlot(otherCampus.hospitalId,otherCampus.doctorId,'08:30','09:00')
 const adjacent=await testSlot('H001','D001','09:00','09:30')
 const overlapAttempts=await Promise.allSettled([early,late].map(slot=>s1.post('/appointments',{scheduleId:slot.id})))
 assert.equal(overlapAttempts.filter(x=>x.status==='fulfilled').length,1)
 assert.match(overlapAttempts.find(x=>x.status==='rejected').reason.message,/时间冲突/)
 const firstId=overlapAttempts.find(x=>x.status==='fulfilled').value.id
 for(const scheduleId of [[],{},null,42,true,' ','x'.repeat(49)]){
  await s1.post('/appointments',{scheduleId},400)
  await s1.post('/appointments/'+firstId+'/reschedule',{scheduleId,version:0},400)
 }
 await s1.post('/appointments',{scheduleId:'missing-schedule'},404)
 mark('预约及改期拒绝非字符串、空白和超长编号，未知排班仍返回 404')
 const firstEntry=(await s1.get()).appointments.find(a=>a.id===firstId)
 const conflictSlot=firstEntry.scheduleId===early.id?late:early
 assert.equal((await admin.get()).schedules.find(s=>s.id===conflictSlot.id).reserved,0)
 await admin.post('/appointments/'+firstId+'/confirm',{version:firstEntry.version})
 await s1.post('/appointments',{scheduleId:conflictSlot.id},409)
 const adjacentId=(await s1.post('/appointments',{scheduleId:adjacent.id})).id
 async function cancelTestAppointment(id){
  const entry=(await s1.get()).appointments.find(a=>a.id===id)
  await s1.post('/appointments/'+id+'/cancel',{reason:'取消隔离验证预约',version:entry.version})
 }
 await cancelTestAppointment(firstId)
 await cancelTestAppointment((await s1.post('/appointments',{scheduleId:conflictSlot.id})).id)
 await cancelTestAppointment(adjacentId)
 mark('跨科室并发预约拦截时间重叠，首尾相接可约，原预约取消后可重新选择')
 // 【后端测试】【体检排班】不同机构的两名医生应能同时新建相同时段，对照下方同医生冲突用例。
 const parallelSlots=await Promise.all([testSlot('H001','D001','14:00','14:30'),testSlot(otherCampus.hospitalId,otherCampus.doctorId,'14:00','14:30')])
 const prefix=overlapDate.toISOString().slice(0,10).replaceAll('-','')+'1400'
 const parallelBookings=await Promise.all([s1,s2].map((c,i)=>c.post('/appointments',{scheduleId:parallelSlots[i].id,appointmentNumber:'忽略客户端编号'})))
 assert.deepEqual(parallelBookings.map(a=>a.appointmentNumber).sort(),[prefix+'01',prefix+'02'])
 const firstNumber=parallelBookings[0].appointmentNumber
 assert.equal((await d1.get()).appointments.find(a=>a.id===parallelBookings[0].id).appointmentNumber,firstNumber)
 await cancelTestAppointment(parallelBookings[0].id)
 const rebooked=await s1.post('/appointments',{scheduleId:parallelSlots[0].id})
 assert.equal(rebooked.appointmentNumber,prefix+'03')
 const numbered=(await admin.get()).appointments
 assert.equal(numbered.find(a=>a.id===parallelBookings[0].id).appointmentNumber,firstNumber)
 assert.equal(numbered.find(a=>a.id===rebooked.id).appointmentNumber,prefix+'03')
 await cancelTestAppointment(rebooked.id)
 const second=numbered.find(a=>a.id===parallelBookings[1].id)
 await s2.post('/appointments/'+second.id+'/cancel',{reason:'隔离测试完成',version:second.version})
 mark('按体检分钟跨科室并发分配预约编号，三端一致，取消不回收编号')
 const overlapPayload={hospitalId:'H001',doctorId:'D001',typeId:'E001',date:overlapDate.toISOString().slice(0,10),start:'08:45',end:'09:10',capacity:2,status:'开放'}
 await admin.post('/admin/schedules',overlapPayload,409)
 const closedSlot=await admin.post('/admin/schedules',{...overlapPayload,status:'关闭'})
 const closedRow=(await admin.get()).schedules.find(s=>s.id===closedSlot.id)
 await admin.put('/admin/schedules/'+closedSlot.id,{...closedRow,status:'开放'},409)
 // 【后端测试】【体检排班】同一医生的两个时段重叠时，只允许其中一笔成功。
 const sameDoctor=await Promise.allSettled(['16:00','16:10'].map(start=>testSlot('H001','D001',start,'17:00')))
 assert.equal(sameDoctor.filter(r=>r.status==='fulfilled').length,1)
 assert.match(sameDoctor.find(r=>r.status==='rejected').reason.message,/时间冲突/)
 mark('医生手动排班冲突校验覆盖新增、重新开放、并发、相邻时段和不同医生')

 const originBooking=await s1.post('/appointments',{scheduleId:early.id})
 await admin.post('/appointments/'+originBooking.id+'/confirm',{version:0})
 const targetSlot=await admin.post('/admin/schedules',{...overlapPayload,start:'11:00',end:'11:30',capacity:1})
 const blocker=await s2.post('/appointments',{scheduleId:targetSlot.id})
 const changePath='/appointments/'+originBooking.id+'/reschedule'
 const changeRequest={version:1,scheduleId:targetSlot.id,scheduleVersion:1}
 await s2.post(changePath,changeRequest,403)
 await s1.post(changePath,{...changeRequest,scheduleId:late.id},400)
 await s1.post(changePath,changeRequest,409)
 const afterFailure=await s1.get()
 assert.equal(afterFailure.appointments.find(a=>a.id===originBooking.id).status,'已确认')
 assert.equal(afterFailure.schedules.find(s=>s.id===early.id).reserved,1)
 await s2.post('/appointments/'+blocker.id+'/cancel',{reason:'释放改期目标',version:0})
 await s1.post(changePath,changeRequest,409)
 const moveAttempts=await Promise.allSettled([1,2].map(()=>s1.post(changePath,{...changeRequest,scheduleVersion:2})))
 assert.equal(moveAttempts.filter(x=>x.status==='fulfilled').length,1)
 const changeId=moveAttempts.find(x=>x.status==='fulfilled').value.id
 const afterMove=await s1.get(),oldAppointment=afterMove.appointments.find(a=>a.id===originBooking.id),newAppointment=afterMove.appointments.find(a=>a.id===changeId)
 assert.equal(oldAppointment.status,'已改期')
 assert.ok(oldAppointment.confirmedAt&&oldAppointment.closedAt)
 assert.equal(newAppointment.previousAppointmentId,originBooking.id)
 assert.equal(newAppointment.status,'待确认')
 assert.ok(newAppointment.appointmentNumber.startsWith(prefix.slice(0,8)+'1100'))
 assert.equal(afterMove.schedules.find(s=>s.id===early.id).reserved,0)
 assert.equal(afterMove.schedules.find(s=>s.id===targetSlot.id).reserved,1)
 await cancelTestAppointment(changeId)
 mark('改期保留前后编号和时间，越权、跨科室、满额、版本变化及并发重复提交不丢失原预约')
 // Keep this entire responsibility/guide scenario inside the isolated test schema.
 // 【后端测试】【体检类型】创建体检项目，随后修改项目验证预约指引快照。
 const serviceType=await admin.post('/admin/types',{name:'服务关联验证',description:'核验项目、准备与到场流程。',duration:35,preparation:'携带身份凭证。',serviceFlow:'等待预约确认\n到指定报到点核验身份\n按现场指引完成检查\n查看健康档案',enabled:true})
 const servicePayload={hospitalId:'H001',typeId:serviceType.id,doctorId:'D001',checkinLocation:'隔离测试报到处',notes:'请先核验预约编号。',date:initial.serverDate,start:'00:00',end:'23:59',capacity:3,status:'开放'}
 await admin.post('/admin/schedules',{...servicePayload,doctorId:''},400);await admin.post('/admin/schedules',{...servicePayload,doctorId:'S001'},400);await admin.post('/admin/schedules',{...servicePayload,doctorId:'D002'},400)
 const serviceSlot=await admin.post('/admin/schedules',servicePayload)
 const originalD2=(await admin.get()).users.find(u=>u.id==='D002');await admin.put('/admin/users/D002',{...originalD2,hospitalId:'H001',externalHospitalId:originalD2.hospitalId})
 const serviceStudent=await new Client().login('DEMO-S006'),serviceBooking=await serviceStudent.post('/appointments',{scheduleId:serviceSlot.id})
 let serviceWorkspace=await admin.get(),serviceAppointment=serviceWorkspace.appointments.find(a=>a.id===serviceBooking.id),savedSlot=serviceWorkspace.schedules.find(s=>s.id===serviceSlot.id)
 assert.equal(serviceAppointment.guide.doctorId,'D001');assert.equal(serviceAppointment.guide.date,initial.serverDate);assert.equal(serviceAppointment.guide.checkinLocation,servicePayload.checkinLocation);assert.match(serviceAppointment.guide.serviceFlow,/指定报到点/)
 await admin.put('/admin/schedules/'+serviceSlot.id,{...savedSlot,doctorId:'D002'},400);await admin.put('/admin/schedules/'+serviceSlot.id,{...savedSlot,checkinLocation:'擅自变更报到处'},400)
 const assignedDoctor=serviceWorkspace.users.find(u=>u.id==='D001');await admin.post('/admin/users/D001/status',{enabled:false,version:assignedDoctor.version},409);await admin.put('/admin/users/D001',{...assignedDoctor,hospitalId:'H002'},409)
 mark('排班医生同院有效性校验、已有预约的安排冻结及医生停用调院保护')
 const apiSlot='/appointments/schedules?date='+initial.serverDate+'&doctorId=D001&hospitalId=H001&typeId='+serviceType.id
 assert.deepEqual((await serviceStudent.get(apiSlot+'&period=morning')).map(s=>s.id),[serviceSlot.id])
 assert.deepEqual(await serviceStudent.get(apiSlot+'&period=evening'),[])
 await serviceStudent.request(apiSlot+'&period=bad',{expect:400})
 await serviceStudent.request('/appointments/schedules?date=2026-02-30',{expect:400})
 await d1.request(apiSlot,{expect:403})
 const decision='/appointments/'+serviceBooking.id
 const approval={version:serviceAppointment.version}
 assert.ok((await d1.get()).appointments.find(a=>a.id===serviceBooking.id).noticeAt)
 await d2.post(decision+'/confirm',approval,403)
 await d2.post(decision+'/reject',{...approval,reason:'越权'},403)
 await serviceStudent.post(decision+'/confirm',approval,403)
 await d1.post(decision+'/read',approval)
 assert.equal((await d1.get()).appointments.find(a=>a.id===serviceBooking.id).noticeAt,null)
 await d1.post(decision+'/confirm',approval)
 await admin.post(decision+'/confirm',approval,409)
 assert.ok((await serviceStudent.get()).appointments.find(a=>a.id===serviceBooking.id).noticeAt)
 mark('日期和时段查询、指定医生预约提醒与确认、同科室越权拦截及管理端版本冲突')
 const originalType=serviceWorkspace.examTypes.find(t=>t.id===serviceType.id);await admin.put('/admin/types/'+serviceType.id,{...originalType,name:'新版服务名称',preparation:'新版检查准备。',serviceFlow:'新版流程说明'})
 serviceAppointment=(await serviceStudent.get()).appointments.find(a=>a.id===serviceBooking.id);assert.equal(serviceAppointment.guide.typeName,'服务关联验证');assert.equal(serviceAppointment.guide.preparation,'携带身份凭证。')
 assert.ok((await d1.get()).appointments.some(a=>a.id===serviceBooking.id));assert.ok(!(await d2.get()).appointments.some(a=>a.id===serviceBooking.id),'同院未分配医生不可获取该预约')
 const reportRequest={subject:'体检报告咨询',content:'请帮忙解读这份报告。',examAppointmentId:serviceBooking.id}
 await serviceStudent.post('/consultations',reportRequest,400)
 const serviceValues={recommendConsultation:true,version:serviceAppointment.version,date:initial.serverDate,height:170.5,weight:60.2,systolic:115,diastolic:75,summary:'隔离库服务关联验证。'}
 await d2.post(decision+'/result',serviceValues,403)
 await d1.post(decision+'/result',serviceValues,409)
 await d2.post(decision+'/arrive',serviceValues,403)
 await s1.post(decision+'/check-in',{version:serviceValues.version},403)
 await serviceStudent.post(decision+'/check-in',{version:serviceValues.version})
 await serviceStudent.post(decision+'/check-in',{version:serviceValues.version},409)
 const checkedIn=(await d1.get()).appointments.find(a=>a.id===serviceBooking.id)
 assert.ok(checkedIn.checkedInAt&&checkedIn.noticeAt&&!checkedIn.arrivedAt)
 await d1.post(decision+'/result',{...serviceValues,version:checkedIn.version},409)
 await d1.post(decision+'/result-draft',{version:checkedIn.version,height:170.5},409)
 await d1.post(decision+'/arrive',{version:checkedIn.version})
 await d1.post(decision+'/arrive',{version:serviceValues.version},409)
 const attended=(await serviceStudent.get()).appointments.find(a=>a.id===serviceBooking.id)
 assert.ok(attended.arrivedAt)
 await admin.post(decision+'/cancel',{version:attended.version,reason:'到场后取消'},409)
 {
  // 【后端测试】【体检结果录入】核对医生草稿的独立保存、续填和提交版本。
  const draftPath=decision+'/result-draft'
  const entry=await d1.get(draftPath)
  assert.equal(entry.revision,0)
  assert.ok(entry.items.some(it=>it.key==='oral'))
  const partial={date:initial.serverDate,version:attended.version,height:170.5,draftRevision:0}
  await d2.post(draftPath,partial,403)
  await serviceStudent.request(draftPath,{expect:403})
  await d1.post(draftPath,partial)
  await d1.post(draftPath,partial,409)
  const next={...partial,draftRevision:1,blood:'待出报告',visionLeft:'5.0',oral:'检查记录测试',pulse:76}
  await d1.post(draftPath,next)
  const restored=await d1.get(draftPath)
  assert.equal(restored.revision,2)
  assert.equal(restored.data.visionLeft,'5.0')
  assert.equal((await d1.get()).appointments.find(a=>a.id===serviceBooking.id).hasExamDraft,true)
  const unfinished=await serviceStudent.get()
  assert.equal(unfinished.appointments.find(a=>a.id===serviceBooking.id).hasExamDraft,undefined)
  assert.equal(unfinished.records.some(r=>r.sourceId===serviceBooking.id),false)
  assert.equal(unfinished.appointments.find(a=>a.id===serviceBooking.id).status,'已确认')
  assert.ok(!JSON.stringify(unfinished).includes('检查记录测试'))
  const publish={...serviceValues,...next,draftRevision:2}
  await d1.post(decision+'/result',publish,400)
  publish.blood='已核对测试报告'
  await d1.post(decision+'/result',{...publish,draftRevision:1},409)
  await d1.post(decision+'/result',{...publish,pulse:-1},400)
  await d1.post(decision+'/result',publish)
  assert.equal((await d1.get()).appointments.find(a=>a.id===serviceBooking.id).hasExamDraft,false)
  await d1.post(draftPath,{...partial,draftRevision:2},409)
  mark('体检逐项暂存、本人续填、草稿隔离、待报告不能归档与并发版本校验')
 }
 await serviceStudent.post('/appointments',{scheduleId:serviceSlot.id},409)
 assert.equal((await serviceStudent.get(apiSlot))[0].reserved,1)
 mark('核验到场后归档，已完成体检不可重复占用时段')
 const completedService=await serviceStudent.get();assert.equal(completedService.appointments.find(a=>a.id===serviceBooking.id).status,'已完成');assert.equal(completedService.records.find(r=>r.sourceId===serviceBooking.id).title,'服务关联验证')
 const serviceReport=completedService.records.find(r=>r.sourceId===serviceBooking.id)
 assert.ok(serviceReport.reportedAt>0)
 assert.equal(serviceReport.values.recommendConsultation,true)
 assert.equal(serviceReport.values.findings.find(v=>v.key==='oral').value,'检查记录测试')
 assert.ok(!completedService.consultations.some(c=>c.examAppointmentId===serviceBooking.id))
 await s1.post('/consultations',reportRequest,400)
 const referralRequest={sourceType:'exam',sourceId:serviceBooking.id,hospitalId:'H002',reason:'服务验证',instructions:'服务验证'}
 await d1.post('/referrals',referralRequest,400)
 const attempts=await Promise.all([1,2].map(async()=>{try{return await serviceStudent.post('/consultations',reportRequest)}catch(e){assert.match(e.message,/409/);return null}}))
 assert.equal(attempts.filter(Boolean).length,1)
 const pendingId=attempts.find(Boolean).id
 assert.equal((await d2.get()).consultations.find(c=>c.id===pendingId).examAppointmentId,undefined)
 await serviceStudent.post('/consultations/'+pendingId+'/withdraw',{})
 const reportVisit=await serviceStudent.post('/consultations',reportRequest)
 await d1.post('/consultations/'+reportVisit.id+'/accept',{})
 const accepted=(await d1.get()).consultations.find(c=>c.id===reportVisit.id)
 assert.equal(accepted.examAppointmentId,serviceBooking.id)
 assert.deepEqual(accepted.messages.map(m=>m.content),[reportRequest.content])
 await serviceStudent.post('/consultations',reportRequest,409)
 const fromVisit={...referralRequest,sourceType:'consultation',sourceId:reportVisit.id}
 await d1.post('/referrals',fromVisit,404)
 await d1.post('/consultations/'+reportVisit.id+'/close',{summary:'归档报告问诊。'})
 const visitReferral=await d1.post('/referrals',fromVisit)
 assert.ok((await serviceStudent.get()).referrals.some(r=>r.id===visitReferral.id&&r.sourceId===reportVisit.id))
 mark('体检先出报告，学生自主发起问诊，限制跨人关联、重复提交及未归档转诊')
 const currentD2=(await admin.get()).users.find(u=>u.id==='D002')
 assert.equal(currentD2.externalHospitalId,originalD2.hospitalId)
 assert.equal(currentD2.hospitalId,'H001')
 await admin.put('/admin/users/D002',{...currentD2,hospitalId:originalD2.hospitalId},400)
 // 后续验证跨科室权限，外聘来源不随校内调科变化。
 await admin.put('/admin/users/D002',{...currentD2,hospitalId:otherCampus.hospitalId})
 assert.equal((await admin.get()).users.find(u=>u.id==='D002').externalHospitalId,originalD2.hospitalId)
 // 独立排班验证拒绝、逾期及签到后跨时段补录，不等待真实时间流逝。
 const dayAfter=new Date(Date.parse(initial.serverDate+'T00:00:00Z')+40*86400000).toISOString().slice(0,10)
 const extra=await admin.post('/admin/schedules',{...servicePayload,date:dayAfter,start:'12:00',end:'14:00',capacity:4})
 const reported=await (await new Client().login('DEMO-S005')).post('/appointments',{scheduleId:extra.id})
 await d1.post('/appointments/'+reported.id+'/confirm',{version:0})
 await databaseQuery("UPDATE "+testName+".appointments SET checked_in_at=NOW() WHERE id='"+reported.id+"'")
 const rejected=await s1.post('/appointments',{scheduleId:extra.id})
 await d1.post('/appointments/'+rejected.id+'/reject',{version:0,reason:'请改约其他时间'})
 assert.equal((await s1.get()).appointments.find(a=>a.id===rejected.id).status,'已拒绝')
 const pending=await s1.post('/appointments',{scheduleId:extra.id})
 const missed=await s2.post('/appointments',{scheduleId:extra.id})
 const present=await serviceStudent.post('/appointments',{scheduleId:extra.id})
 await d1.post('/appointments/'+missed.id+'/confirm',{version:0})
 await admin.post('/appointments/'+present.id+'/confirm',{version:0})
 await d1.post('/appointments/'+missed.id+'/arrive',{version:1},409)
 await databaseQuery("UPDATE "+testName+".appointments SET arrived_at=NOW(),arrived_by='D001' WHERE id='"+present.id+"'; UPDATE "+testName+".exam_schedules SET exam_date=DATE_SUB('"+initial.serverDate+"',INTERVAL 1 DAY) WHERE id='"+extra.id+"'")
 const expiredViews=await Promise.all([s1.get(),s2.get(),admin.get()])
 for(const view of expiredViews)assert.equal(view.schedules.find(s=>s.id===extra.id).reserved,1)
 for(const row of [pending,reported])assert.equal(expiredViews[2].appointments.find(a=>a.id===row.id).status,'已过期')
 assert.equal(expiredViews[2].appointments.find(a=>a.id===missed.id).status,'未到检')
 assert.ok(expiredViews[2].appointments.find(a=>a.id===missed.id).closedAt)
 assert.equal(expiredViews[2].appointments.find(a=>a.id===present.id).status,'已确认')
 assert.equal(Number(await databaseQuery("SELECT COUNT(*) FROM "+testName+".appointment_slots WHERE schedule_id='"+extra.id+"'")),1)
 await d1.post('/appointments/'+pending.id+'/confirm',{version:0},409)
 await d1.post('/appointments/'+present.id+'/result',{...serviceValues,version:1})
 mark('未确认与已报到未核验按过期处理，未到检单列，名额只释放一次，核验后仍可补录')
 mark('预约指引快照保留、同院医生分工权限、指定医生录入及原服务名称归档')

 // 【后端测试】【在线问诊】检查问诊消息和归档后学生可查阅的健康记录。
 // 【后端测试】测试入口 · 在线问诊与健康档案功能测试
 // 【后端测试】【健康问诊】核对学生发起、补充消息与结束后的只读限制。
 const c=await s1.post('/consultations',{subject:'测试问诊流程',content:'仅用于验证问诊和归档。'})
 // 【后端测试】【问诊处理】两位医生并发接诊时只允许一人成功。
 const accepts=await Promise.all([d1,d2].map(async client=>{try{await client.post(`/consultations/${c.id}/accept`);return client}catch(e){assert.match(e.message,/409/);return null}}));assert.equal(accepts.filter(Boolean).length,1)
 const owner=accepts.find(Boolean),other=owner===d1?d2:d1
 await other.post(`/consultations/${c.id}/messages`,{content:'越权'},403);await s2.post(`/consultations/${c.id}/messages`,{content:'越权'},403)
 await owner.post(`/consultations/${c.id}/messages`,{content:'医生测试回复'});await s1.post(`/consultations/${c.id}/messages`,{content:'学生测试补充'});await owner.post(`/consultations/${c.id}/messages`,{content:'   '},400)
 await owner.post(`/consultations/${c.id}/close`,{summary:'自动化测试病历摘要。'});await owner.post(`/consultations/${c.id}/close`,{summary:'重复归档'},409)
 workspace=await s1.get();assert.equal(workspace.consultations.find(x=>x.id===c.id).messages.length,3);assert.equal(workspace.records.filter(r=>r.sourceId===c.id).length,1)
 mark('并发唯一接诊、消息归属、结束只读与事务归档')
 await testConsultationClosure({s1,s2,d1,d2,admin,mark})
 // 【后端测试】【院外转诊】核对接诊医生、目标机构及归档记录的关联。
 await s1.post('/referrals',{sourceType:'consultation',sourceId:c.id,hospitalId:'H002',reason:'越权',instructions:'越权'},403);await other.post('/referrals',{sourceType:'consultation',sourceId:c.id,hospitalId:'H002',reason:'越权',instructions:'越权'},403)
 await owner.post('/referrals',{sourceType:'consultation',sourceId:c.id,hospitalId:'H001',reason:'机构类型校验',instructions:'不能把校内科室作为院外转诊'},404)
 const referral=await owner.post('/referrals',{sourceType:'consultation',sourceId:c.id,hospitalId:'H002',reason:'隔离测试：归档后进一步服务建议。',instructions:'隔离测试：向目标机构确认后续安排。',isSimulated:true});const referralView=(await s1.get()).referrals.find(r=>r.id===referral.id);assert.equal(referralView.isSimulated,false);assert.equal(referralView.sourceId,c.id);assert.equal(referralView.hospitalSnapshot.id,'H002');assert.ok(!(await s2.get()).referrals.some(r=>r.id===referral.id));assert.equal((await s1.get()).records.find(r=>r.sourceId===referral.id).type,'转诊建议')
 await d1.post('/referrals',{sourceType:'exam',sourceId:'YY20261201001',hospitalId:'H002',reason:'未完成结果',instructions:'未完成结果'},400)
 mark('院外转诊必须来自本人已归档诊疗、患者隔离和档案关联，客户端不能伪造来源标识')

 // 【后端测试】【健康问卷】覆盖交卷、审核和历史答卷的版本一致性。
 // 【后端测试】测试入口 · 健康问卷完整性与审核流程测试
 await s1.post('/surveys/WJ001/submissions',{version:2,answers:{}},400)
 const answers={q1:'6至8小时',q2:'每周1至2次',q3:['规律作息'],q4:'测试回答'}
 await s1.post('/surveys/WJ001/submissions',{version:999,answers},400)
 const submission=await s1.post('/surveys/WJ001/submissions',{version:2,answers});await s1.post('/surveys/WJ001/submissions',{version:2,answers},409)
 // 【后端测试】【问卷管理】从原版复制新问卷，验证版本发布和题目冻结。
 const old=(await admin.get()).surveys.find(s=>s.id==='WJ001'),clone=JSON.parse(JSON.stringify(old));clone.id=null;clone.seriesCode='WJ001';clone.title='自动化测试V3';clone.reviewerId='D002';clone.questions[0].title='新版本题干'
 const next=await admin.post('/surveys',clone);await admin.post(`/surveys/${next.id}/publish`)
 await admin.post('/surveys',{...old,title:'试图覆盖已发布版本'},409)
 // 【后端测试】【问卷审核】验证指定审核人、退回理由和重复审核限制。
 await d2.post(`/submissions/${submission.id}/review`,{approve:true,comment:''},403)
 await d1.post(`/submissions/${submission.id}/review`,{approve:false,comment:''},400)
 await d1.post(`/submissions/${submission.id}/review`,{approve:true,comment:'已核对测试数据。'});await d1.post(`/submissions/${submission.id}/review`,{approve:true,comment:''},409)
 workspace=await s1.get();const assessment=workspace.assessments.find(a=>a.submissionId===submission.id);assert.equal(assessment.score,50);assert.match(assessment.questionSnapshot[0].title,/睡眠/);assert.equal(assessment.ruleSnapshot.version,1)
 mark('问卷必答和选项校验、重复提交、版本冻结与指定医生审核')
 const originalRule=(await admin.get()).rules.find(r=>r.id==='R001')
 assert.equal(assessment.ruleSnapshot.reminderRule.id,'R002')
 assert.equal(assessment.ruleSnapshot.evidence.length,2)
 const audit=(await admin.get()).logs
 for(const action of ['提交健康问卷','通过问卷审核']){
   const event=audit.find(l=>l.action===action&&l.target===submission.id)
   assert.ok(event.detail.includes(old.title)&&event.detail.includes('第 2 版'))
   assert.doesNotMatch(event.detail,/测试回答|6至8小时|新版本题干/)
 }
 const bookingEvent=audit.find(l=>l.action==='提交体检预约'&&l.target===serviceBooking.id)
 assert.ok(bookingEvent.detail.includes('服务关联验证')&&bookingEvent.detail.includes(serviceBooking.appointmentNumber))
 assert.ok(audit.every(l=>l.detail&&l.detail!==l.target))
 assert.ok(!audit.some(l=>l.detail.includes('仅用于验证问诊和归档')))
 mark('操作日志仅管理员可见，保留变更项、原问卷和预约信息，排除密码、答卷与问诊正文')
 const protocol={appliesTo:'已审核生活习惯问卷',sourceNote:'自编教学规则',reviewSteps:'核对选项顺序和必答题完整性',revisionNote:'完善适用范围'}
 // 【后端测试】【评估规则】修改已发布规则时检查版本和类型约束。
 await admin.put('/admin/rules/R001',{...originalRule,enabled:true},400)
 await admin.put('/admin/rules/R001',{...originalRule,...protocol,type:'风险提示'},400)
 const inactive=await admin.put('/admin/rules/R001',{...originalRule,...protocol,enabled:false})
 assert.equal((await admin.get()).rules.find(r=>r.id==='R001').enabled,true)
 assert.equal((await admin.get()).rules.find(r=>r.id===inactive.id).reviewSteps,protocol.reviewSteps)
 await admin.put('/admin/rules/R001',{...originalRule,...protocol,description:'更新规则说明，不覆盖旧评估。',enabled:true})
 // 【后端测试】【评级与风险记录】规则换版后原评估依据仍使用原快照。
 const preserved=(await s1.get()).assessments.find(a=>a.id===assessment.id);assert.equal(preserved.ruleSnapshot.version,1);assert.equal((await admin.get()).rules.filter(r=>r.type==='评级规则'&&r.enabled).length,1)
 mark('规则新版本与历史评估输入、题目、规则快照保留')
 const currentAppointment=initial.appointments.find(a=>a.id==='YY20261129003'),futureAppointment=initial.appointments.find(a=>a.id==='YY20261201001')
 const values={version:currentAppointment.version,date:initial.serverDate,height:162.5,weight:52.5,systolic:110,diastolic:72,summary:'自动化测试体检数据。'}
 await d2.post(`/appointments/${currentAppointment.id}/result`,values,403)
 await d1.post(`/appointments/${futureAppointment.id}/result`,{...values,version:futureAppointment.version},400)
 await d1.post(`/appointments/${currentAppointment.id}/result`,{...values,height:500},400)
 await d1.post(`/appointments/${currentAppointment.id}/result`,values)
 workspace=await s2.get();assert.equal(workspace.appointments.find(a=>a.id===currentAppointment.id).status,'已完成');assert.equal(workspace.records.filter(r=>r.sourceId===currentAppointment.id).length,1);assert.equal(Number(workspace.records.find(r=>r.sourceId===currentAppointment.id).values.height),162.5)
 mark('本院医生权限、测量日期和数值校验、体检结果与档案原子保存')
 await testRiskReviews({admin,s1,s2,d1,d2,initial,answers,surveyId:next.id,assessment:result,appointment:currentAppointment,mark})
 const account=await admin.post('/admin/users',{name:'接口测试用户',number:'TESTUSER001',role:'学生',department:'接口测试班',phone:'未填写',enabled:true,initialPassword:'CampusTemp@2026'})
 const temporary=await new Client().login('TESTUSER001','CampusTemp@2026');assert.equal(temporary.user.mustChangePassword,true)
 await temporary.post('/consultations',{subject:'首次登录',content:'应先改密'},403)
 await temporary.post('/auth/password',{currentPassword:'CampusTemp@2026',newPassword:'CampusNew@2026'})
 await temporary.request('/workspace',{expect:401});await new Client().post('/auth/login',{username:'TESTUSER001',password:'CampusTemp@2026'},401)
 const changed=await new Client().login('TESTUSER001','CampusNew@2026');assert.equal(changed.user.mustChangePassword,false)
 let accountRow=(await admin.get()).users.find(u=>u.id===account.id);await admin.post(`/admin/users/${account.id}/status`,{enabled:false,version:accountRow.version});await changed.request('/workspace',{expect:401})
 const self=(await admin.get()).users.find(u=>u.id==='A001');await admin.put('/admin/users/A001',{...self,enabled:false},400)
 mark('创建真实账号、首次改密、旧会话失效、停用与管理员保护')
 // 【后端测试】【校医院科室】新增、编辑和停用机构时验证版本冲突。
 const hospital=await admin.post('/admin/hospitals',{name:'测试医院',address:'测试地址',phone:'未填写',hours:'工作日',enabled:true})
 let h=(await admin.get()).hospitals.find(x=>x.id===hospital.id)
 await admin.put(`/admin/hospitals/${hospital.id}`,{...h,name:'测试医院新名称'});await admin.put(`/admin/hospitals/${hospital.id}`,{...h,name:'过期修改'},409)
 h=(await admin.get()).hospitals.find(x=>x.id===hospital.id);await admin.post(`/admin/hospitals/${hospital.id}/status`,{enabled:false,version:h.version})
 await admin.post('/admin/schedules',{hospitalId:h.id,typeId:'E001',date:future,start:'13:00',end:'14:00',capacity:1,status:'开放'},400)
 // 【后端测试】【数据与备份】管理员导出的业务 JSON 排除口令、会话和密钥。
 const exported=await admin.get('/admin/export'),encoded=JSON.stringify(exported);assert.ok(!encoded.includes('password_hash'));assert.ok(!encoded.includes('Campus@2026'));assert.ok(!encoded.includes('csrfToken'));await s1.request('/admin/export',{expect:403})
 mark('基础资料CRUD版本检查、停用引用保护与脱敏数据导出')
 const registration={username:'REGISTER001',name:'注册接口测试学生',phone:'18812345678',department:'注册测试班',password:'CampusReg@2026',confirmPassword:'CampusReg@2026'}
 await anonymous.post('/auth/register',{...registration,role:'superuser'},400);await anonymous.post('/auth/register',{...registration,role:'doctor',hospitalId:'H002'},400)
 await anonymous.post('/auth/register',{...registration,confirmPassword:'Different@2026'},400);await anonymous.post('/auth/register',{...registration,password:'weak',confirmPassword:'weak'},400);await anonymous.post('/auth/register',{...registration,name:''},400)
 await anonymous.post('/auth/register',{...registration,phone:'手机号错误'},400);await anonymous.post('/auth/register',{...registration,phone:''},400)
 const registrations=await Promise.all([1,2].map(async()=>{const response=await fetch(`http://127.0.0.1:${port}/api/auth/register`,{method:'POST',headers:{Origin:'null','Content-Type':'application/json'},body:JSON.stringify({...registration,hospitalId:'H001',mustChangePassword:true}),signal:AbortSignal.timeout(10000)});return{response,value:await response.json()}}));assert.deepEqual(registrations.map(x=>x.response.status).sort(),[200,409])
 const success=registrations.find(x=>x.response.ok),newStudent=new Client();newStudent.cookie=success.response.headers.getSetCookie()[0].split(';')[0];newStudent.csrf=success.value.csrfToken;newStudent.user=success.value.user
 assert.equal(newStudent.user.role,'student');assert.equal(newStudent.user.mustChangePassword,false);assert.equal(newStudent.user.hospitalId,'')
 const selfOnly=await newStudent.get();assert.equal(selfOnly.profile.name,registration.name);assert.equal(selfOnly.profile.phone,registration.phone);assert.equal(selfOnly.records.length,0);assert.equal(selfOnly.users.filter(x=>x.role==='学生').length,1)
 await newStudent.request('/health-records/S001',{expect:403});await newStudent.post('/admin/hospitals',{name:'forbidden'},403);await newStudent.request('/consultations',{method:'POST',body:{subject:'test',content:'test'},headers:{'X-CSRF-Token':''},expect:403})
 assert.equal(Number(await databaseQuery(`SELECT COUNT(*) FROM ${testName}.sys_users u JOIN ${testName}.student_profiles p ON p.user_id=u.id WHERE u.username='REGISTER001'`)),1);await new Client().login('REGISTER001','CampusReg@2026')
 mark('真实学生注册、密码及重名并发校验、禁止自授权限与自动会话隔离')
 {
  const date=new Date(Date.parse(initial.serverDate+'T00:00:00Z')+51*86400000).toISOString().slice(0,10)
  const team={name:'入学体检一组',members:[{doctorId:'D001',items:['height','weight']},{doctorId:'D002',items:['oral']}]}
  const payload={...servicePayload,date,team}
  for(const members of [[team.members[0]],[...team.members,{doctorId:'D001',items:['pulse']}],
   [team.members[0],{doctorId:'D002',items:['height']}],[team.members[0],{doctorId:'D002',items:['systolic']}],
   [team.members[0],{doctorId:'D002',items:['bad']}]]){
   await admin.post('/admin/schedules',{...payload,team:{...team,members}},400)
  }
  const slot=await admin.post('/admin/schedules',payload)
  await admin.post('/admin/schedules',{...servicePayload,date,doctorId:'D002',hospitalId:otherCampus.hospitalId,start:'10:00'},409)
  const booking=await newStudent.post('/appointments',{scheduleId:slot.id})
  const path='/appointments/'+booking.id
  const schedule=(await admin.get()).schedules.find(s=>s.id===slot.id)
  assert.equal(schedule.reserved,1)
  assert.equal(schedule.team.name,team.name)
  await admin.put('/admin/schedules/'+slot.id,{...schedule,team:null},400)
  await admin.put('/admin/schedules/'+slot.id,{...schedule,capacity:4})
  await d2.post(path+'/confirm',{version:0},403)
  await d1.post(path+'/confirm',{version:0})
  await d2.request(path+'/result-draft',{expect:409})
  assert.ok(!(await d2.get()).appointments.some(a=>a.id===booking.id))
  // 仅在隔离库推进体检日期，保留同日个人排班的测试数据。
  await databaseQuery("UPDATE "+testName+".exam_schedules SET exam_date='"+initial.serverDate+"' WHERE id='"+slot.id+"'")
  await d2.post(path+'/arrive',{version:1},403)
  await d1.post(path+'/arrive',{version:1})
  const memberView=await d2.get()
  assert.ok(memberView.appointments.some(a=>a.id===booking.id&&a.guide.team.name===team.name))
  assert.ok(!memberView.authorizedStudentIds.includes(newStudent.user.id))
  const common={version:2,date:initial.serverDate}
  const lead={...common,height:169,weight:56},member={...common,oral:'隔离测试所见',summary:'分项备注'}
  const draft=path+'/result-draft',submit=path+'/submit-items'
  assert.deepEqual((await d2.get(draft)).required,['oral'])
  await d2.post(draft,lead,400)
  await d2.post(submit,{...member,oral:'待出报告'},400)
  await Promise.all([d1.post(draft,lead),d2.post(draft,member)])
  assert.equal((await d1.get(draft)).data.oral,undefined)
  assert.equal((await d2.get(draft)).data.height,undefined)
  await d1.post(submit,lead,409)
  await d1.post(submit,{...lead,draftRevision:1})
  await d1.post(path+'/result',{version:2,summary:'提前归档'},409)
  const partial=await newStudent.get()
  assert.deepEqual(partial.appointments.find(a=>a.id===booking.id).submittedDoctors,['D001'])
  assert.ok(!partial.records.some(r=>r.sourceId===booking.id))
  await d2.post(submit,{...member,draftRevision:1})
  await d2.post(draft,{...member,draftRevision:2},409)
  assert.equal((await d2.get(draft)).review,undefined)
  assert.equal((await d1.get(draft)).review.findings[0].value,member.oral)
  const correction={version:2,doctorId:'D002',reason:'请核实单位'}
  await d2.post(path+'/return-items',correction,403)
  await d1.post(path+'/return-items',{...correction,doctorId:'S001'},400)
  await d1.post(path+'/return-items',correction)
  const returned=await d2.get(draft)
  assert.equal(returned.data.returnReason,correction.reason)
  assert.equal(returned.data.oral,member.oral)
  assert.ok((await d2.get()).appointments.find(a=>a.id===booking.id).needsCorrection)
  assert.ok((await d1.get(draft)).submitted)
  assert.ok(!JSON.stringify((await newStudent.get()).appointments).includes(correction.reason))
  await d2.post(draft,{...member,version:3,draftRevision:returned.revision})
  assert.equal((await d2.get(draft)).data.returnReason,correction.reason)
  await d2.post(submit,{...member,version:3,draftRevision:returned.revision+1})
  await d1.post(path+'/result',{version:2,summary:'旧窗口提交'},409)
  const archive={version:3,summary:'全组汇总'}
  await d2.post(path+'/result',archive,403)
  await d1.post(path+'/result',{...archive,height:170},400)
  await d1.post(path+'/result',archive)
  await d1.post(path+'/result',archive,409)
  const completed=await newStudent.get()
  const reports=completed.records.filter(r=>r.sourceId===booking.id)
  assert.equal(reports.length,1)
  assert.equal(reports[0].values.height,169)
  assert.ok(!JSON.stringify(reports).includes(correction.reason))
  assert.equal(reports[0].values.findings[0].value,member.oral)
  assert.equal(reports[0].values.contributors.find(m=>m.doctorId==='D002').note,member.summary)
  assert.equal(completed.appointments.find(a=>a.id===booking.id).status,'已完成')
  mark('跨科体检组排班冲突与分工校验、独立暂存、组员权限、定向退回与版本保护、全组提交后组长唯一归档')
 }
 const hashes=await databaseQuery(`SELECT COUNT(*) FROM ${testName}.sys_users WHERE password_hash LIKE '$2%'`);assert.equal(Number(hashes),(await admin.get()).users.length)
 await stop();await start();const persisted=await new Client().login('DEMO-S001');workspace=await persisted.get();assert.equal(workspace.consultations.find(x=>x.id===c.id).status,'已结束');assert.equal(workspace.assessments.find(a=>a.id===assessment.id).score,50);assert.equal((await admin.get()).submissions.filter(s=>s.id.startsWith('CHSIM_')).length,18)
 mark('密码BCrypt哈希保存及服务重启后的MySQL持久化')
 assert.deepEqual((await admin.get()).schedules.filter(s=>s.id.startsWith('CAT11_')).map(s=>s.id).sort(),catalogIds)
 assert.equal(Number(await databaseQuery(`SELECT COUNT(*) FROM ${testName}.data_packages WHERE package_key='department-services-v1'`)),1)
 mark('服务目录重启后不重复安装，不重置已有账号、排班及历史业务')
 assert.equal((await d1.get()).doctorAttendance.history.length,3)
 mark('医生签到历史重启后保留，学生仅能查看公开接诊安排')
 await databaseQuery(`UPDATE ${testName}.sys_users SET role='doctor' WHERE id='S006'`)
 try{const history=await admin.get();assert.ok(history.authorizedStudentIds.includes('S006'));assert.ok(history.records.some(r=>r.studentId==='S006'));assert.equal((await admin.get('/admin/students/S006/profile')).id,'S006')}finally{await databaseQuery(`UPDATE ${testName}.sys_users SET role='student' WHERE id='S006'`)}
 mark('身份维护后历史学生档案仍可由管理员追溯，当前学生统计不混入医生')

 await testPosters({admin,student:s1,other:s2,port,mark})
 await testAssistantProgress({student:s1,other:s2,doctor:d1,port,mark})
 await testAssistant({student:s1,other:s2,doctor:d1,fixture,databaseQuery,schema:testName,mark,restart:async()=>{await stop();await start()}})
 await writeFile(join(outDir,'integration-report.json'),JSON.stringify({executedAt:new Date().toISOString(),database:'MySQL 8',isolatedSchema:true,checks,errors:[]},null,2));console.log(`Completed ${checks.length} backend integration checks.`)
}catch(error){console.error(error);process.exitCode=1}
finally{await stop();await fixture?.close();if(created){assert.match(testName,/^campus_health_test_[0-9a-f]+$/);await databaseQuery(`REVOKE ALL PRIVILEGES ON ${testName}.* FROM 'campus_health'@'127.0.0.1'; DROP DATABASE ${testName}`).catch(e=>console.error('测试库清理失败：'+e.message))}}
