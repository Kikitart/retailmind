const typeMap = {
  APPROVED: 'success', RECEIVED: 'success', COMPLETED: 'success', SUCCEEDED: 'success', EXECUTED: 'success', SENT: 'success',
  PENDING: 'warning', WAITING_CONFIRMATION: 'warning', CONFIRMED: 'warning', SHIPPED: 'warning', PARTIALLY_RECEIVED: 'warning', IN_TRANSIT: 'warning', RUNNING: 'warning',
  REJECTED: 'danger', FAILED: 'danger', CANCELLED: 'info', DEAD: 'danger', STOCKOUT: 'danger', LOW_STOCK: 'warning', OVERSTOCK: 'info',
  DRAFT: 'info', CREATED: 'info', NORMAL: 'success', NO_SALES: 'info', HIGH: 'danger', MEDIUM: 'warning', LOW: 'success',
}
export const statusType = (value) => typeMap[value] || ''
