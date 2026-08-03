import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  adminUser,
  adminUserStatistics,
  applicationTrend,
  updateNote,
} from './accountAuxiliaryApi'

const { get, put } = vi.hoisted(() => ({
  get: vi.fn(),
  put: vi.fn(),
}))

vi.mock('../../services/httpClient', () => ({
  httpClient: {
    get,
    put,
    post: vi.fn(),
    delete: vi.fn(),
  },
  requestConfig: (signal?: AbortSignal) => signal ? { signal } : {},
}))

function success<T>(data: T) {
  return Promise.resolve({
    data: { code: 'OK', message: 'Success', data, traceId: 'trace-account' },
  })
}

describe('account auxiliary API contracts', () => {
  beforeEach(() => {
    get.mockReset()
    put.mockReset()
  })

  it('sends the exact trend range and unwraps zero-filled points', async () => {
    const points = [
      { date: '2026-07-27', count: 0 },
      { date: '2026-07-28', count: 2 },
    ]
    get.mockReturnValueOnce(success(points))

    await expect(applicationTrend('2026-07-27', '2026-07-28'))
      .resolves.toEqual(points)
    expect(get).toHaveBeenCalledWith(
      '/applicant/application-workspace/trend',
      { params: { begin: '2026-07-27', end: '2026-07-28' } },
    )
  })

  it('updates a note with its current version', async () => {
    const note = {
      id: 43001,
      content: 'updated',
      version: 3,
      createdAt: '2026-07-28T07:00:00Z',
      updatedAt: '2026-07-28T08:00:00Z',
    }
    put.mockReturnValueOnce(success(note))

    await expect(updateNote(41001, 43001, 'updated', 2))
      .resolves.toEqual(note)
    expect(put).toHaveBeenCalledWith(
      '/applicant/applications/41001/notes/43001',
      { content: 'updated', version: 2 },
    )
  })

  it('uses dedicated administrator user statistics and detail endpoints', async () => {
    get
      .mockReturnValueOnce(success({
        total: 6,
        active: 5,
        disabled: 1,
        newLast7Days: 2,
      }))
      .mockReturnValueOnce(success({ id: 1011 }))

    await adminUserStatistics()
    await adminUser(1011)

    expect(get).toHaveBeenNthCalledWith(1, '/admin/users/statistics')
    expect(get).toHaveBeenNthCalledWith(2, '/admin/users/1011')
  })
})
