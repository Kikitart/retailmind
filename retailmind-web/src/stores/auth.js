import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi } from '@/api'
import { tokenStorage, userStorage } from '@/utils/storage'
export const useAuthStore = defineStore('auth', () => {
  const token = ref(tokenStorage.get())
  const user = ref(userStorage.get())
  const isLoggedIn = computed(() => Boolean(token.value))
  const isOperator = computed(() => user.value?.roleCode === 'OPERATOR')
  const isPurchaser = computed(() => user.value?.roleCode === 'PURCHASER')
  async function login(form) { const data = await authApi.login(form); token.value = data.accessToken; user.value = data.user; tokenStorage.set(data.accessToken); userStorage.set(data.user); return data }
  async function fetchMe() { user.value = await authApi.me(); userStorage.set(user.value); return user.value }
  async function logout() { try { if (token.value) await authApi.logout() } finally { clear() } }
  function clear() { token.value = null; user.value = null; tokenStorage.remove(); userStorage.remove() }
  return { token, user, isLoggedIn, isOperator, isPurchaser, login, fetchMe, logout, clear }
})
