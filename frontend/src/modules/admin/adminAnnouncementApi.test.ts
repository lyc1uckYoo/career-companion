import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  getAdminAnnouncement,
  publishAdminAnnouncement,
  updateAdminAnnouncement,
  withdrawAdminAnnouncement,
} from './adminAnnouncementApi'
import { announcementDetail } from './adminAnnouncementTestFixtures'

const { get, post, put } = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
}))

vi.mock('../../services/httpClient', () => ({
  httpClient: { get, post, put },
  requestConfig: (signal?: AbortSignal) => (signal ? { signal } : {}),
}))

describe('admin announcement API contracts', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
    put.mockReset()
    const response = {
      data: { code: 'OK', message: 'Success', data: {}, traceId: 'trace' },
    }
    post.mockResolvedValue(response)
    put.mockResolvedValue(response)
  })

  it('reads a detail shape where full content replaces the list excerpt', async () => {
    get.mockResolvedValueOnce({
      data: {
        code: 'OK',
        message: 'Success',
        data: announcementDetail,
        traceId: 'trace-detail',
      },
    })

    const detail = await getAdminAnnouncement(announcementDetail.id)

    expect(detail).toEqual(announcementDetail)
    expect(detail).not.toHaveProperty('contentExcerpt')
  })

  it('sends the exact versioned update, publish and withdraw payloads', async () => {
    await updateAdminAnnouncement(91001, {
      title: '系统维护',
      content: '今晚进行系统维护。',
      audienceType: 'ALL',
      targetPrincipalId: null,
      version: 2,
    })
    await publishAdminAnnouncement(91001, 3)
    await withdrawAdminAnnouncement(91001, 4, '维护计划变更')
    expect(put.mock.calls[0]?.[1]).toEqual({
      title: '系统维护',
      content: '今晚进行系统维护。',
      audienceType: 'ALL',
      targetPrincipalId: null,
      version: 2,
    })
    expect(post.mock.calls[0]?.[1]).toEqual({ version: 3 })
    expect(post.mock.calls[1]?.[1]).toEqual({
      version: 4,
      reason: '维护计划变更',
    })
  })
})
