export type PrincipalType = 'USER' | 'ENTERPRISE' | 'ADMIN'

export interface AuthenticatedPrincipal {
  principalId: number
  principalType: PrincipalType
  username: string
  roles: string[]
}
export interface LoginRequest {
  principalType: PrincipalType
  username: string
  password: string
}

export interface LoginResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresInSeconds: number
  principal: AuthenticatedPrincipal
}

export interface PermissionResponse {
  permissions: string[]
}

export interface AuthSession {
  accessToken: string
  principal: AuthenticatedPrincipal
  permissions: string[]
}
