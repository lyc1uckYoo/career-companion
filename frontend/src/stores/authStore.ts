import { computed, reactive, readonly } from 'vue'
import { getCurrentPrincipal, getPermissions, login as requestLogin } from '../modules/auth/authApi'
import { clearSession, readSession, writeSession } from '../services/sessionStorage'
import type { AuthSession, LoginRequest } from '../types/auth'

type AuthStatus = 'unknown' | 'loading' | 'authenticated' | 'anonymous'

const state = reactive<{
  status: AuthStatus
  session: AuthSession | null
}>({
  status: 'unknown',
  session: readSession(),
})

let initializePromise: Promise<void> | null = null

function commitSession(session: AuthSession): void {
  state.session = session
  state.status = 'authenticated'
  writeSession(session)
}
async function initialize(): Promise<void> {
  if (state.status !== 'unknown') {
    return
  }
  if (initializePromise) {
    return initializePromise
  }

  initializePromise = (async () => {
    const stored = readSession()
    if (!stored) {
      state.session = null
      state.status = 'anonymous'
      return
    }

    state.status = 'loading'
    try {
      const [principal, permissions] = await Promise.all([
        getCurrentPrincipal(),
        getPermissions(),
      ])
      commitSession({
        accessToken: stored.accessToken,
        principal,
        permissions,
      })
    } catch {
      logoutLocal()
    }
  })().finally(() => {
    initializePromise = null
  })

  return initializePromise
}

async function login(payload: LoginRequest): Promise<void> {
  state.status = 'loading'
  try {
    const result = await requestLogin(payload)
    const partialSession: AuthSession = {
      accessToken: result.accessToken,
      principal: result.principal,
      permissions: [],
    }
    writeSession(partialSession)
    const permissions = await getPermissions()
    commitSession({ ...partialSession, permissions })
  } catch (error) {
    logoutLocal()
    throw error
  }
}

async function refreshPermissions(): Promise<void> {
  const session = state.session
  if (!session) {
    return
  }
  const permissions = await getPermissions()
  commitSession({
    ...session,
    permissions,
  })
}

function logoutLocal(): void {
  clearSession()
  state.session = null
  state.status = 'anonymous'
}

function hasPermission(permission: string): boolean {
  return state.session?.permissions.includes(permission) ?? false
}

export const authStore = {
  state: readonly(state),
  isAuthenticated: computed(() => state.status === 'authenticated' && Boolean(state.session)),
  initialize,
  login,
  refreshPermissions,
  logoutLocal,
  hasPermission,
}
