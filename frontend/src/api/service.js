import request from '@/utils/request'

/* 体检预约 */
export const appointmentPage = (params) => request.get('/appointment/page', { params })
export const appointmentCreate = (data) => request.post('/appointment', data)
export const appointmentCancel = (id) => request.put(`/appointment/${id}/cancel`)
export const appointmentAudit = (data) => request.put('/appointment/audit', data)
export const appointmentRemove = (id) => request.delete(`/appointment/${id}`)

/* 健康问诊 */
export const consultationPage = (params) => request.get('/consultation/page', { params })
export const consultationCreate = (data) => request.post('/consultation', data)
export const consultationDetail = (id) => request.get(`/consultation/${id}`)
export const consultationAccept = (id) => request.put(`/consultation/${id}/accept`)
export const consultationReply = (data) => request.post('/consultation/reply', data)
export const consultationFinish = (id, diagnosis) =>
  request.put(`/consultation/${id}/finish`, null, { params: { diagnosis } })
export const consultationRemove = (id) => request.delete(`/consultation/${id}`)
