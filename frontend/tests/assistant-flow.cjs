const assert=require('node:assert/strict'),path=require('node:path')

async function openServiceSettings(page) {
 const details = page.locator('.chat-service-details')
 await details.waitFor()
 if (!(await details.evaluate(el => el.open))) await details.locator('summary').click()
}


// 验收入口 · 在线问诊与健康档案验收
module.exports=async({pages,setPage,nav,dialog,fill,snapshot,output,mark})=>{
 let page=pages.doctor;setPage(page)
 await nav('问诊处理');await page.getByRole('button',{name:/^已结束/}).click();await page.locator('[data-consultation-id="CDLG_S001_0"]').click();await openServiceSettings(page);await page.getByText('这条案例资料用于参考，属于系统整理的示例。',{exact:true}).waitFor();assert.equal(await page.locator('.message.ai').count(),2);assert.doesNotMatch(await page.locator('.consultation-workspace').innerText(),/课程模拟|课程示例/)
 await page.getByRole('button',{name:'查看智能交接摘要',exact:false}).click();await page.locator('.assistant-brief').waitFor();assert.match(await page.locator('.record-drawer').innerText(),/系统整理的案例资料/);await page.getByRole('button',{name:'关闭详情',exact:true}).click()
 page=pages.student;setPage(page);await nav('健康问诊');await page.locator('[data-consultation-id="CDLG_S001_0"]').click();await openServiceSettings(page);await page.getByText('这条案例资料用于参考，属于系统整理的示例。',{exact:true}).waitFor();assert.equal(await page.locator('.message.ai').count(),2);assert.doesNotMatch(await page.locator('.consultation-workspace').innerText(),/课程模拟|课程示例/)
 mark('学生查看问诊案例资料，页面文案统一使用案例来源说明')
 page=pages.doctor;setPage(page)
 await page.getByRole('button',{name:'切换为暂时离开',exact:true}).click()
 await page.getByRole('button',{name:'恢复在线接诊',exact:true}).waitFor()
 page=pages.student;setPage(page);await nav('健康问诊')
 await page.getByRole('button',{name:'发起问诊',exact:true}).click();await fill('问诊标题','AI候诊浏览器联调');await fill('问题描述','课程测试：运动后有些不适，希望先补充信息等待医生了解。')
 await page.getByRole('dialog').getByLabel('启用智能候诊助手').check();await dialog('提交问诊')
 await page.locator('.message.ai').first().waitFor({timeout:35000});assert.match(await page.locator('.message.ai .message-meta').innerText(),/智能候诊助手/)
 const c=(await snapshot()).consultations.find(c=>c.subject==='AI候诊浏览器联调');assert.equal(c.status,'待接诊');assert.equal(c.aiBrief,undefined)
 await page.screenshot({path:path.join(output,'server-ai-waiting.png'),fullPage:true})
 await page.setViewportSize({width:390,height:844});await page.locator('.messages').evaluate(el=>el.scrollTop=el.scrollHeight);assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await page.screenshot({path:path.join(output,'server-ai-waiting-mobile.png'),fullPage:true});await page.setViewportSize({width:1440,height:1024})
 await page.getByLabel('补充问诊消息',{exact:true}).fill('补充：不适从昨天开始，想先了解需要补充哪些信息。');await page.getByRole('button',{name:'发送消息',exact:true}).click()
 await page.waitForFunction(()=>document.querySelectorAll('.message.ai').length===2,null,{timeout:35000})
 mark('学生主动开启智能候诊、待接诊自动多轮回复、明确AI身份与手机布局')

 page=pages.doctor;setPage(page);await nav('问诊处理');await page.reload();await page.locator('.app-shell').waitFor();await page.getByRole('button',{name:/^待接诊/}).click();await page.locator('.conversation-item').filter({hasText:'AI候诊浏览器联调'}).click();await openServiceSettings(page);await page.getByRole('button',{name:'查看智能交接摘要',exact:false}).click();await page.locator('.assistant-brief').waitFor();assert.match(await page.locator('.assistant-brief').innerText(),/缺失资料/)
 await page.screenshot({path:path.join(output,'server-ai-handoff.png'),fullPage:false});await page.getByRole('button',{name:'关闭详情',exact:true}).click()
 await page.getByRole('button',{name:'接诊此问诊',exact:true}).click();await dialog('确认接诊');await page.getByRole('button',{name:'切换为暂时离开',exact:true}).waitFor()
 page=pages.student;setPage(page);await page.reload();await page.locator('.conversation-item').filter({hasText:'AI候诊浏览器联调'}).click();await openServiceSettings(page);await page.getByText('医生在线，由医生继续回复',{exact:true}).waitFor()
 await page.getByLabel('补充问诊消息',{exact:true}).fill('医生在线时补充目前的情况。');await page.getByRole('button',{name:'发送消息',exact:true}).click();await page.waitForTimeout(7000);assert.equal((await snapshot()).consultations.find(item=>item.id===c.id).messages.filter(m=>m.sender==='AI助手').length,2)
 page=pages.doctor;setPage(page);await page.getByRole('button',{name:'切换为暂时离开',exact:true}).click()
 page=pages.student;setPage(page);await page.waitForFunction(()=>document.querySelectorAll('.message.ai').length===3,null,{timeout:35000});await page.getByRole('button',{name:'关闭智能候诊',exact:true}).click();await page.getByRole('button',{name:'开启智能候诊',exact:true}).waitFor();assert.equal((await snapshot()).consultations.find(item=>item.id===c.id).assistant.enabled,false)
 page=pages.doctor;setPage(page);await page.getByRole('button',{name:'恢复在线接诊',exact:true}).click();await page.getByRole('button',{name:'智能摘要草稿',exact:true}).click();await page.getByRole('dialog').getByRole('button',{name:'生成草稿',exact:true}).click();await page.getByRole('dialog').getByRole('heading',{name:'审核智能摘要草稿',exact:true}).waitFor();assert.match(await page.getByRole('dialog').getByLabel('病历摘要与处理意见').inputValue(),/隔离测试摘要/);await dialog('取消')
 await page.getByRole('button',{name:'结束问诊',exact:true}).click();await fill('病历摘要与处理意见','浏览器隔离测试：医生核对后归档。');await dialog('结束并归档')
 mark('医生离开后AI接续、在线接管暂停、私有交接摘要、手动草稿审核与学生关闭AI')
 await require('./ai-progress-flow.cjs')({page:pages.student,output,mark})
 page=pages.student;setPage(page);await nav('健康问诊');await page.getByRole('button',{name:'发起问诊',exact:true}).click();await fill('问诊标题','AI调用失败显示验证');await fill('问题描述','AI_FIXTURE_FAIL');await page.getByRole('dialog').getByLabel('启用智能候诊助手').check();await dialog('提交问诊')
 await page.locator('.assistant-error').waitFor({timeout:35000});assert.match(await page.locator('.assistant-error').innerText(),/智能回复失败.*503.*学生原消息已保存/s);await page.getByRole('button',{name:'重试智能回复',exact:true}).waitFor();await page.screenshot({path:path.join(output,'server-ai-failed.png'),fullPage:true});await page.getByRole('button',{name:'关闭智能候诊',exact:true}).click();await page.getByRole('button',{name:'开启智能候诊',exact:true}).waitFor();assert.match(await page.locator('.assistant-error').innerText(),/智能候诊已关闭/);assert.equal(await page.getByRole('button',{name:'重试智能回复',exact:true}).count(),0)
 const failedCase=(await snapshot()).consultations.find(c=>c.subject==='AI调用失败显示验证');assert.equal(failedCase.messages[0].content,'AI_FIXTURE_FAIL')
 page=pages.doctor;setPage(page);await nav('问诊处理');await page.reload();await page.locator('.app-shell').waitFor();await page.getByRole('button',{name:/^待接诊/}).click();await page.locator('.conversation-item').filter({hasText:'AI调用失败显示验证'}).click();await page.locator('.assistant-error').waitFor();assert.match(await page.locator('.assistant-error').innerText(),/智能回复失败.*医生.*继续接诊/s)
 mark('深度求索失败原因与原消息保留提示同时展示在学生端和医生端')
 setPage(pages.student)
}
