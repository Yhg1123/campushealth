// 【前端测试】【健康画像】核对人物模型、动作来源和历史记录切换后的显示。
const assert=require('node:assert/strict'),path=require('node:path')

module.exports=async function testAvatar(page,output,nav){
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
 await page.waitForFunction(before=>Number(document.querySelector('.health-profile-3d').dataset.yaw)-Number(before)>20,yawBefore)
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
  // 通过实际表单切换，不依赖整页刷新或“保存资料”。
  await nav('个人资料')
  const genderField=page.locator('#profile-gender')
  const genderApi='**/api/profile/gender'
  const draft='仅供验证，尚未保存的健康背景'
  await page.locator('#profile-medicalHistory').fill(draft)
  if(original.gender!=='男'){
   await genderField.selectOption('男')
   await page.locator('#profile-gender:enabled').waitFor()
  }
  let release
  const hold=new Promise(resolve=>{release=resolve})
  await page.route(genderApi,async route=>{await hold;await route.continue()},{times:1})
  const saved=page.waitForResponse(genderApi)
  try{
   await genderField.selectOption('女')
   assert.ok(await genderField.isDisabled())
   await nav('评级与风险提示')
   await page.locator('.health-profile-3d[data-model="female"][data-render-ready="true"]').waitFor()
  }finally{release()}
  assert.equal((await saved).status(),200)
  const readProfile=async()=>(await(await page.request.get(api+'workspace')).json()).profile
  assert.deepEqual(await readProfile(),{...original,gender:'女'})
  await avatar.screenshot({path:path.join(output,'server-avatar-switch.png')})
  await nav('个人资料')
  assert.equal(await page.locator('#profile-medicalHistory').inputValue(),draft)
  await page.route(genderApi,route=>route.abort(),{times:1})
  await genderField.selectOption('男')
  await page.locator('#gender-save-state').filter({hasText:'性别未保存，请重新选择。'}).waitFor()
  assert.equal(await genderField.inputValue(),'女')
  await page.getByRole('button',{name:'恢复修改',exact:true}).click()
  assert.equal(await genderField.inputValue(),'女')
  assert.equal(await page.locator('#profile-medicalHistory').inputValue(),original.medicalHistory)
  await nav('评级与风险提示')
  await page.reload()
  await page.locator('.health-profile-3d[data-model="female"][data-render-ready="true"]').waitFor()
  for(const [gender,model] of [['男','male'],['女','female'],['其他','neutral'],['未填写','neutral']]){
   const response=await page.request.put(api+'profile',{headers,data:{...original,gender,currentConcern:'最近感觉压力很大。'}})
   assert.equal(response.status(),200)
   await page.reload()
   await page.waitForFunction(()=>document.querySelector('.health-profile-3d')?.dataset.renderReady==='true')
   assert.equal(await avatar.getAttribute('data-model'),model)
   assert.equal(await avatar.getAttribute('data-pose'),'stress')
   const models=await page.evaluate(()=>performance.getEntriesByType('resource').map(r=>new URL(r.name).pathname).filter(p=>p.endsWith('.glb')))
   assert.equal(models.length,1)
   assert.ok(models[0].includes('campus-'+model))
   await avatar.screenshot({path:path.join(output,`server-avatar-${model}.png`)})
   if(gender==='女'){
    const desktop=page.viewportSize()
    for(const width of [390,320]){
     await page.setViewportSize({width,height:844})
     await canvas.scrollIntoViewIfNeeded()
     assert.ok(await avatar.evaluate(el=>el.scrollWidth<=el.clientWidth && el.getBoundingClientRect().right<=innerWidth))
     await avatar.screenshot({path:path.join(output,`server-avatar-mobile-${width}.png`)})
    }
    await page.setViewportSize(desktop)
   }
  }
  for(const [id,concern] of Object.entries({stretch:'最近无头痛，膝盖疼已经好了。',tired:'最近感到疲惫。',head:'这两天头部不适。',abdomen:'今天腹部不适。',knee:'运动后膝盖不适。',stress:'最近感觉压力很大。'})){
   const response=await page.request.put(api+'profile',{headers,data:{...original,currentConcern:concern}})
   assert.equal(response.status(),200)
   await page.reload()
   await page.waitForFunction(expected=>document.querySelector('.health-profile-3d')?.dataset.renderReady==='true'&&document.querySelector('.health-profile-3d')?.dataset.pose===expected,id)
   assert.equal(await avatar.locator('.h3d-rotate-controls,.h3d-state-head,.h3d-modes').count(),0)
   if(id==='stretch'){
     assert.match(await avatar.locator('.h3d-source').innerText(),/本次评估.*活动与久坐 25 分/)
     assert.equal(await avatar.locator('.priority').count(),1)
     assert.match(await avatar.locator('.priority').getAttribute('aria-label'),/活动与久坐 25分，最低分/)
   }
   if(id==='head'){
     assert.equal(await avatar.locator('.h3d-source').innerText(),'当前个人自述')
     const personal=page.url()
     await page.locator('[data-assessment-id="CHPG_3_S001"]').getByRole('button',{name:'查看详情',exact:true}).click()
     await avatar.locator('.h3d-source').filter({hasText:'预置评估'}).waitFor()
     assert.notEqual(await avatar.getAttribute('data-pose'),'head')
     await page.goBack()
     assert.equal(page.url(),personal)
     await page.locator('.health-profile-3d[data-pose="head"]').waitFor()
   }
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
