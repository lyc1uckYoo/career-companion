import {
  AxiosError,
  AxiosHeaders,
  type AxiosAdapter,
  type AxiosResponse,
} from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { writeSession } from './sessionStorage'
import { httpClient, setUnauthorizedHandler } from './httpClient'

afterEach(() => {
  setUnauthorizedHandler(() => undefined)
})

describe('httpClient', () => {
  it('injects the bearer token from the shared session', async () => {
    writeSession({
      accessToken: 'shared-token',
      principal: {
        principalId: 1,
        principalType: 'USER',
        username: 'demo',
        roles: ['USER'],
      },
      permissions: ['APPLICANT_SELF_MANAGE'],
    })
    const adapter: AxiosAdapter = async (config) => {
      expect(config.headers.get('Authorization')).toBe('Bearer shared-token')
      return {
        data: {},
        status: 200,
        statusText: 'OK',
        headers: new AxiosHeaders(),
        config,
      }
    }

    await httpClient.get('/protected', { adapter })
  })

  it('normalizes a 401 and invokes the shared unauthorized handler', async () => {
    const unauthorized = vi.fn()
    setUnauthorizedHandler(unauthorized)
    const adapter: AxiosAdapter = async (config) => {
      const response: AxiosResponse = {
        data: {
          code: 'AUTH_REQUIRED',
          message: 'Authentication required',
          traceId: 'trace-auth',
          details: {},
        },
        status: 401,
        statusText: 'Unauthorized',
        headers: new AxiosHeaders(),
        config,
      }
      throw new AxiosError(
        'Unauthorized',
        'ERR_BAD_REQUEST',
        config,
        undefined,
        response,
      )
    }

    await expect(httpClient.get('/protected', { adapter })).rejects.toMatchObject({
      code: 'AUTH_REQUIRED',
      status: 401,
      traceId: 'trace-auth',
    })
    expect(unauthorized).toHaveBeenCalledOnce()
  })
})
