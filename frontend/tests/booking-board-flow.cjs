const assert=require('node:assert/strict'),path=require('node:path')

// 检查入口 · 预约模块优化与回归测试
module.exports=async({page,snapshot,bookingInitial,morning,output,mark})=>{
 await page.getByLabel('体检日期',{exact:true}).fill(morning.date)
 await page.getByRole('region',{name:'科室与体检时段总览',exact:true}).waitFor()
 assert.match(await page.locator('.booking-board thead').innerText(),new RegExp(morning.start.slice(0,5)))
 await page.locator(`[data-schedule-id="${morning.id}"]`).click()
 await page.getByRole('button',{name:'时段卡片',exact:true}).click();assert.equal(await page.locator(`[data-schedule-id="${morning.id}"]`).getAttribute('aria-pressed'),'true')
 await page.getByRole('button',{name:'时段总览',exact:true}).click();assert.equal(await page.locator(`[data-schedule-id="${morning.id}"]`).getAttribute('aria-pressed'),'true')
 const full=bookingInitial.schedules.find(s=>s.status==='开放'&&s.date>=bookingInitial.serverDate&&s.capacity<=s.reserved&&bookingInitial.hospitals.find(h=>h.id===s.hospitalId)?.kind==='campus')
 await page.getByLabel('体检日期',{exact:true}).fill(full.date);assert.equal(await page.locator(`[data-schedule-id="${full.id}"]`).isEnabled(),false)
 await page.getByRole('checkbox',{name:/只看可约/}).check();assert.equal(await page.locator(`[data-schedule-id="${full.id}"]`).count(),0)
 assert.equal(await page.locator('[data-schedule-id]:disabled').count(),0)
 await page.getByRole('checkbox',{name:/只看可约/}).uncheck();assert.equal(await page.locator(`[data-schedule-id="${full.id}"]`).isEnabled(),false)
 await page.getByLabel('体检日期',{exact:true}).fill(morning.date);await page.locator(`[data-schedule-id="${morning.id}"]`).click();await page.screenshot({path:path.join(output,'server-booking-board.png'),fullPage:true,animations:'disabled'})
 await page.setViewportSize({width:390,height:844});await page.waitForFunction(()=>document.querySelector('.sidebar').getBoundingClientRect().right<=1)
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true)
 const mobile=page.getByLabel('手机预约核对',{exact:true});await mobile.waitFor();assert.equal(await mobile.evaluate(el=>el.getBoundingClientRect().bottom<=innerHeight+1),true)
 await page.getByRole('button',{name:'核对预约',exact:true}).click();assert.match(await page.getByRole('dialog').innerText(),/负责医生：.*报到地点：/s)
 await page.getByRole('dialog').getByRole('button',{name:'取消',exact:true}).click();await page.screenshot({path:path.join(output,'server-booking-board-mobile.png'),fullPage:true,animations:'disabled'});await page.setViewportSize({width:1440,height:1024})
 assert.equal((await snapshot()).appointments.length,bookingInitial.appointments.length)
 mark('科室时段总览按真实排班展示、可约筛选、卡片往返保留选择、手机固定核对入口且未提前创建预约')
}
