// 【前端】【体检预约】按当前日期、科室和可约条件整理预约日历与时段列表。
// Each cell contains real schedules. Do not merge quotas from different doctors
// or reporting locations, or invent times between the configured intervals.
export function buildBookingBoard(slots) {
  const timeKey=slot=>`${slot.start.slice(0,5)}–${slot.end.slice(0,5)}`
  const times=[...new Set(slots.map(timeKey))].sort()
  const resources=new Map()
  for(const slot of slots){
    const key=JSON.stringify([slot.hospitalId,slot.typeId,slot.doctorId||'',slot.team?.name||'',slot.checkinLocation||''])
    if(!resources.has(key))resources.set(key,{key,hospitalId:slot.hospitalId,typeId:slot.typeId,doctorId:slot.doctorId,teamName:slot.team?.name,location:slot.checkinLocation,cells:new Map()})
    const row=resources.get(key),time=timeKey(slot)
    if(!row.cells.has(time))row.cells.set(time,[])
    row.cells.get(time).push(slot)
  }
  return {times,rows:[...resources.values()].map(row=>({...row,cells:times.map(time=>row.cells.get(time)||[])}))}
}
