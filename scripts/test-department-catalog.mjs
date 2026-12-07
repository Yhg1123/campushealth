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
 return workspace.schedules.filter(s=>s.id.startsWith('CAT11_')).map(s=>s.id).sort()
}
