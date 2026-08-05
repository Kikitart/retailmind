import axios from 'axios'
import { ElMessage } from 'element-plus'
import { tokenStorage, userStorage } from './storage'

const agentRequest = axios.create({
  baseURL: import.meta.env.VITE_AGENT_API_BASE_URL || '/agent-api',
  timeout: 180000,
  headers: { 'Content-Type': 'application/json' },
})

agentRequest.interceptors.request.use((config) => {
  const token = tokenStorage.get()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

function resolveMessage(error) {
  const detail = error.response?.data?.detail
  if (typeof detail === 'string') return detail
  if (Array.isArray(detail)) {
    return detail.map(item => item?.msg || JSON.stringify(item)).join('；')
  }
  return error.response?.data?.message || error.message || 'Python Agent 请求失败'
}

agentRequest.interceptors.response.use(
  response => response.data,
  (error) => {
    const status = error.response?.status
    const message = resolveMessage(error)
    if (status === 401) {
      tokenStorage.remove()
      userStorage.remove()
      if (!location.pathname.includes('/login')) {
        location.href = `/login?redirect=${encodeURIComponent(location.pathname)}`
      }
    } else if (!error.config?.silent) {
      ElMessage.error(message)
    }
    error.agentMessage = message
    return Promise.reject(error)
  },
)

export default agentRequest
