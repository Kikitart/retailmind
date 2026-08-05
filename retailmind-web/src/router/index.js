import { createRouter, createWebHistory } from 'vue-router'
import { tokenStorage } from '@/utils/storage'

const routes = [
  { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { public: true, title: '登录' } },
  { path: '/', component: () => import('@/layouts/MainLayout.vue'), redirect: '/dashboard', children: [
    { path: 'dashboard', component: () => import('@/views/DashboardView.vue'), meta: { title: '经营驾驶舱', icon: 'DataAnalysis' } },
    { path: 'inventory-risks', component: () => import('@/views/InventoryRiskView.vue'), meta: { title: '库存风险中心', icon: 'Warning' } },
    { path: 'forecasts', component: () => import('@/views/ForecastView.vue'), meta: { title: '需求预测中心', icon: 'TrendCharts' } },
    { path: 'decision-schemes', component: () => import('@/views/DecisionSchemeView.vue'), meta: { title: '智能决策工作台', icon: 'MagicStick' } },
    { path: 'replenishment-plans', component: () => import('@/views/ReplenishmentPlanView.vue'), meta: { title: '补货计划与审批', icon: 'DocumentChecked' } },
    { path: 'transfer-orders', component: () => import('@/views/TransferOrderView.vue'), meta: { title: '门店调拨', icon: 'Switch' } },
    { path: 'purchase-orders', component: () => import('@/views/PurchaseOrderView.vue'), meta: { title: '采购与入库', icon: 'Van' } },
    { path: 'inventory-review', component: () => import('@/views/InventoryReviewView.vue'), meta: { title: '库存流水与复盘', icon: 'Memo' } },
    { path: 'notifications', component: () => import('@/views/NotificationView.vue'), meta: { title: '消息中心', icon: 'Bell' } },
    { path: 'agent', component: () => import('@/views/AgentWorkbenchView.vue'), meta: { title: 'AI 决策助手', icon: 'ChatDotRound' } },
    { path: 'basic-data', component: () => import('@/views/BasicDataView.vue'), meta: { title: '基础数据', icon: 'Collection' } },
    { path: 'scheduled-jobs', component: () => import('@/views/ScheduledJobsView.vue'), meta: { title: '定时任务', icon: 'Timer', roles: ['PURCHASER'] } },
  ]},
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' },
]
const router = createRouter({ history: createWebHistory(), routes })
router.beforeEach((to) => {
  const token = tokenStorage.get()
  if (!to.meta.public && !token) return { path: '/login', query: { redirect: to.fullPath } }
  if (to.path === '/login' && token) return '/dashboard'
  document.title = `${to.meta.title || 'RetailMind'} · RetailMind`
})
export default router
