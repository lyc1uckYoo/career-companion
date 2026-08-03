import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  buildApplicantInterviewParams,
  buildEnterpriseInterviewParams,
  respondToApplicantInterview,
  transitionEnterpriseInterview,
} from './interviewApi'

const { post } = vi.hoisted(() => ({ post: vi.fn() }))

vi.mock('../../services/httpClient', () => ({
  httpClient: { get: vi.fn(), post },
  requestConfig: (signal?: AbortSignal) => (signal ? { signal } : {}),
}))

const detail = {
  id: 1,
  version: 2,
}

describe('interview API contracts', () => {
  beforeEach(() => {
    post.mockReset()
    post.mockResolvedValue({
      data: { code: 'OK', message: 'Success', data: detail, traceId: 'trace' },
    })
  })

  it('serializes applicant and enterprise queries deterministically', () => {
    expect(
      buildApplicantInterviewParams({
        page: 2,
        size: 20,
        status: 'SCHEDULED',
        dateFrom: '2026-07-29T10:00:00+08:00',
        dateTo: '2026-07-30T10:00:00+08:00',
      }).toString(),
    ).toBe(
      'page=2&size=20&status=SCHEDULED&dateFrom=2026-07-29T10%3A00%3A00%2B08%3A00&dateTo=2026-07-30T10%3A00%3A00%2B08%3A00',
    )
    expect(
      buildEnterpriseInterviewParams({
        page: 1,
        size: 10,
        method: 'ONLINE',
        jobId: 31001,
        keyword: '候选人',
        sort: 'TIME_DESC',
      }).toString(),
    ).toBe(
      'page=1&size=10&method=ONLINE&jobId=31001&keyword=%E5%80%99%E9%80%89%E4%BA%BA&sort=TIME_DESC',
    )
  })

  it('omits reason for confirm and non-cancel transitions', async () => {
    await respondToApplicantInterview(71001, 'CONFIRMED', 0, undefined)
    await transitionEnterpriseInterview(71001, 'COMPLETED', 1, undefined)
    expect(post).toHaveBeenNthCalledWith(
      1,
      '/applicant/interviews/71001/responses',
      { response: 'CONFIRMED', version: 0 },
      {},
    )
    expect(post).toHaveBeenNthCalledWith(
      2,
      '/enterprise/interviews/71001/transitions',
      { targetStatus: 'COMPLETED', version: 1 },
      {},
    )
  })

  it('sends reason only for decline and cancellation', async () => {
    await respondToApplicantInterview(71001, 'DECLINED', 0, '时间冲突')
    await transitionEnterpriseInterview(71002, 'CANCELLED', 2, '安排调整')
    expect(post.mock.calls[0]?.[1]).toEqual({
      response: 'DECLINED',
      version: 0,
      reason: '时间冲突',
    })
    expect(post.mock.calls[1]?.[1]).toEqual({
      targetStatus: 'CANCELLED',
      version: 2,
      reason: '安排调整',
    })
  })
})
