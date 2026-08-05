const TOKEN_KEY = 'retailmind_access_token'
const USER_KEY = 'retailmind_user'
export const tokenStorage = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (v) => localStorage.setItem(TOKEN_KEY, v),
  remove: () => localStorage.removeItem(TOKEN_KEY),
}
export const userStorage = {
  get: () => { try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null') } catch { return null } },
  set: (v) => localStorage.setItem(USER_KEY, JSON.stringify(v)),
  remove: () => localStorage.removeItem(USER_KEY),
}
