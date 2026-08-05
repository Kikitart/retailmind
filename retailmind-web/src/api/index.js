import request from '@/utils/request'

const fetchAllPages = async (path, params = {}) => {
  const size = 100
  const records = []
  let page = 1

  for (let guard = 0; guard < 100; guard += 1) {
    const data = await request.get(path, { params: { ...params, page, size } })
    const pageData = Array.isArray(data?.records)
      ? data
      : (data?.page && typeof data.page === 'object' ? data.page : {})
    const batch = Array.isArray(pageData.records)
      ? pageData.records
      : (Array.isArray(data) ? data : [])

    records.push(...batch)
    const total = Number(pageData.total ?? records.length)
    if (batch.length === 0 || batch.length < size || records.length >= total) break
    page += 1
  }

  return records
}

export const authApi = {
  login: (data) => request.post('/auth/login', data), me: () => request.get('/auth/me'), logout: () => request.post('/auth/logout'),
}
export const basicApi = {
  stores: () => request.get('/stores'), categories: () => request.get('/product-categories'),
  products: (params) => request.get('/products', { params }),
  allProducts: (params) => fetchAllPages('/products', params),
  productSalesTrend: (id, params) => request.get(`/products/${id}/sales-trend`, { params }),
}
export const dashboardApi = { overview: (params) => request.get('/dashboard/overview', { params }) }
export const riskApi = { list: (params) => request.get('/inventory-risks', { params }), detail: (storeId, productId, params) => request.get(`/inventory-risks/${storeId}/${productId}`, { params }) }
export const forecastApi = {
  preview: (storeId, productId, params) => request.get(`/demand-forecasts/${storeId}/${productId}`, { params }),
  compare: (storeId, productId, params) => request.get(`/demand-forecasts/${storeId}/${productId}/comparison`, { params }),
  calculate: (data) => request.post('/demand-forecasts/calculate', data), evaluate: (id) => request.post(`/demand-forecasts/${id}/evaluate`),
  salesStatistics: (storeId, productId) => request.get(`/sales/statistics/${storeId}/${productId}`),
}
export const decisionApi = {
  list: (params) => request.get('/decision-schemes', { params }), detail: (id) => request.get(`/decision-schemes/${id}`), generate: (data) => request.post('/decision-schemes/generate', data),
  updateItem: (id, itemId, data) => request.put(`/decision-schemes/${id}/items/${itemId}`, data), deleteItem: (id, itemId) => request.delete(`/decision-schemes/${id}/items/${itemId}`),
  recalculate: (id) => request.post(`/decision-schemes/${id}/recalculate`), remove: (id) => request.delete(`/decision-schemes/${id}`),
  convertPurchase: (id) => request.post(`/decision-schemes/${id}/convert-to-replenishment-draft`), convertExecution: (id) => request.post(`/decision-schemes/${id}/convert-to-execution-drafts`),
}
export const replenishmentApi = {
  list: (params) => request.get('/replenishment-plans', { params }),
  detail: (id) => request.get(`/replenishment-plans/${id}`),
  detailByNo: (planNo) => request.get(`/replenishment-plans/by-no/${encodeURIComponent(planNo)}`),
  create: (data) => request.post('/replenishment-plans', data),
  update: (id, data) => request.put(`/replenishment-plans/${id}`, data), remove: (id) => request.delete(`/replenishment-plans/${id}`), submit: (id) => request.post(`/replenishment-plans/${id}/submit`),
  approve: (id, data) => request.post(`/replenishment-plans/${id}/approve`, data), reject: (id, data) => request.post(`/replenishment-plans/${id}/reject`, data),
}
export const transferApi = {
  suggestions: (params) => request.get('/transfer-suggestions', { params }), list: (params) => request.get('/transfer-orders', { params }), detail: (id) => request.get(`/transfer-orders/${id}`), create: (data) => request.post('/transfer-orders', data),
  submit: (id) => request.post(`/transfer-orders/${id}/submit`), approve: (id, data) => request.post(`/transfer-orders/${id}/approve`, data), reject: (id, data) => request.post(`/transfer-orders/${id}/reject`, data),
  ship: (id, data) => request.post(`/transfer-orders/${id}/ship`, data), receive: (id, data) => request.post(`/transfer-orders/${id}/receive`, data), cancel: (id, data) => request.post(`/transfer-orders/${id}/cancel`, data),
}
export const purchaseApi = {
  list: (params) => request.get('/purchase-orders', { params }), detail: (id) => request.get(`/purchase-orders/${id}`), fromPlan: (planId) => request.post(`/purchase-orders/from-replenishment-plan/${planId}`),
  confirm: (id, data) => request.post(`/purchase-orders/${id}/confirm`, data), ship: (id, data) => request.post(`/purchase-orders/${id}/ship`, data), receive: (id, data) => request.post(`/purchase-orders/${id}/receive`, data), cancel: (id, data) => request.post(`/purchase-orders/${id}/cancel`, data),
}
export const transactionApi = { list: (params) => request.get('/inventory-transactions', { params }), detail: (id) => request.get(`/inventory-transactions/${id}`), adjust: (data) => request.post('/inventory-transactions/manual-adjustments', data) }
export const reviewApi = { forecasts: (params) => request.get('/effect-reviews/forecasts', { params }), replenishments: (params) => request.get('/effect-reviews/replenishments', { params }), replenishDetail: (id) => request.get(`/effect-reviews/replenishments/${id}`), refresh: (id) => request.post(`/effect-reviews/replenishments/${id}/refresh`), decisions: (params) => request.get('/effect-reviews/decisions', { params }) }
export const notificationApi = { list: (params) => request.get('/notifications', { params }), unread: () => request.get('/notifications/unread-count'), read: (id) => request.post(`/notifications/${id}/read`), readAll: () => request.post('/notifications/read-all') }
export const jobApi = {
  list: (params) => request.get('/scheduled-jobs', { params }),
  run: (name, businessDate) => request.post(
    `/scheduled-jobs/${name}/run`,
    null,
    { params: { businessDate }, timeout: 15 * 60 * 1000 },
  ),
}
export const agentApi = {
  definitions: () => request.get('/agent-tools/definitions'), tasks: (params) => request.get('/agent-tasks', { params }), task: (id) => request.get(`/agent-tasks/${id}`), createTask: (data) => request.post('/agent-tasks', data), cancelTask: (id, data) => request.post(`/agent-tasks/${id}/cancel`, data),
  risk: (data) => request.post('/agent-tools/query-inventory-risk', data), inventory: (data) => request.post('/agent-tools/query-store-inventory', data), sales: (data) => request.post('/agent-tools/query-product-sales', data), supplier: (data) => request.post('/agent-tools/query-supplier-rule', data), calculate: (data) => request.post('/agent-tools/calculate-replenishment', data), plan: (data) => request.post('/agent-tools/get-replenishment-detail', data),
  prepare: (data) => request.post('/agent-tools/create-replenishment-draft/prepare', data), confirm: (id) => request.post(`/agent-tools/create-replenishment-draft/confirm/${id}`), reject: (id, data) => request.post(`/agent-tools/create-replenishment-draft/reject/${id}`, data),
}
