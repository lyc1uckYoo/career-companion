import type { PrincipalType } from '../../types/auth'

const principalHomes: Record<PrincipalType, string> = {
  USER: '/app/dashboard',
  ENTERPRISE: '/enterprise/dashboard',
  ADMIN: '/admin/dashboard',
}

const principalPrefixes: Record<PrincipalType, string> = {
  USER: '/app',
  ENTERPRISE: '/enterprise',
  ADMIN: '/admin',
}

const publicRedirectPrefixes = ['/jobs', '/companies']

export function homeForPrincipal(principalType: PrincipalType): string {
  return principalHomes[principalType]
}

export function safeRedirectForPrincipal(
  redirect: unknown,
  principalType: PrincipalType,
): string {
  if (typeof redirect !== 'string') {
    return homeForPrincipal(principalType)
  }
  if (
    publicRedirectPrefixes.some(
      (prefix) => redirect === prefix || redirect.startsWith(`${prefix}/`),
    )
  ) {
    return redirect
  }
  const prefix = principalPrefixes[principalType]
  if (redirect === prefix || redirect.startsWith(`${prefix}/`)) {
    return redirect
  }
  return homeForPrincipal(principalType)
}
