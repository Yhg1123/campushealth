import request from '@/utils/request'

/* 轮播图 */
export const bannerList = () => request.get('/banner/list')
export const bannerPage = (params) => request.get('/banner/page', { params })
export const bannerSave = (data) => request.post('/banner', data)
export const bannerUpdate = (data) => request.put('/banner', data)
export const bannerRemove = (id) => request.delete(`/banner/${id}`)

/* 医院 */
export const hospitalList = () => request.get('/hospital/list')
export const hospitalPage = (params) => request.get('/hospital/page', { params })
export const hospitalSave = (data) => request.post('/hospital', data)
export const hospitalUpdate = (data) => request.put('/hospital', data)
export const hospitalRemove = (id) => request.delete(`/hospital/${id}`)

/* 体检类型 */
export const checkupTypeList = () => request.get('/checkup-type/list')
export const checkupTypePage = (params) => request.get('/checkup-type/page', { params })
export const checkupTypeSave = (data) => request.post('/checkup-type', data)
export const checkupTypeUpdate = (data) => request.put('/checkup-type', data)
export const checkupTypeRemove = (id) => request.delete(`/checkup-type/${id}`)

/* 医生 */
export const doctorList = () => request.get('/doctor/list')
export const doctorPage = (params) => request.get('/doctor/page', { params })
export const doctorSave = (data) => request.post('/doctor', data)
export const doctorUpdate = (data) => request.put('/doctor', data)
export const doctorRemove = (id) => request.delete(`/doctor/${id}`)
export const doctorResetPwd = (id) => request.put(`/doctor/${id}/reset-password`)
