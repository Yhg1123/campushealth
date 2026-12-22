// 【前端测试】【活动海报】核对管理端编辑、学生端展示和海报详情。
const assert=require('node:assert/strict'),path=require('node:path')
module.exports=async function({admin,student,base,output,mark}){
 const snapshot=async p=>(await p.request.get(base+'api/workspace')).json()
 const goto=async(p,role,page)=>{await p.goto(base+`#/${role}/${page}`);await p.locator(`.app-shell[data-page="${page}"]`).waitFor()}
 const save=async()=>{const d=admin.getByRole('dialog');await d.getByRole('button',{name:'保存',exact:true}).click();await d.waitFor({state:'hidden'})}
 await goto(admin,'admin','banners');const ws=await snapshot(admin)
 const slot=ws.schedules.find(s=>s.date>ws.serverDate&&s.status==='开放'&&s.capacity>s.reserved&&!ws.appointments.some(a=>a.scheduleId===s.id&&a.studentId==='S001'&&['已确认','待确认','已完成'].includes(a.status))&&ws.hospitals.find(h=>h.id===s.hospitalId)?.kind==='campus')
 await admin.getByRole('button',{name:'新建活动海报',exact:true}).click();let d=admin.getByRole('dialog')
 await d.getByLabel('活动标题',{exact:true}).fill('冬季体检 · 预约入口联动')
 await d.getByLabel('简短说明',{exact:true}).fill('选择适合自己的时段，查看报到安排。')
 await d.getByLabel('上传海报图片',{exact:true}).setInputFiles({name:'bad.svg',mimeType:'image/svg+xml',buffer:Buffer.from('<svg/>')});await d.getByRole('alert').waitFor();assert.equal(await d.getByRole('alert').isVisible(),true);assert.match(await d.getByRole('alert').innerText(),/JPG|PNG/)
 await d.getByLabel('上传海报图片',{exact:true}).setInputFiles(path.join(__dirname,'../public/images/campus-running.jpg'))
 await d.getByRole('button',{name:'更换海报',exact:true}).waitFor()
 await d.getByLabel('指定预约时段',{exact:true}).selectOption(slot.id)
 await d.getByLabel('展示顺序',{exact:true}).fill('1')
 await d.getByLabel('公告与活动详情',{exact:true}).fill('请携带学生证。\n按预约时间到科室报到。')
 await admin.screenshot({path:path.join(output,'server-poster-editor.png'),fullPage:true})
 await save();let poster=(await snapshot(admin)).banners.find(b=>b.title==='冬季体检 · 预约入口联动');assert.ok(poster.imageId)
 // Show the new poster first without relying on the carousel clock.
 for(const id of ['B001','B002']){const card=admin.locator(`[data-banner-id="${id}"]`);await card.getByRole('button',{name:'停用',exact:true}).click();await admin.getByRole('dialog').getByRole('button',{name:'确认更改',exact:true}).click();await admin.getByRole('dialog').waitFor({state:'hidden'})}
 await goto(student,'student','overview');await student.reload();await student.locator('.welcome-hero h2').waitFor();assert.equal(await student.locator('.welcome-hero h2').innerText(),poster.title)
 await student.locator('.welcome-hero .banner-photo').evaluate(image=>image.decode());assert.match(await student.locator('.welcome-hero .banner-photo').getAttribute('src'),/^\/api\/poster-images\//)
 await student.locator('.welcome-hero').getByRole('button',{name:'活动详情',exact:true}).click();assert.match(await student.getByRole('dialog').innerText(),/按预约时间到科室报到/);await student.getByRole('button',{name:'关闭详情',exact:true}).click()
 await student.locator('.welcome-hero .hero-cta').click();await student.locator('.appointment-booking').waitFor();assert.equal(new URL(student.url().split('#')[1],'http://local').searchParams.get('schedule'),slot.id);assert.equal(await student.getByLabel('校内科室',{exact:true}).inputValue(),slot.hospitalId);assert.equal(await student.getByLabel('体检类型',{exact:true}).inputValue(),slot.typeId);assert.equal(await student.getByLabel('体检日期',{exact:true}).inputValue(),slot.date);assert.equal(await student.locator('.booking-confirm').isEnabled(),true)
 await goto(admin,'admin','banners');await admin.locator(`[data-banner-id="${poster.id}"]`).getByRole('button',{name:'编辑',exact:true}).click();d=admin.getByRole('dialog');await d.getByRole('button',{name:'问卷提醒',exact:true}).click()
 const studentData=await snapshot(student),survey=studentData.surveys.find(s=>s.status==='已发布'&&s.start<=ws.serverDate&&s.end>=ws.serverDate&&!s.assessmentEnabled&&!studentData.submissions.some(a=>!a.isSimulated&&a.surveyId===s.id&&a.version===s.version&&['待审核','已通过'].includes(a.status)))
 assert.ok(survey);await d.getByLabel('活动标题',{exact:true}).fill('健康服务反馈 · 请填写问卷');await d.getByLabel('关联问卷',{exact:true}).selectOption(survey.id);await save()
 await goto(student,'student','overview');await student.reload();await student.locator('.welcome-hero h2').waitFor();assert.match(await student.locator('.welcome-hero h2').innerText(),/健康服务反馈/)
 await student.locator('.welcome-hero .hero-cta').click();await student.locator('.survey-form').waitFor();assert.match(await student.locator('.survey-intro h2').innerText(),new RegExp(survey.title))
 for(const q of await student.locator('.survey-form .question').all()){const radios=q.locator('input[type="radio"]'),checkbox=q.locator('input[type="checkbox"]');if(await radios.count())await radios.first().check();else if(await checkbox.count())await checkbox.first().check();else await q.locator('textarea').fill('已了解活动安排。')}
 await student.getByRole('button',{name:'提交问卷',exact:true}).click();await student.locator('.survey-form').waitFor({state:'hidden'});assert.equal((await snapshot(student)).banners.some(b=>b.id===poster.id),false)
 mark('活动海报上传与保存、准确排班直达、详情阅读和问卷填写后自动隐藏')
 await goto(admin,'admin','banners');await admin.locator(`[data-banner-id="${poster.id}"]`).getByRole('button',{name:'编辑',exact:true}).click();d=admin.getByRole('dialog');await d.getByRole('button',{name:'校园公告',exact:true}).click();await d.getByLabel('活动标题',{exact:true}).fill('校园健康服务通知');await d.getByLabel('展示样式',{exact:true}).selectOption('poster');await save()
 await goto(student,'student','overview');await student.reload();await student.locator('.welcome-hero h2').waitFor();await student.setViewportSize({width:390,height:844});assert.equal(await student.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await student.screenshot({path:path.join(output,'server-activity-poster-mobile.png'),fullPage:true});await student.locator('.welcome-hero .hero-cta').click();assert.equal(await student.getByRole('dialog').locator('img').count(),1);await student.getByRole('button',{name:'关闭详情',exact:true}).click();await student.setViewportSize({width:1440,height:1000})
 await goto(admin,'admin','banners');await admin.setViewportSize({width:390,height:844});await admin.locator(`[data-banner-id="${poster.id}"]`).getByRole('button',{name:'编辑',exact:true}).click();assert.equal(await admin.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await admin.screenshot({path:path.join(output,'server-poster-editor-mobile.png'),fullPage:true});await admin.getByRole('dialog').getByRole('button',{name:'取消',exact:true}).click();await admin.setViewportSize({width:1440,height:1024})
 await admin.locator(`[data-banner-id="${poster.id}"]`).getByRole('button',{name:'停用',exact:true}).click();await admin.getByRole('dialog').getByRole('button',{name:'确认更改',exact:true}).click();await admin.getByRole('dialog').waitFor({state:'hidden'})
 for(const id of ['B001','B002']){await admin.locator(`[data-banner-id="${id}"]`).getByRole('button',{name:'启用',exact:true}).click();await admin.getByRole('dialog').getByRole('button',{name:'确认更改',exact:true}).click();await admin.getByRole('dialog').waitFor({state:'hidden'})}
 mark('完整公告海报、移动端编辑与阅读、自适应布局及发布状态同步')
}
