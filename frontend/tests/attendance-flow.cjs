const assert=require('node:assert/strict'),path=require('node:path')

module.exports=async({pages,base,snapshot,output,mark})=>{
 const doctor=pages.doctor,student=pages.student
 await doctor.goto(base+'#/doctor/attendance');await doctor.locator('.attendance-panel').waitFor()
 await doctor.getByRole('button',{name:'签到并开始接诊',exact:true}).click()
 let form=doctor.getByRole('dialog');await form.getByLabel('接诊地点',{exact:false}).fill('综合服务楼二层201诊室');await form.getByLabel('预计接诊结束时间',{exact:false}).fill('23:59');await form.getByLabel('接诊说明',{exact:true}).fill('请先在前台核验预约，再按安排进入诊室。');await form.getByRole('button',{name:'确认签到',exact:true}).click();await form.waitFor({state:'hidden'})
 assert.equal((await snapshot(doctor)).doctorAttendance.current.location,'综合服务楼二层201诊室')
 await doctor.screenshot({path:path.join(output,'server-doctor-attendance.png'),fullPage:true})
 await student.goto(base+'#/student/doctors');await student.locator('[data-doctor-visit="D001"]').waitFor()
 const card=student.locator('[data-doctor-visit="D001"]');await card.getByText('综合服务楼二层201诊室',{exact:true}).waitFor();assert.match(await card.innerText(),/在岗接诊.*23:59/s)
 await student.getByRole('checkbox',{name:'只看在岗医生',exact:true}).check();assert.equal(await student.locator('[data-doctor-visit]').count(),1)
 const directory=await snapshot(student),published=directory.doctorAvailability.find(d=>d.id==='D001').schedules,slot=published.filter(s=>s.remaining>0).at(-1)
 assert.ok(slot);await card.locator('.doctor-visit-schedules>button').nth(published.findIndex(s=>s.id===slot.id)).click();await student.getByLabel('当前医生排班筛选',{exact:true}).waitFor()
 await student.waitForFunction(id=>document.querySelector(`[data-schedule-id="${id}"]`)?.getAttribute('aria-pressed')==='true',slot.id)
 assert.equal(await student.getByLabel('体检日期',{exact:true}).inputValue(),slot.date)
 const ids=await student.locator('[data-schedule-id]').evaluateAll(items=>items.map(el=>el.dataset.scheduleId));assert.ok(ids.every(id=>directory.schedules.find(s=>s.id===id)?.doctorId==='D001'))
 const appointmentsBefore=directory.appointments.length
 await student.getByRole('button',{name:'查看全部医生',exact:true}).click();assert.equal(await student.getByLabel('当前医生排班筛选',{exact:true}).count(),0)
 await doctor.getByRole('button',{name:'更新安排',exact:true}).click();form=doctor.getByRole('dialog');await form.getByLabel('接诊地点',{exact:false}).fill('综合服务楼二层202诊室');await form.getByRole('button',{name:'保存接诊安排',exact:true}).click();await form.waitFor({state:'hidden'})
 await student.goto(base+'#/student/doctors');await student.getByRole('button',{name:'刷新安排',exact:true}).click();await card.getByText('综合服务楼二层202诊室',{exact:true}).waitFor()
 await student.screenshot({path:path.join(output,'server-student-doctors.png'),fullPage:true})
 for(const [page,file]of [[doctor,'server-doctor-attendance-mobile.png'],[student,'server-student-doctors-mobile.png']]){await page.setViewportSize({width:390,height:844});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await page.screenshot({path:path.join(output,file),fullPage:true});await page.setViewportSize({width:1440,height:1024})}
 await doctor.getByRole('button',{name:'签退',exact:true}).click();await doctor.getByRole('dialog').getByRole('button',{name:'确认签退',exact:true}).click();await doctor.getByRole('dialog').waitFor({state:'hidden'});assert.equal((await snapshot(doctor)).doctorAttendance.current,null)
 await student.getByRole('button',{name:'刷新安排',exact:true}).click();await card.locator('.duty-badge').getByText('已签退',{exact:true}).waitFor()
 await student.getByRole('checkbox',{name:'只看在岗医生',exact:true}).check();await student.getByRole('heading',{name:'暂无符合条件的医生',exact:true}).waitFor();await student.getByRole('button',{name:'重置筛选',exact:true}).click()
 const after=await snapshot(student);assert.equal(after.appointments.length,appointmentsBefore);assert.equal(after.doctorAttendance,null)
 await doctor.reload();await doctor.locator('.attendance-history-list>article').first().waitFor();assert.match(await doctor.locator('.attendance-history-list').innerText(),/已签退/)
 mark('医生签到、更新接诊安排、签退与历史持久化，学生在岗筛选及按医生与具体时段跳转预约，手机布局')
}
