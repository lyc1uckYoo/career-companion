import { describe, expect, it } from 'vitest'
import type { AuthSession } from '../types/auth'
import { clearSession, readAccessToken, readSession, writeSession } from './sessionStorage'

const session: AuthSession = {
  accessToken: 'test-token',
  principal: {
    principalId: 1,
    principalType: 'USER',
    username: 'applicant-alpha',
    roles: ['USER'],
  },
  permissions: ['APPLICANT_SELF_MANAGE'],
}

describe('sessionStorage', () => {
  it('writes, reads and clears a complete auth session', () => {
    writeSession(session)

    expect(readSession()).toEqual(session)
    expect(readAccessToken()).toBe('test-token')

    clearSession()
    expect(readSession()).toBeNull()
  })

  it('discards malformed session data', () => {
    window.sessionStorage.setItem('career-companion.auth-session', '{"accessToken":1}')

    expect(readSession()).toBeNull()
    expect(window.sessionStorage.length).toBe(0)
  })
})
