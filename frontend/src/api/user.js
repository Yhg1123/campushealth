import request from '@/utils/request'

/* 管理员 */
export const adminPage = (params) => request.get('/admin/page', { params })
export const adminSave = (data) => request.post('/admin', data)
export const adminUpdate = (data) => request.put('/admin', data)
export const adminRemove = (id) => request.delete(`/admin/${id}`)
export const adminResetPwd = (id) => request.put(`/admin/${id}/reset-password`)

/* 学生 */
export const studentPage = (params) => request.get('/student/page', { params })
export const studentSave = (data) => request.post('/student', data)
export const studentUpdate = (data) => request.put('/student', data)
export const studentRemove = (id) => request.delete(`/student/${id}`)
export const studentResetPwd = (id) => request.put(`/student/${id}/reset-password`)
export const getProfile = () => request.get('/student/profile')
export const updateProfile = (data) => request.put('/student/profile', data)
