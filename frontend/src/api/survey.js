import request from '@/utils/request'

/* 问卷调查 */
export const questionnairePage = (params) => request.get('/questionnaire/page', { params })
export const publishedQuestionnaires = () => request.get('/questionnaire/published')
export const questionnaireDetail = (id) => request.get(`/questionnaire/${id}`)
export const questionnaireSave = (data) => request.post('/questionnaire', data)
export const questionnaireStatus = (id, status) =>
  request.put(`/questionnaire/${id}/status`, null, { params: { status } })
export const questionnaireRemove = (id) => request.delete(`/questionnaire/${id}`)

/* 问卷回答 */
export const surveySubmit = (data) => request.post('/survey-answer/submit', data)
export const mySurveyAnswers = () => request.get('/survey-answer/mine')
export const surveyAnswerPage = (params) => request.get('/survey-answer/page', { params })
export const surveyAnswerAudit = (data) => request.put('/survey-answer/audit', data)

/* 统计 */
/* refresh=true 时服务端会先清空 Redis 缓存再重新聚合，用于"刷新数据"按钮 */
export const dashboard = (refresh = false) => request.get('/stats/dashboard', { params: { refresh } })
export const studentDashboard = () => request.get('/stats/student')
export const loginLogs = (limit = 20) => request.get('/stats/login-logs', { params: { limit } })
