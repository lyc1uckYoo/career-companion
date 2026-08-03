import type { AuthSession } from '../types/auth'

const SESSION_KEY = 'career-companion.auth-session'

export function readSession(): AuthSession | null {
  const raw = window.sessionStorage.getItem(SESSION_KEY)
  if (!raw) {
    return null
  }

  try {
    const candidate = JSON.parse(raw) as Partial<AuthSession>
    if (
      typeof candidate.accessToken !== 'string' ||
      typeof candidate.principal?.principalId !== 'number' ||
      !Array.isArray(candidate.permissions)
    ) {
      clearSession()
      return null
    }
    return candidate as AuthSession
  } catch {
    clearSession()
    return null
  }
}
export function writeSession(session: AuthSession): void {
  window.sessionStorage.setItem(SESSION_KEY, JSON.stringify(session))
}

export function clearSession(): void {
  window.sessionStorage.removeItem(SESSION_KEY)
}

export function readAccessToken(): string | null {
  return readSession()?.accessToken ?? null
}
