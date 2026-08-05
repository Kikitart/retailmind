import { defineStore } from 'pinia'
import { ref } from 'vue'
import { notificationApi } from '@/api'
export const useAppStore = defineStore('app', () => {
  const collapsed = ref(false)
  const unreadCount = ref(0)
  async function refreshUnread() { try { unreadCount.value = (await notificationApi.unread()).unreadCount || 0 } catch {} }
  return { collapsed, unreadCount, refreshUnread }
})
