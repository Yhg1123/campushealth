const assert=require('node:assert/strict'),path=require('node:path')
module.exports=async function({page,output,mark}){
 await page.goto(page.url().split('#')[0]+'#/student/consultations');await page.locator('.app-shell[data-page="consultations"]').waitFor()
 await page.getByRole('button',{name:'发起问诊',exact:true}).click();const dialog=page.getByRole('dialog');await dialog.getByLabel('问诊标题',{exact:false}).fill('AI流式进度显示验证');await dialog.getByLabel('问题描述',{exact:false}).fill('AI_FIXTURE_STREAM_SLOW：等待实时回复。');await dialog.getByLabel('启用 AI 候诊助手').check();await dialog.getByRole('button',{name:'提交问诊',exact:true}).click();await dialog.waitFor({state:'hidden'})
 await page.locator('.assistant-progress').waitFor();assert.match(await page.locator('.assistant-progress').innerText(),/整理问题.*连接服务.*生成回复.*保存结果/s)
 await page.locator('.ai-progress-preview').waitFor({timeout:20000});assert.equal(await page.locator('.message.ai').count(),0);assert.doesNotMatch(await page.locator('.assistant-progress').innerText(),/PRIVATE_INTERNAL_REASONING|主诉与时间线|doctorBrief/)
 const before=await page.locator('.ai-progress-preview').innerText();await page.screenshot({path:path.join(output,'server-ai-streaming-progress.png'),fullPage:false})
 await page.setViewportSize({width:390,height:844});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await page.getByRole('button',{name:'展开阅读',exact:true}).click();await page.getByRole('dialog',{name:'完整问诊对话',exact:true}).waitFor();await page.screenshot({path:path.join(output,'server-ai-streaming-mobile.png'),fullPage:false})
 await page.locator('.message.ai').waitFor({timeout:20000});await page.locator('.assistant-progress').waitFor({state:'hidden'});assert.match(await page.locator('.message.ai .bubble').innerText(),new RegExp(before.slice(0,5)));assert.equal(await page.locator('.message.ai').count(),1);await page.getByRole('button',{name:'收起窗口',exact:true}).click();await page.setViewportSize({width:1440,height:1024})
 mark('AI处理阶段与用时实时显示、回复在完成前逐步出现、正式消息只保存一次及手机展开阅读')
}
