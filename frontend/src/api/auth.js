import request from '@/utils/request'

export const login = (data) => request.post('/auth/login', data)
export const getCurrentUser = () => request.get('/auth/current')
export const changePassword = (data) => request.post('/auth/password', data)
export const logout = () => request.post('/auth/logout')
export const uploadFile = (file) => {
  const form = new FormData()
  form.append('file', file)
  return request.post('/file/upload', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
