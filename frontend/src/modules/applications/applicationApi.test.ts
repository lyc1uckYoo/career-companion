import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  buildApplicantApplicationParams,
  buildEnterpriseApplicationParams,
  listApplicantApplications,
  submitApplicantApplication,
  transitionEnterpriseApplication,
} from './applicationApi'
import { applicationDetail } from './applicationTestFixtures'

const { get, post } = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
}))

vi.mock('../../services/httpClient', () => ({
  httpClient: { get, post },
  requestConfig: (signal?: AbortSignal) => (signal ? { signal } : {}),
}))

describe('application API contracts', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })

  it('serializes applicant and enterprise filters deterministically', () => {
    const applicant = buildApplicantApplicationParams({
      page: 2,
      size: 20,
      status: 'INTERVIEW',
      keyword: 'Java',
    })
    const enterprise = buildEnterpriseApplicationParams({
      page: 3,
      size: 10,
      status: 'SCREENING',
      keyword: '候选人',
      jobId: 39001,
    })

    expect(applicant.toString()).toBe(
      'page=2&size=20&status=INTERVIEW&keyword=Java',
    )
    expect(enterprise.get('jobId')).toBe('39001')
    expect(enterprise.get('status')).toBe('SCREENING')
  })

  it('sends the idempotency header and unwraps the submit envelope', async () => {
    const controller = new AbortController()
    post.mockResolvedValueOnce({
      data: {
        code: 'OK',
        message: 'Success',
        data: applicationDetail,
        traceId: 'trace-submit',
      },
    })

    await expect(
      submitApplicantApplication(
        39001,
        18001,
        'application:test-key',
        controller.signal,
      ),
    ).resolves.toEqual(applicationDetail)
    expect(post).toHaveBeenCalledWith(
      '/applicant/applications',
      { jobId: 39001, resumeId: 18001 },
      {
        signal: controller.signal,
        headers: { 'Idempotency-Key': 'application:test-key' },
      },
    )
  })

  it('keeps query scope in the API layer and sends exact transitions', async () => {
    get.mockResolvedValueOnce({
      data: {
        code: 'OK',
        message: 'Success',
        data: { items: [], page: 1, size: 20, total: 0 },
        traceId: 'trace-list',
      },
    })
    post.mockResolvedValueOnce({
      data: {
        code: 'OK',
        message: 'Success',
        data: applicationDetail,
        traceId: 'trace-transition',
      },
    })

    await listApplicantApplications({ page: 1, size: 20 })
    await transitionEnterpriseApplication(
      49001,
      'REJECTED',
      0,
      '经验不匹配',
    )

    expect(get).toHaveBeenCalledWith(
      '/applicant/applications',
      expect.objectContaining({
        params: expect.any(URLSearchParams),
      }),
    )
    expect(post).toHaveBeenCalledWith(
      '/enterprise/applications/49001/transitions',
      {
        targetStatus: 'REJECTED',
        version: 0,
        reason: '经验不匹配',
      },
      {},
    )
  })
})
