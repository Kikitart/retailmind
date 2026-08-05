export const formatDateTime = (value) => value ? String(value).replace('T', ' ').slice(0, 19) : '-'
export const formatDate = (value) => value ? String(value).slice(0, 10) : '-'
export const formatMoney = (value) => Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
export const formatNumber = (value) => Number(value || 0).toLocaleString('zh-CN')
export const formatPercent = (value) => value === null || value === undefined ? '-' : `${Number(value).toFixed(2)}%`
export const safeJson = (value) => {
  if (!value) return '-'
  try { return JSON.stringify(typeof value === 'string' ? JSON.parse(value) : value, null, 2) } catch { return String(value) }
}
export const getPage = (data) => {
  if (data && typeof data === 'object' && Array.isArray(data.records)) return data
  if (data?.page && typeof data.page === 'object' && Array.isArray(data.page.records)) return data.page
  return { records: [], total: 0, page: 1, size: 20, totalPages: 0 }
}
export const getRecords = (data) => Array.isArray(data) ? data : (getPage(data).records || [])
export const uniqueKey = (prefix = 'WEB') => `${prefix}-${Date.now()}-${Math.random().toString(16).slice(2, 8)}`
