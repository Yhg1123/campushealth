import assert from 'node:assert/strict'

export async function testAttendance({admin,student,doctor,other,databaseQuery,schema,mark}){
 const before=await student.get(),entry=w=>w.doctorAvailability.find(d=>d.id==='D001')
 assert.equal(before.doctorAttendance,null);assert.equal(entry(before).onDuty,false)
 assert.ok(!before.doctorAvailability.some(d=>d.id==='D002'),'院外医生不显示为校内接诊医生')
 const values={location:'隔离检查：综合楼二层201室',endTime:'23:59',note:'按已确认的预约到场，先到前台报到。',doctorId:'D002',hospitalId:'H002'}
 await student.post('/doctor-attendance/check-in',values,403);await admin.post('/doctor-attendance/check-in',values,403);await other.post('/doctor-attendance/check-in',values,400)
 await doctor.post('/doctor-attendance/check-in',{...values,location:''},400)
 await doctor.post('/doctor-attendance/check-in',{...values,endTime:'25:00'},400)
 await doctor.post('/doctor-attendance/check-in',{...values,endTime:before.serverTime.slice(0,5)},400)
 const checkins=await Promise.allSettled([doctor.post('/doctor-attendance/check-in',values),doctor.post('/doctor-attendance/check-in',values)])
 assert.equal(checkins.filter(x=>x.status==='fulfilled').length,1);assert.match(checkins.find(x=>x.status==='rejected').reason.message,/409/)
 let mine=await doctor.get(),shift=mine.doctorAttendance.current
 assert.equal(shift.doctorId,'D001');assert.equal(shift.hospitalId,'H001');assert.equal(mine.doctorPresence.online,false,'签到不得伪造浏览器在线心跳')
 assert.equal(entry(await student.get()).visit.location,values.location)
 assert.ok(mine.doctorAttendance.history.every(s=>s.doctorId==='D001'));assert.equal((await other.get()).doctorAttendance.history.length,0)
 await other.post('/doctor-attendance/'+shift.id+'/check-out',{version:shift.version},403)
 await databaseQuery(`UPDATE ${schema}.sys_users SET hospital_id='H001' WHERE id='D002'`)
 try{await other.put('/doctor-attendance/'+shift.id,{...values,version:shift.version},403)}finally{await databaseQuery(`UPDATE ${schema}.sys_users SET hospital_id='H002' WHERE id='D002'`)}
 await doctor.put('/doctor-attendance/'+shift.id,{...values,location:'隔离检查：综合楼二层202室',version:shift.version})
 await doctor.post('/doctor-attendance/'+shift.id+'/check-out',{version:shift.version},409)
 shift=(await doctor.get()).doctorAttendance.current
 assert.equal(entry(await student.get()).visit.location,'隔离检查：综合楼二层202室')
 await doctor.post('/doctor-attendance/'+shift.id+'/check-out',{version:shift.version})
 assert.equal(entry(await student.get()).status,'已签退');assert.equal((await doctor.get()).doctorAttendance.current,null)
 await doctor.post('/doctor-attendance/'+shift.id+'/check-out',{version:shift.version+1},409)
 mark('医生签到签退写入MySQL、重复签到并发保护、本人维护权限、时间校验及接诊安排版本冲突')
 await doctor.post('/doctor-attendance/check-in',values);shift=(await doctor.get()).doctorAttendance.current
 assert.equal(entry(await student.get()).visit.id,shift.id,'同秒重新签到应取最新记录')
 await databaseQuery(`UPDATE ${schema}.doctor_attendance SET checked_in_at=DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 2 MINUTE),expected_end_at=DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 1 MINUTE) WHERE id='${shift.id}'`)
 assert.equal(entry(await student.get()).onDuty,false);assert.equal(entry(await student.get()).status,'时段已结束');assert.equal((await doctor.get()).doctorAttendance.current,null)
 await doctor.put('/ai/doctor-presence',{available:true});assert.equal(entry(await student.get()).onDuty,false,'线上在线不得等同到岗')
 await doctor.post('/doctor-attendance/check-in',values)
 assert.equal((await doctor.get()).doctorAttendance.history.find(s=>s.id===shift.id).status,'时段已结束')
 shift=(await doctor.get()).doctorAttendance.current
 await databaseQuery(`UPDATE ${schema}.sys_users SET hospital_id='H002' WHERE id='D001'`)
 try{assert.ok(!(await student.get()).doctorAvailability.some(d=>d.id==='D001'));assert.equal((await doctor.get()).doctorAttendance.current,null)}finally{await databaseQuery(`UPDATE ${schema}.sys_users SET hospital_id='H001' WHERE id='D001'`)}
 await doctor.post('/doctor-attendance/'+shift.id+'/check-out',{version:shift.version})
 await doctor.put('/ai/doctor-presence',{available:false})
 assert.equal((await student.get()).doctorAttendance,null);assert.equal((await admin.get()).doctorAttendance,null)
 assert.equal((await doctor.get()).doctorAttendance.history.length,3)
 mark('签到到期停止对外展示、同秒签到顺序、重签保留历史、科室变更保护及线上状态独立')
}
