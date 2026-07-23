import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import axios from 'axios'
import type { ApiResponse, AuthTokens, CurrentUser } from '../types/auth'

const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api/v1'
const REFRESH_KEY = 'campus-workflow-refresh-token'

export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref<string | null>(null)
  const refreshToken = ref<string | null>(sessionStorage.getItem(REFRESH_KEY))
  const user = ref<CurrentUser | null>(null)
  const authenticated = computed(() => Boolean(accessToken.value && user.value))

  function applyTokens(tokens: AuthTokens) {
    accessToken.value = tokens.accessToken
    user.value = tokens.user
    if (tokens.refreshToken) {
      refreshToken.value = tokens.refreshToken
      sessionStorage.setItem(REFRESH_KEY, tokens.refreshToken)
    }
  }

  async function login(username: string, password: string) {
    const response = await axios.post<ApiResponse<AuthTokens>>(`${API_BASE}/auth/login`, { username, password })
    applyTokens(response.data.data)
  }

  async function refresh(): Promise<boolean> {
    if (!refreshToken.value) return false
    try {
      const response = await axios.post<ApiResponse<AuthTokens>>(`${API_BASE}/auth/refresh`, {
        refreshToken: refreshToken.value,
      })
      applyTokens(response.data.data)
      return true
    } catch {
      clear()
      return false
    }
  }

  async function logout() {
    if (refreshToken.value) {
      await axios.post(`${API_BASE}/auth/logout`, { refreshToken: refreshToken.value }, {
        headers: accessToken.value ? { Authorization: `Bearer ${accessToken.value}` } : {},
      }).catch(() => undefined)
    }
    clear()
  }

  function hasPermission(permission: string) {
    return user.value?.permissions.includes(permission) ?? false
  }

  function clear() {
    accessToken.value = null
    refreshToken.value = null
    user.value = null
    sessionStorage.removeItem(REFRESH_KEY)
  }

  return { accessToken, refreshToken, user, authenticated, login, refresh, logout, hasPermission, clear }
})

