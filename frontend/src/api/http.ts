import axios from 'axios'
import { useAuthStore } from '../stores/auth'

export const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api/v1',
  timeout: 10000,
})

http.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.accessToken) config.headers.Authorization = `Bearer ${auth.accessToken}`
  return config
})

let refreshing: Promise<boolean> | null = null

http.interceptors.response.use(
  (response) => response,
  async (error) => {
    const auth = useAuthStore()
    const original = error.config
    if (error.response?.status === 401 && !original?._retried && auth.refreshToken) {
      original._retried = true
      refreshing ??= auth.refresh().finally(() => { refreshing = null })
      if (await refreshing) {
        original.headers.Authorization = `Bearer ${auth.accessToken}`
        return http(original)
      }
    }
    return Promise.reject(error)
  },
)

