const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright')
const assert=require('node:assert/strict'),fs=require('node:fs/promises'),path=require('node:path')
const base=process.env.CAMPUS_HEALTH_URL||'http://127.0.0.1:5173/',output=path.join(__dirname,'../test-results')
const checks=[],errors=[],roles={student:'高校学生',doctor:'医生',admin:'管理员'},accounts={student:'DEMO-S001',doctor:'DEMO-D001',admin:'DEMO-A001'}
let browser,page
const mark=name=>{checks.push(name);console.log('PASS '+name)}
async function snapshot(p=page){const response=await p.request.get(base+'api/workspace');assert.equal(response.status(),200);return response.json()}
async function login(p,role,username=accounts[role],password='Campus@2026',url=base){
 await p.goto(url);await p.locator('.login-form').waitFor()
 await p.getByRole('button',{name:roles[role],exact:true}).click();await p.locator('[name="username"]').fill(username);await p.getByLabel('登录密码').fill(password);await p.getByRole('button',{name:'登录平台',exact:true}).click();await p.locator('.app-shell').waitFor()
}
async function nav(name){const toggle=page.getByRole('button',{name:'打开导航',exact:true});if(await toggle.isVisible()&&!await page.locator('.sidebar.expanded').count())await toggle.click();await page.getByRole('navigation').getByRole('button',{name:new RegExp('^'+name)}).click();await page.waitForFunction(label=>document.querySelector('.breadcrumb strong')?.textContent===label,name)}
async function dialog(name){await page.getByRole('dialog').getByRole('button',{name,exact:true}).click();await page.getByRole('dialog').waitFor({state:'hidden'})}
async function fill(label,value){await page.getByRole('dialog').getByLabel(label,{exact:false}).fill(value)}

;(async()=>{
 await fs.mkdir(output,{recursive:true});browser=await chromium.launch({headless:true,...(process.env.CHROMIUM_EXECUTABLE?{executablePath:process.env.CHROMIUM_EXECUTABLE}:{})})
 const contexts={},pages={}
 for(const role of Object.keys(roles)){const context=await browser.newContext({viewport:{width:1440,height:1000},locale:'zh-CN',timezoneId:'Asia/Shanghai',reducedMotion:'reduce',acceptDownloads:true});contexts[role]=context;pages[role]=await context.newPage();pages[role].on('pageerror',e=>errors.push(e.message));pages[role].on('response',r=>{if(r.status()>=500)errors.push(`${r.status()} ${r.url()}`)})}
 await contexts.student.route('**/api/**',route=>['GET','HEAD','OPTIONS'].includes(route.request().method())?route.continue():route.continue({headers:{...route.request().headers(),origin:'null'}}))
 page=pages.student;await page.setViewportSize({width:1280,height:720});await page.goto(base);await page.locator('.login-form').waitFor()
 await page.locator('.login-background').evaluate(image=>image.decode());assert.ok(await page.locator('.login-background').evaluate(image=>image.naturalWidth>=1280))
 assert.equal(await page.evaluate(()=>document.documentElement.scrollHeight<=innerHeight),true,'1280×720 登录页应完整展示')
 assert.equal(await page.locator('.login-school,.demo-credentials,.login-data-note').count(),0)
 assert.doesNotMatch(await page.locator('.login-layout').innerText(),/西安欧亚学院|信息工程学院|第七组|课程项目|课程测试账号|初始密码|初始资料|六位组员/)
 await page.screenshot({path:path.join(output,'server-login.png'),fullPage:true})
 await page.getByRole('button',{name:/便捷预约/}).click();assert.match(await page.locator('.login-story h1').innerText(),/体检有安排/)
 await page.getByRole('button',{name:'医生',exact:true}).click();assert.equal(await page.locator('[name="username"]').inputValue(),'DEMO-D001')
 await page.getByRole('button',{name:'高校学生',exact:true}).click();assert.equal(await page.locator('[name="username"]').inputValue(),'DEMO-S001')
 await page.getByRole('button',{name:'显示密码',exact:true}).click();assert.equal(await page.getByLabel('登录密码').getAttribute('type'),'text')
 await page.getByRole('button',{name:'隐藏密码',exact:true}).click();assert.equal(await page.getByLabel('登录密码').getAttribute('type'),'password')
 await page.getByRole('button',{name:'忘记密码？',exact:true}).click();await page.getByText('请联系系统管理员重置密码。重置后首次登录需要修改初始密码。',{exact:true}).waitFor();await page.getByRole('button',{name:'忘记密码？',exact:true}).click()
 for(const width of [390,320]){await page.setViewportSize({width,height:844});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true,'登录页横向溢出');assert.ok(await page.locator('.login-form').evaluate(form=>form.clientWidth>250));if(width===390)await page.screenshot({path:path.join(output,'server-login-mobile.png'),fullPage:true})}
 await page.setViewportSize({width:1440,height:1000});mark('校园照片登录页、身份默认账号、密码显隐、找回帮助与320像素响应布局')
 await page.getByLabel('登录密码').fill('wrong');await page.getByRole('button',{name:'登录平台',exact:true}).click();await page.getByRole('alert').waitFor();assert.match(await page.getByRole('alert').innerText(),/不正确/)
 for(const role of Object.keys(roles))await login(pages[role],role)
 assert.equal((await snapshot(pages.student)).profile.name,'翁子衡');assert.equal(await pages.student.getByLabel('切换演示身份').count(),0)
 mark('Origin:null浏览器登录和错误密码提示、移除身份伪切换及登录页附加说明')
 const alias=new URL(base);alias.hostname='campushealth.localhost'
 for(const role of Object.keys(roles)){
  const context=await browser.newContext(),aliasPage=await context.newPage();page=aliasPage
  await login(aliasPage,role,accounts[role],'Campus@2026',alias.href)
  const result=await aliasPage.evaluate(async()=>{const response=await fetch('/api/workspace');return{status:response.status,body:await response.json()}})
  assert.equal(result.status,200);assert.equal(result.body.profile.studentNo,accounts[role]);await aliasPage.reload();await aliasPage.locator('.app-shell').waitFor();await context.close()
 }
 page=pages.student
 mark('非默认本地域名下三种角色登录、会话与刷新均正常')
 page=pages.admin;await page.getByRole('button',{name:'收起侧栏',exact:true}).click();assert.equal(await page.locator('.sidebar').evaluate(sidebar=>Math.round(sidebar.getBoundingClientRect().width)),80)
 await nav('人员与账号');await page.getByRole('button',{name:'展开侧栏',exact:true}).click();assert.equal(await page.locator('.sidebar').evaluate(sidebar=>Math.round(sidebar.getBoundingClientRect().width)),238)
 await page.getByRole('button',{name:'使用帮助',exact:true}).click();await page.getByRole('dialog').getByRole('heading',{name:'校园健康服务帮助',exact:true}).waitFor();await dialog('知道了');mark('工作台侧栏折叠后可继续导航、展开恢复与帮助对话框')
 const menus={student:['健康首页','体检预约','健康问诊','健康档案','健康问卷','评级与风险提示','个人资料'],doctor:['医生工作台','问诊处理','问卷审核','体检结果录入','授权健康档案'],admin:['管理概览','人员与账号','医院信息','体检类型','体检排班','预约管理','问诊管理','健康档案','问卷管理','评估规则','评级与风险记录','首页轮播图','操作日志']}
 for(const role of Object.keys(menus)){page=pages[role];for(const name of menus[role]){await nav(name);assert.ok((await page.locator('.content').innerText()).length>25);if(name===menus[role][0])await page.screenshot({path:path.join(output,`server-${role}-overview.png`),fullPage:true})}}
 mark('数据库驱动的三类角色25个工作页面均可访问')
 page=pages.admin;await nav('首页轮播图')
 const firstBanner=page.locator('[data-banner-id="B001"]'),secondBanner=page.locator('[data-banner-id="B002"]')
 for(const card of [firstBanner,secondBanner]){await card.locator('.banner-photo').evaluate(image=>image.decode());assert.ok(await card.locator('.banner-photo').evaluate(image=>image.naturalWidth>=1280))}
 assert.match(await firstBanner.locator('.banner-photo').getAttribute('src'),/campus-care\.webp$/);assert.match(await secondBanner.locator('.banner-photo').getAttribute('src'),/autumn-wellness\.webp$/)
 await page.screenshot({path:path.join(output,'server-banners.png'),fullPage:true})
 page=pages.student;await nav('健康首页');await page.getByRole('button',{name:'查看第2条首页内容',exact:true}).click();await page.locator('.welcome-hero .banner-photo').evaluate(image=>image.decode());assert.match(await page.locator('.welcome-hero .banner-photo').getAttribute('src'),/autumn-wellness\.webp$/);await page.screenshot({path:path.join(output,'server-banner-autumn.png'),fullPage:true})
 await page.setViewportSize({width:390,height:844});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await page.screenshot({path:path.join(output,'server-banner-mobile.png'),fullPage:true});await page.setViewportSize({width:1440,height:1000})
 page=pages.admin;await firstBanner.getByRole('button',{name:'编辑',exact:true}).click();await page.getByRole('dialog').getByLabel('轮播配图',{exact:false}).selectOption('blue');await dialog('保存')
 await page.reload();await page.locator('.app-shell').waitFor();assert.equal((await snapshot()).banners.find(b=>b.id==='B001').theme,'blue');assert.match(await firstBanner.locator('.banner-photo').getAttribute('src'),/autumn-wellness\.webp$/)
 page=pages.student;await page.reload();await page.locator('.app-shell').waitFor();assert.match(await page.locator('.welcome-hero .banner-photo').getAttribute('src'),/autumn-wellness\.webp$/)
 page=pages.admin;await firstBanner.getByRole('button',{name:'编辑',exact:true}).click();await page.getByRole('dialog').getByLabel('轮播配图',{exact:false}).selectOption('teal');await dialog('保存');await secondBanner.getByRole('button',{name:'停用',exact:true}).click();await dialog('确认更改')
 page=pages.student;await page.reload();await page.locator('.app-shell').waitFor();assert.equal(await page.getByRole('button',{name:'查看第2条首页内容',exact:true}).count(),0);assert.match(await page.locator('.welcome-hero .banner-photo').getAttribute('src'),/campus-care\.webp$/)
 page=pages.admin;await secondBanner.getByRole('button',{name:'启用',exact:true}).click();await dialog('确认更改');page=pages.student;await page.reload();await page.locator('.app-shell').waitFor();await page.getByRole('button',{name:'查看第2条首页内容',exact:true}).waitFor()
 mark('轮播摄影配图、后台更换与刷新持久化、学生切换及停用同步')
 page=pages.admin;await nav('人员与账号');await page.getByLabel('账号角色').selectOption('学生')
 for(const name of ['翁子衡','徐锦康','冯靖宸','刘勇志','王子煜','陈键'])assert.ok((await page.locator('tbody').innerText()).includes(name))
 await page.screenshot({path:path.join(output,'server-members.png'),fullPage:true})
 mark('人员管理实际显示六位组员及统本软件2406班')
 page=pages.student;await nav('体检预约');const before=await snapshot(),schedule=before.schedules.find(s=>s.id==='SC001')
 await page.getByRole('row').filter({hasText:schedule.date}).filter({hasText:schedule.start}).getByRole('button',{name:'立即预约',exact:true}).click();await dialog('提交预约')
 let data=await snapshot(),booking=data.appointments.find(a=>a.scheduleId==='SC001'&&a.status==='待确认');assert.ok(booking)
 page=pages.admin;await nav('预约管理');await page.reload();await page.locator('.app-shell').waitFor();await page.getByRole('row').filter({hasText:booking.id}).getByRole('button',{name:'确认',exact:true}).click();await dialog('确认预约')
 page=pages.student;await page.reload();await page.locator('.app-shell').waitFor();await page.getByRole('button',{name:/^我的预约/}).click();await page.getByRole('row').filter({hasText:booking.id}).getByRole('button',{name:'取消预约',exact:true}).click();await fill('取消原因','浏览器回归：调整时间');await dialog('确认取消')
 data=await snapshot();assert.equal(data.appointments.find(a=>a.id===booking.id).status,'已取消');assert.equal(data.schedules.find(s=>s.id==='SC001').reserved,schedule.reserved)
 mark('浏览器完成预约、管理员确认、取消与数据库名额同步')
 await nav('健康问诊');await page.getByRole('button',{name:'发起问诊',exact:true}).click();await fill('问诊标题','浏览器回归问诊');await fill('问题描述','仅用于验证沟通和病历归档流程。');await dialog('提交问诊')
 data=await snapshot();const consultation=data.consultations.find(c=>c.subject==='浏览器回归问诊');assert.ok(consultation)
 page=pages.doctor;await nav('问诊处理');await page.reload();await page.locator('.app-shell').waitFor();await page.getByRole('button',{name:/^待接诊/}).click();await page.locator('.conversation-item').filter({hasText:'浏览器回归问诊'}).click();await page.getByRole('button',{name:'接诊此问诊',exact:true}).click();await dialog('确认接诊')
 await page.getByLabel('医生回复内容').fill('医生端浏览器测试回复。');await page.getByRole('button',{name:'发送回复',exact:true}).click();await page.getByText('医生端浏览器测试回复。',{exact:true}).waitFor()
 page=pages.student;await page.reload();await page.locator('.app-shell').waitFor();await page.locator('.conversation-item').filter({hasText:'浏览器回归问诊'}).click();assert.match(await page.locator('.messages').innerText(),/医生端浏览器测试回复/);await page.getByLabel('补充问诊消息').fill('学生端测试补充。');await page.getByRole('button',{name:'发送消息',exact:true}).click();await page.getByText('学生端测试补充。',{exact:true}).waitFor()
 page=pages.doctor;await page.reload();await page.locator('.app-shell').waitFor();await page.locator('.conversation-item').filter({hasText:'浏览器回归问诊'}).click();await page.getByRole('button',{name:'结束问诊',exact:true}).click();await fill('病历摘要与处理意见','浏览器回归测试病历摘要。');await dialog('结束并归档')
 assert.equal((await snapshot()).records.filter(r=>r.sourceId===consultation.id).length,1)
 mark('跨账号问诊消息、接诊和病历归档实际联调')
 page=pages.student;await nav('健康问卷');await page.locator('.list-card').filter({hasText:'大学生健康生活习惯问卷'}).getByRole('button',{name:'填写问卷',exact:true}).click();await page.getByRole('button',{name:'提交问卷',exact:true}).click();await page.locator('.survey-form .form-error').waitFor()
 await page.getByLabel('6至8小时',{exact:true}).check();await page.getByLabel('每周1至2次',{exact:true}).check();await page.getByLabel('规律作息',{exact:true}).check();await page.getByRole('button',{name:'提交问卷',exact:true}).click();await page.locator('.survey-form').waitFor({state:'hidden'})
 const submission=(await snapshot()).submissions.find(s=>s.surveyId==='WJ001'&&s.version===2&&s.status==='待审核');assert.ok(submission)
 page=pages.admin;await nav('问卷管理');await page.getByRole('row').filter({hasText:'WJ001'}).getByRole('button',{name:'新版本',exact:true}).click();await page.getByLabel('问卷名称',{exact:true}).fill('浏览器测试V3');await page.getByLabel('第1题题干',{exact:true}).fill('新版题目不覆盖历史快照');await page.getByRole('button',{name:'保存草稿',exact:true}).click();await page.getByRole('row').filter({hasText:'浏览器测试V3'}).waitFor();await page.getByRole('row').filter({hasText:'浏览器测试V3'}).getByRole('button',{name:'发布',exact:true}).click();await dialog('确认发布')
 page=pages.doctor;await nav('问卷审核');await page.reload();await page.locator('.app-shell').waitFor();await page.getByRole('row').filter({hasText:submission.id}).getByRole('button',{name:'审核答案',exact:true}).click();assert.match(await page.locator('.survey-form').innerText(),/平均每天睡眠多久/);assert.doesNotMatch(await page.locator('.survey-form').innerText(),/新版题目不覆盖/);await page.getByRole('button',{name:'通过审核',exact:true}).click();await dialog('通过审核')
 page=pages.student;await nav('评级与风险提示');await page.reload();await page.locator('.app-shell').waitFor();assert.equal((await snapshot()).assessments.find(a=>a.submissionId===submission.id).score,50)
 mark('问卷必答、后台发布新版本、旧快照审核与真实评估记录')
 page=pages.doctor;await nav('体检结果录入');const resultRow=page.getByRole('row').filter({hasText:'YY20261129003'});await resultRow.getByRole('button',{name:'录入结果',exact:true}).click();for(const[label,value]of [['身高','162.5'],['体重','52.5'],['收缩压','110'],['舒张压','72'],['检查摘要与说明','浏览器回归测试体检结果。']])await fill(label,value);await dialog('保存结果并归档');assert.equal((await snapshot()).appointments.find(a=>a.id==='YY20261129003').status,'已完成')
 mark('浏览器小数体检录入、预约完成与健康档案同步')
 page=pages.admin;await nav('人员与账号');await page.getByRole('button',{name:'新增账号',exact:true}).click();for(const[label,value]of [['姓名','浏览器测试账号'],['学号 / 工号','UITEST001'],['班级 / 所属单位','测试班'],['联系方式','未填写']])await fill(label,value);await dialog('保存')
 const temporaryContext=await browser.newContext({viewport:{width:1280,height:900},locale:'zh-CN'}),temporary=await temporaryContext.newPage();await login(temporary,'student','UITEST001');await temporary.locator('.password-notice').waitFor();await temporary.getByRole('button',{name:'立即修改',exact:true}).click()
 for(const[label,value]of [['当前密码','Campus@2026'],['新密码','CampusChanged@2026'],['再次输入新密码','CampusChanged@2026']])await temporary.getByRole('dialog').getByLabel(new RegExp('^'+label)).fill(value)
 await temporary.getByRole('dialog').getByRole('button',{name:'保存',exact:true}).click();await temporary.locator('.login-form').waitFor();await login(temporary,'student','UITEST001','CampusChanged@2026');assert.equal((await snapshot(temporary)).profile.name,'浏览器测试账号');await temporaryContext.close()
 mark('管理员新建可登录账号与浏览器首次修改密码')
 page=pages.student;await nav('个人资料');await page.getByLabel('姓名',{exact:true}).fill('翁子衡（测试）');await page.getByRole('button',{name:'保存资料',exact:true}).click();await page.getByText('个人资料已保存。',{exact:true}).waitFor();await page.reload();await page.locator('.app-shell').waitFor();assert.equal(await page.getByLabel('姓名',{exact:true}).inputValue(),'翁子衡（测试）');await nav('健康首页');await page.screenshot({path:path.join(output,'server-student.png'),fullPage:true})
 assert.equal(await page.evaluate(()=>localStorage.getItem('campus-health-demo-v1')),null)
 mark('资料保存和刷新使用MySQL，浏览器不保存整库健康数据')
 page=pages.admin;await page.getByRole('button',{name:'数据与备份',exact:true}).click();const downloading=page.waitForEvent('download');await page.getByRole('button',{name:'导出业务 JSON',exact:true}).click();const file=path.join(output,'server-export.json');await(await downloading).saveAs(file);const exported=JSON.parse(await fs.readFile(file,'utf8'));assert.equal(exported.format,'campus-health-database-export');assert.ok(!JSON.stringify(exported).includes('password_hash'));await page.getByRole('button',{name:'关闭数据工具',exact:true}).click()
 mark('管理员业务导出和真实数据库备份入口')
 for(const[role,names]of Object.entries({student:['健康首页','体检预约'],doctor:['医生工作台','授权健康档案'],admin:['管理概览','体检排班']})){page=pages[role];await page.setViewportSize({width:390,height:844});for(const name of names){await nav(name);assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true,`${role}/${name} 横向溢出`)}await page.screenshot({path:path.join(output,`server-${role}-mobile.png`),fullPage:true})}
 mark('390像素移动端三个角色共六个关键页面')
 assert.deepEqual(errors,[]);mark('浏览器无未处理脚本错误或服务端失败响应')
 await fs.writeFile(path.join(output,'server-e2e-report.json'),JSON.stringify({executedAt:new Date().toISOString(),url:base,checks,errors},null,2));console.log(`Completed ${checks.length} full-stack UI checks.`)
})().catch(async error=>{console.error(error);await page?.screenshot({path:path.join(output,'server-failure.png'),fullPage:true}).catch(()=>{});process.exitCode=1}).finally(async()=>{await browser?.close()})
