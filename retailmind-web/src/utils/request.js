import axios from 'axios'
import { ElMessage } from 'element-plus'
import { tokenStorage, userStorage } from './storage'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 30000,
  headers: { 'Content-Type': 'application/json' },
})
request.interceptors.request.use((config) => {
  const token = tokenStorage.get()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})
request.interceptors.response.use((response) => {
  const body = response.data
  if (body && typeof body.code === 'number') {
    if (body.code !== 0) return Promise.reject(new Error(body.message || '请求失败'))
    return body.data
  }
  return body
}, (error) => {
  const status = error.response?.status
  const message = error.response?.data?.message || error.message || '网络请求失败'
  if (status === 401) {
    tokenStorage.remove(); userStorage.remove()
    if (!location.pathname.includes('/login')) location.href = `/login?redirect=${encodeURIComponent(location.pathname)}`
  } else if (!error.config?.silent) {
    ElMessage.error(message)
  }
  return Promise.reject(error)
})
export default request
