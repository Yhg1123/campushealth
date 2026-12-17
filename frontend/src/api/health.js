import request from '@/utils/request'

/* 健康档案 */
export const recordPage = (params) => request.get('/health-record/page', { params })
export const myRecords = () => request.get('/health-record/mine')
export const recordDetail = (id) => request.get(`/health-record/${id}`)
export const recordSave = (data) => request.post('/health-record', data)
export const recordUpdate = (data) => request.put('/health-record', data)
export const recordRemove = (id) => request.delete(`/health-record/${id}`)
export const recordRegenerate = (id) => request.post(`/health-record/${id}/rating`)

/* 健康评级 */
export const ratingPage = (params) => request.get('/health-rating/page', { params })
export const myRatings = (params) => request.get('/health-rating/mine', { params })
export const latestRating = () => request.get('/health-rating/latest')

/* 病情预测 */
export const analyzeSymptoms = (symptoms) =>
  request.post('/prediction/analyze', null, { params: { symptoms } })
export const predict = (symptoms) => request.post('/prediction', null, { params: { symptoms } })
export const predictionPage = (params) => request.get('/prediction/page', { params })
export const highRiskPredictions = () => request.get('/prediction/high-risk')
export const predictionRemove = (id) => request.delete(`/prediction/${id}`)
