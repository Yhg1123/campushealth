const assert=require('node:assert/strict'),path=require('node:path')

module.exports=async({page,snapshot,output,mark})=>{
 const data=await snapshot(),before=data.appointments.length
 const sample=data.schedules.find(s=>s.doctorId&&s.status==='开放'&&s.date>data.serverDate&&s.capacity>s.reserved&&s.checkinLocation)
 const project=data.examTypes.find(t=>t.id===sample.typeId)
 const doctor=data.users.find(u=>u.id===sample.doctorId)
 await page.getByLabel('体检日期',{exact:true}).fill(sample.date)
 const period=sample.start<'12:00'?'morning':sample.start<'18:00'?'afternoon':'evening'
 await page.getByLabel('预约时段',{exact:true}).selectOption(period)
 await page.getByLabel('体检类型',{exact:true}).selectOption(project.id)
 const detail=await page.getByLabel('体检项目详情').innerText()
 assert.ok(detail.includes(project.name)&&detail.includes(project.duration+' 分钟'))
 const response=page.waitForResponse(r=>{
  const url=new URL(r.url()),q=url.searchParams
  return url.pathname==='/api/appointments/schedules'&&q.get('date')===sample.date&&q.get('doctorId')===doctor.id&&q.get('typeId')===project.id&&q.get('period')===period
 })
 await page.getByLabel('接诊医生',{exact:true}).selectOption(doctor.id)
 assert.equal((await response).status(),200)
 await page.getByRole('button',{name:'时段卡片',exact:true}).click()
 const card=await page.locator('[data-schedule-id="'+sample.id+'"]').innerText()
 for(const value of [doctor.name,sample.checkinLocation,'余 '+(sample.capacity-sample.reserved)+' 个名额'])assert.ok(card.includes(value),value)
 await page.getByRole('button',{name:'时段总览',exact:true}).click()
 await page.getByRole('button',{name:'重置选择',exact:true}).click()
 mark('体检项目详情、日期与接诊医生组合筛选、时段地点及余量')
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
