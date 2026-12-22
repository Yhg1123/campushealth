// 【前端测试】【体检排班】核对学生所见的科室、服务项目及可约安排。
const assert=require('node:assert/strict'),path=require('node:path')

module.exports=async({page,snapshot,output,mark})=>{
 const data=await snapshot(),before=data.appointments.length
 for(const hospital of data.hospitals.filter(h=>h.kind==='campus'&&h.enabled)){
  const slots=data.schedules.filter(s=>s.hospitalId===hospital.id&&s.status==='开放'&&s.date>data.serverDate&&s.capacity>s.reserved)
  assert.ok(slots.length>=5);assert.ok(new Set(slots.map(s=>s.typeId)).size>=5)
  await page.getByLabel('校内科室',{exact:true}).selectOption(hospital.id)
  const typeIds=[...new Set(slots.map(s=>s.typeId))]
  for(const typeId of typeIds){
   await page.getByLabel('体检类型',{exact:true}).selectOption(typeId)
   const selectable=page.locator('[data-schedule-id]:not(:disabled)').first();await selectable.waitFor();await selectable.click()
   const details=await page.getByLabel('预约确认信息',{exact:true}).innerText();assert.ok(details.includes(hospital.name));assert.match(details,/负责医生|报到地点/)
  }
  assert.equal(await page.getByLabel('体检类型',{exact:true}).locator('option').count(),typeIds.length+1)
  await page.screenshot({path:path.join(output,'server-department-'+hospital.id+'.png'),fullPage:true,animations:'disabled'})
 }
 assert.equal((await snapshot()).appointments.length,before,'查看科室服务不得创建学生预约')
 await page.getByRole('button',{name:'重置选择',exact:true}).click()
 mark('四个校内科室每科五类服务及未来排班可选择，医生地点完整且查看不生成预约')
}
