import { httpClient, requestConfig } from '../../services/httpClient'
import type {
  AuthenticatedPrincipal,
  LoginRequest,
  LoginResponse,
  PermissionResponse,
} from '../../types/auth'

export async function login(
  payload: LoginRequest,
  signal?: AbortSignal,
): Promise<LoginResponse> {
  const response = await httpClient.post<LoginResponse>('/auth/login', payload, requestConfig(signal))
  return response.data
}
export async function getCurrentPrincipal(signal?: AbortSignal): Promise<AuthenticatedPrincipal> {
  const response = await httpClient.get<AuthenticatedPrincipal>('/auth/me', requestConfig(signal))
  return response.data
}

export async function getPermissions(signal?: AbortSignal): Promise<string[]> {
  const response = await httpClient.get<PermissionResponse>(
    '/auth/permissions',
    requestConfig(signal),
  )
  return response.data.permissions
}
