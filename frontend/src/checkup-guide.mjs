export function checkupGuide(state, schedule, appointment) {
  if (appointment?.guide) return appointment.guide
  const hospital=state.hospitals.find(h=>h.id===schedule?.hospitalId)||{}
  const type=state.examTypes.find(t=>t.id===schedule?.typeId)||{}
  const doctor=state.users.find(u=>u.id===schedule?.doctorId)||{}
  return {team:schedule?.team,hospitalName:hospital.name,address:hospital.address,phone:hospital.phone,hours:hospital.hours,
    typeName:type.name,description:type.description,duration:type.duration,preparation:type.preparation,
    serviceFlow:type.serviceFlow,doctorId:schedule?.doctorId,doctorName:doctor.name,doctorDepartment:doctor.department,
    checkinLocation:schedule?.checkinLocation,notes:schedule?.notes,date:schedule?.date,start:schedule?.start,end:schedule?.end}
}
