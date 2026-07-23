export interface CurrentUser {
  id: number
  username: string
  displayName: string
  roles: string[]
  permissions: string[]
}

export interface AuthTokens {
  accessToken: string
  refreshToken: string | null
  tokenType: string
  expiresInSeconds: number
  user: CurrentUser
}

export interface ApiResponse<T> {
  code: string
  message: string
  data: T
  timestamp: string
}

