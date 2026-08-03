import { beforeEach, describe, expect, it, vi } from 'vitest'
import { buildAdminJobReviewParams } from '../admin/adminJobReviewApi'
import {
  createEnterpriseJob,
  listEnterpriseJobs,
} from '../enterprise/enterpriseJobApi'
import type {
  EnterpriseJobCreateRequest,
  EnterpriseJobDetail,
  EnterpriseJobPage,
  PublicJobPage,
} from '../../types/job'
import {
  buildPublicJobSearchParams,
  getRelatedPublicJobs,
  listPublicJobs,
} from './publicJobApi'

const { get, post } = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
}))

vi.mock('../../services/httpClient', () => ({
  httpClient: { get, post, put: vi.fn() },
  requestConfig: (signal?: AbortSignal) => (signal ? { signal } : {}),
}))

const enterprisePage: EnterpriseJobPage = {
  items: [],
  page: 1,
  size: 20,
  total: 0,
}

const publicPage: PublicJobPage = {
  items: [],
  page: 1,
  size: 12,
  total: 0,
}

const jobContent: EnterpriseJobCreateRequest = {
  title: 'Java 后端工程师',
  employmentType: 'FULL_TIME',
  city: '杭州',
  address: null,
  salaryMin: 18000,
  salaryMax: 28000,
  salaryDescription: null,
  experienceLevel: 'ONE_TO_THREE_YEARS',
  educationLevel: 'BACHELOR',
  majorRequirement: null,
  description: '负责招聘平台后端服务开发。',
  requirements: '熟悉 Java、Spring Boot 与 MySQL。',
  responsibilities: null,
  urgent: false,
  expiresAt: null,
  tags: ['Java', 'MySQL'],
}

const enterpriseDetail: EnterpriseJobDetail = {
  ...jobContent,
  jobId: 31008,
  companyId: 21002,
  status: 'DRAFT',
  version: 0,
  contentVersion: 0,
  submittedContentVersion: null,
  approvedContentVersion: null,
  submittedAt: null,
  publishedAt: null,
  offlineAt: null,
  effectiveVisibility: 'NOT_PUBLISHED',
  latestRejectionReason: null,
  latestRejectionAt: null,
  createdAt: '2026-07-28T10:00:00Z',
  updatedAt: '2026-07-28T10:00:00Z',
  events: [],
}

describe('job API contracts', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })

  it('serializes public multi-value filters with repeated keys', () => {
    const params = buildPublicJobSearchParams({
      page: 2,
      size: 12,
      keywords: 'Java',
      city: ['杭州', '上海'],
      skills: ['java', 'mysql'],
      salaryMin: 15000,
      salaryMax: 30000,
      education: 'BACHELOR',
      company: '科技',
      employmentType: ['FULL_TIME', 'INTERNSHIP'],
      experience: 'ONE_TO_THREE_YEARS',
      sort: 'SALARY_DESC',
    })

    expect(params.getAll('city')).toEqual(['杭州', '上海'])
    expect(params.getAll('skills')).toEqual(['java', 'mysql'])
    expect(params.getAll('employmentType')).toEqual([
      'FULL_TIME',
      'INTERNSHIP',
    ])
    expect(params.get('sort')).toBe('SALARY_DESC')
  })

  it('keeps an explicit empty admin status instead of omitting it', () => {
    const params = buildAdminJobReviewParams({
      page: 1,
      size: 20,
      status: '',
    })

    expect(params.has('status')).toBe(true)
    expect(params.get('status')).toBe('')
  })

  it('unwraps public and enterprise JobApiResponse payloads', async () => {
    const controller = new AbortController()
    get
      .mockResolvedValueOnce({
        data: {
          code: 'OK',
          message: 'Success',
          data: publicPage,
          traceId: 'trace-public',
        },
      })
      .mockResolvedValueOnce({
        data: {
          code: 'OK',
          message: 'Success',
          data: enterprisePage,
          traceId: 'trace-enterprise',
        },
      })
    post.mockResolvedValueOnce({
      data: {
        code: 'OK',
        message: 'Success',
        data: enterpriseDetail,
        traceId: 'trace-create',
      },
    })

    await expect(
      listPublicJobs(
        {
          page: 1,
          size: 12,
          city: [],
          skills: [],
          employmentType: [],
          sort: 'NEWEST',
        },
        controller.signal,
      ),
    ).resolves.toEqual(publicPage)
    await expect(
      listEnterpriseJobs({ page: 1, size: 20 }, controller.signal),
    ).resolves.toEqual(enterprisePage)
    await expect(
      createEnterpriseJob(jobContent, controller.signal),
    ).resolves.toEqual(enterpriseDetail)

    expect(get.mock.calls[0]?.[1]).toMatchObject({
      signal: controller.signal,
    })
    expect(post).toHaveBeenCalledWith(
      '/enterprise/jobs',
      jobContent,
      { signal: controller.signal },
    )
  })

  it('uses the related-job endpoint without creating a second DTO contract', async () => {
    get.mockResolvedValueOnce({
      data: {
        code: 'OK',
        message: 'Success',
        data: publicPage.items,
        traceId: 'trace-related',
      },
    })

    await expect(getRelatedPublicJobs(31008)).resolves.toEqual([])
    expect(get).toHaveBeenCalledWith('/jobs/31008/related', {
      params: { limit: 4 },
    })
  })
})
