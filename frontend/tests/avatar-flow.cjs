const assert=require('node:assert/strict'),path=require('node:path')

module.exports=async function testAvatar(page,output){
 const avatar=page.locator('.health-profile-3d'),canvas=avatar.locator('canvas')
 await page.waitForFunction(()=>document.querySelector('.health-profile-3d')?.dataset.renderReady==='true')
 assert.equal(await canvas.evaluate(el=>el.width>0&&el.height>0),true)
 assert.equal(await avatar.locator('.h3d-rotate-controls,.h3d-state-head,.h3d-modes').count(),0)
 assert.doesNotMatch(await avatar.innerText(),/选择状态|手动预览|恢复跟随记录/)
 await page.emulateMedia({reducedMotion:'no-preference'})
 const initialYaw=await avatar.getAttribute('data-yaw')
 await page.waitForFunction(initial=>Math.abs(Number(document.querySelector('.health-profile-3d').dataset.yaw)-Number(initial))>2,initialYaw)
 await canvas.press('Space')
 const yawBefore=await avatar.getAttribute('data-yaw')
 await canvas.press('ArrowRight')
 assert.ok(Number(await avatar.getAttribute('data-yaw'))-Number(yawBefore)>20)
 const box=await canvas.boundingBox()
 await page.mouse.move(box.x+box.width*.4,box.y+box.height*.5);await page.mouse.down()
 const beforeDrag=Number(await avatar.getAttribute('data-yaw'))
 await page.mouse.move(box.x+box.width*.7,box.y+box.height*.5,{steps:8});await page.mouse.up()
 assert.ok(Number(await avatar.getAttribute('data-yaw'))>beforeDrag+20)
 assert.equal(await avatar.getAttribute('data-auto-rotate'),'false','dragging must preserve a manually paused rotation')
 await page.emulateMedia({reducedMotion:'reduce'})
 const api=new URL('/api/',page.url()).href
 const health=await(await page.request.get(api+'health')).json()
 assert.match(health.instanceId,/^campus_health_test_/,'avatar fixtures must only write to the isolated UI database')
 const original=(await(await page.request.get(api+'workspace')).json()).profile
 const session=await(await page.request.get(api+'auth/me')).json()
 const headers={Origin:new URL(page.url()).origin,'X-CSRF-Token':session.csrfToken}
 try{
  for(const [id,concern] of Object.entries({rest:'暂时没有需要持续观察的问题。',tired:'最近感到疲惫。',head:'这两天头部不适。',abdomen:'今天腹部不适。',knee:'运动后膝盖不适。',stress:'最近感觉压力很大。'})){
   const response=await page.request.put(api+'profile',{headers,data:{...original,currentConcern:concern}})
   assert.equal(response.status(),200)
   await page.reload()
   await page.waitForFunction(expected=>document.querySelector('.health-profile-3d')?.dataset.renderReady==='true'&&document.querySelector('.health-profile-3d')?.dataset.pose===expected,id)
   assert.equal(await avatar.locator('.h3d-rotate-controls,.h3d-state-head,.h3d-modes').count(),0)
   await page.waitForTimeout(1200)
   await avatar.screenshot({path:path.join(output,`server-avatar-${id}.png`)})
  }
 }finally{
  const restored=await page.request.put(api+'profile',{headers,data:original});assert.equal(restored.status(),200)
 }
 await page.reload();await page.waitForFunction(()=>document.querySelector('.health-profile-3d')?.dataset.renderReady==='true')
 assert.equal(await avatar.getAttribute('data-auto-rotate'),'false')
 await page.emulateMedia({reducedMotion:'no-preference'})
 await page.waitForFunction(()=>document.querySelector('.health-profile-3d')?.dataset.autoRotate==='true')
}
