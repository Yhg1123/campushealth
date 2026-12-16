const assert=require('node:assert/strict'),path=require('node:path')

// 验收入口 · 体检预约模块验收与演示准备
module.exports=async({page,booking,snapshot,output,fill,dialog,mark})=>{
 await page.reload();await page.locator('.app-shell').waitFor();await page.getByRole('button',{name:/^我的预约/}).click()
 await page.locator(`[data-appointment-id="${booking.id}"]`).click()
 const detail=page.getByLabel('选中预约详情',{exact:true})
 assert.equal(await detail.getAttribute('data-selected-appointment'),booking.id)
 await detail.getByLabel('体检服务指引',{exact:true}).waitFor()
 assert.ok((await detail.innerText()).includes(booking.guide.checkinLocation||booking.guide.hospitalName))
 assert.ok((await detail.innerText()).includes(booking.guide.start))
 const search=page.getByLabel('搜索我的预约',{exact:true})
 const another=(await snapshot()).appointments.find(a=>a.id!==booking.id)
 if(another){await search.fill(another.id);await page.locator(`[data-appointment-id="${another.id}"]`).click();assert.equal(await search.inputValue(),another.id,'选择搜索结果后应保留检索条件')}
 await search.fill(booking.id);assert.equal(await page.locator('[data-appointment-id]').count(),1)
 await search.fill('没有这种体检安排');await page.getByRole('heading',{name:'暂无符合条件的预约',exact:true}).waitFor();await page.getByRole('button',{name:'查看全部预约',exact:true}).click()
 await page.getByRole('group',{name:'筛选我的预约'}).getByRole('button',{name:/^待参加/}).click();assert.equal(await page.locator(`[data-appointment-id="${booking.id}"]`).count(),1)
 await page.getByRole('group',{name:'筛选我的预约'}).getByRole('button',{name:/^全部预约/}).click()
 const data=await snapshot(),past=data.appointments.find(a=>a.status==='已确认'&&(a.guide?.date||data.schedules.find(s=>s.id===a.scheduleId)?.date)<data.serverDate)
 if(past){await page.locator(`[data-appointment-id="${past.id}"]`).click();assert.match(await detail.locator('.guide-status').innerText(),/时段已过.*待核对/s);assert.equal(await detail.getByRole('button',{name:'取消预约',exact:true}).count(),0);assert.match(await detail.innerText(),/已超过自行取消期限/)}
 await page.locator(`[data-appointment-id="${booking.id}"]`).click();await page.screenshot({path:path.join(output,'server-my-appointments.png'),fullPage:true})
 await page.setViewportSize({width:390,height:844});await page.waitForFunction(()=>document.querySelector('.sidebar').getBoundingClientRect().right<=1);await page.evaluate(()=>scrollTo(0,0));assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true)
 await page.locator(`[data-appointment-id="${booking.id}"]`).click();await page.waitForFunction(()=>{const top=document.querySelector('.appointment-detail')?.getBoundingClientRect().top;return top>=60&&top<100});assert.ok(await detail.evaluate(el=>el.getBoundingClientRect().top>=60&&el.getBoundingClientRect().top<100),'手机选择后应直接定位到安排详情')
 await page.getByRole('button',{name:'返回预约列表',exact:true}).click();await page.evaluate(()=>scrollTo(0,0));await page.screenshot({path:path.join(output,'server-my-appointments-mobile.png'),fullPage:true})
 await page.setViewportSize({width:1440,height:1024});await detail.getByRole('button',{name:'取消预约',exact:true}).click();await fill('取消原因','浏览器回归：调整时间');await dialog('确认取消')
 const after=await snapshot();assert.equal(after.appointments.find(a=>a.id===booking.id).status,'已取消');assert.match(await detail.innerText(),/本次预约已取消/)
 await page.getByRole('group',{name:'筛选我的预约'}).getByRole('button',{name:/^已取消/}).click();assert.equal(await page.locator(`[data-appointment-id="${booking.id}"]`).count(),1)
 await page.getByRole('button',{name:'预约新的体检',exact:true}).click();await page.locator('.appointment-booking').waitFor()
 mark('我的预约按日期选卡、地点流程直接展示、搜索筛选、过期核对提示、手机定位与取消后同步')
}
