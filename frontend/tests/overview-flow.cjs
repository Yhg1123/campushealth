// 【前端测试】【工作台】核对工作台统计数字与点击后到达的业务列表。
const assert=require('node:assert/strict'),path=require('node:path')

module.exports=async({page,nav,snapshot,output,mark})=>{
 await nav('健康首页')
 const data=await snapshot(),today=data.serverDate
 const guide=a=>a.guide||data.schedules.find(s=>s.id===a.scheduleId)||{}
 const upcoming=data.appointments.filter(a=>!a.isSimulated&&['待确认','已确认'].includes(a.status)&&guide(a).date&&(guide(a).date>today||(guide(a).date===today&&guide(a).end.slice(0,5)>data.serverTime.slice(0,5)))).sort((a,b)=>`${guide(a).date} ${guide(a).start}`.localeCompare(`${guide(b).date} ${guide(b).start}`))
 const live=data.consultations.filter(c=>!c.isSimulated&&['待接诊','进行中'].includes(c.status)).sort((a,b)=>(b.messages.at(-1)?.at||b.createdAt).localeCompare(a.messages.at(-1)?.at||a.createdAt))
 assert.equal(await page.locator('[data-home-action]').count(),4)
 assert.equal(await page.locator('.student-home .stats-grid').count(),0)
 assert.equal(await page.locator('[data-home-action="appointments"] .home-shortcut-count strong').innerText(),String(upcoming.length))
 if(upcoming.length){await page.locator('[data-home-task="appointment"]').click();assert.equal(new URLSearchParams(page.url().split('?')[1]).get('appointment'),upcoming[0].id);await page.locator('.checkup-guide').waitFor()}
 else{await page.locator('[data-home-action="appointments"]').click();await page.locator('.appointment-booking').waitFor()}
 await nav('健康首页')
 if(live.length){await page.locator('[data-home-task="consultation"]').click();assert.equal(new URLSearchParams(page.url().split('?')[1]).get('consultation'),live[0].id);await page.locator(`[data-consultation-id="${live[0].id}"][aria-pressed="true"]`).waitFor()}
 else{await page.locator('[data-home-action="consultations"]').click();await page.getByRole('dialog').getByRole('heading',{name:'发起健康问诊',exact:true}).waitFor();await page.getByRole('dialog').getByRole('button',{name:'取消',exact:true}).click()}
 await nav('健康首页')
 if(await page.locator('[data-home-task="survey"]').count()){const title=await page.locator('[data-home-task="survey"] strong').innerText();await page.locator('[data-home-task="survey"]').click();assert.equal(await page.locator('.survey-intro h2').innerText(),title);assert.ok(await page.locator('.survey-form .question').count())}
 await nav('健康首页');await page.locator('[data-home-action="surveys"]').click();assert.match(page.url(),/student\/surveys$/)
 await nav('健康首页');await page.locator('[data-home-action="records"]').click();assert.match(page.url(),/student\/records$/)
 await nav('健康首页')
 const record=page.locator('[data-home-record]').first()
 if(await record.count()){const id=await record.getAttribute('data-home-record');await record.click();assert.equal(new URLSearchParams(page.url().split('?')[1]).get('source'),data.records.find(r=>r.id===id).sourceId);await page.locator('.timeline-item .section-gap').waitFor()}
 await nav('健康首页');await page.getByRole('button',{name:'记录今天的情况',exact:false}).click();await page.getByLabel('补充今天的情况').waitFor();assert.equal(await page.getByLabel('补充今天的情况').evaluate(el=>el===document.activeElement),true)
 await nav('健康首页');await page.screenshot({path:path.join(output,'server-home-actionable.png'),fullPage:true})
 await page.setViewportSize({width:390,height:844});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await page.screenshot({path:path.join(output,'server-home-actionable-mobile.png'),fullPage:true});await page.setViewportSize({width:1440,height:1024})
 mark('首页按实际未完成事项展示个人安排，体检、问诊、问卷、档案及健康跟进入口可直接办理')
}
