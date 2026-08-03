import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  archiveNotification,
  buildNotificationParams,
  readAllNotifications,
  readNotification,
} from './notificationApi'

const { post } = vi.hoisted(() => ({ post: vi.fn() }))

vi.mock('../../services/httpClient', () => ({
  httpClient: { get: vi.fn(), post },
  requestConfig: (signal?: AbortSignal) => (signal ? { signal } : {}),
}))

describe('notification API contracts', () => {
  beforeEach(() => {
    post.mockReset()
    post.mockResolvedValue({
      data: { code: 'OK', message: 'Success', data: {}, traceId: 'trace' },
    })
  })

  it('serializes only declared list filters', () => {
    expect(
      buildNotificationParams({
        page: 3,
        size: 20,
        readStatus: 'UNREAD',
        category: 'INTERVIEW',
        dateFrom: '2026-07-29T00:00:00+08:00',
        dateTo: '2026-07-30T00:00:00+08:00',
      }).toString(),
    ).toContain('readStatus=UNREAD')
  })

  it('keeps applicant and enterprise ownership in the API path', async () => {
    await readNotification('applicant', 81001)
    await readAllNotifications('enterprise')
    await archiveNotification('enterprise', 81002)
    expect(post).toHaveBeenNthCalledWith(
      1,
      '/applicant/notifications/81001/read',
      undefined,
      {},
    )
    expect(post).toHaveBeenNthCalledWith(
      2,
      '/enterprise/notifications/read-all',
      undefined,
      {},
    )
    expect(post).toHaveBeenNthCalledWith(
      3,
      '/enterprise/notifications/81002/archive',
      undefined,
      {},
    )
  })
})
