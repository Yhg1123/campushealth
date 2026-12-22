// 【后端测试】【体检排班】核对科室目录、项目类别、医生归属和未来时段。
import assert from 'node:assert/strict'

export function assertDepartmentCatalog(workspace){
 const departments=workspace.hospitals.filter(h=>h.kind==='campus'&&h.enabled)
 for(const department of departments){
  const slots=workspace.schedules.filter(s=>s.hospitalId===department.id&&s.status==='开放'&&s.date>workspace.serverDate)
  assert.ok(slots.length>=5,department.name+' should have at least five future schedules')
  assert.ok(new Set(slots.map(s=>s.typeId)).size>=5,department.name+' should expose five service choices')
  for(const slot of slots.filter(s=>s.id.startsWith('CAT11_'))){
   const doctor=workspace.users.find(u=>u.id===slot.doctorId),type=workspace.examTypes.find(t=>t.id===slot.typeId)
   assert.ok(doctor?.enabled&&doctor.role==='医生'&&doctor.hospitalId===department.id)
   assert.ok(type?.enabled&&type.description&&type.preparation&&type.serviceFlow)
   assert.ok(slot.checkinLocation&&slot.notes)
   const weekday=new Date(slot.date+'T12:00:00Z').getUTCDay();assert.ok(weekday>0&&weekday<6)
   assert.equal(slot.reserved,0)
   const minutes=t=>Number(t.slice(0,2))*60+Number(t.slice(3,5))
   assert.ok(slot.capacity*type.duration<=minutes(slot.end)-minutes(slot.start))
  }
 }
 assert.equal(departments.length,4)
 // 医生名片汇总与预约页必须来自同一组可见排班，包含相同余号和到场地点。
 const types=new Map(workspace.examTypes.filter(t=>t.enabled).map(t=>[t.id,t.name]))
 for(const doctor of workspace.doctorAvailability){
  const upcoming=workspace.schedules.filter(s=>
   s.hospitalId===doctor.hospitalId&&s.doctorId===doctor.id&&s.status==='开放'&&types.has(s.typeId)&&
   (s.date>workspace.serverDate||(s.date===workspace.serverDate&&s.end>workspace.serverTime))
  ).slice(0,3)
  assert.deepEqual(doctor.schedules,upcoming.map(s=>({
   id:s.id,date:s.date,start:s.start,end:s.end,location:s.checkinLocation,
   typeName:types.get(s.typeId),remaining:s.capacity-s.reserved
  })))
 }
 return workspace.schedules.filter(s=>s.id.startsWith('CAT11_')).map(s=>s.id).sort()
}
