import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type {
  AdminJobReviewDetail,
  AdminJobReviewSummary,
} from '../../types/job'
import AdminJobReviewPage from './AdminJobReviewPage.vue'
import {
  decideAdminJobReview,
  getAdminJobReview,
  listAdminJobReviews,
} from './adminJobReviewApi'

vi.mock('./adminJobReviewApi', () => ({
  decideAdminJobReview: vi.fn(),
  getAdminJobReview: vi.fn(),
  listAdminJobReviews: vi.fn(),
}))

const mockedList = vi.mocked(listAdminJobReviews)
const mockedGet = vi.mocked(getAdminJobReview)
const mockedDecide = vi.mocked(decideAdminJobReview)

const summary: AdminJobReviewSummary = {
  jobId: 31002,
  title: 'Java 后端工程师',
  companyId: 21002,
  companyName: '星海智能',
  enterpriseAccountId: 2002,
  username: 'enterprise-active',
  accountStatus: 'ACTIVE',
  employmentType: 'FULL_TIME',
  city: '杭州',
  urgent: false,
  status: 'PENDING_REVIEW',
  version: 4,
  contentVersion: 2,
  submittedContentVersion: 2,
  submittedAt: '2026-07-28T10:00:00Z',
  publishedAt: null,
  expiresAt: '2099-12-31T00:00:00Z',
  updatedAt: '2026-07-28T10:00:00Z',
}

const detail: AdminJobReviewDetail = {
  jobId: 31002,
  companyId: 21002,
  companyName: '星海智能',
  companyReviewStatus: 'APPROVED',
  enterpriseAccountId: 2002,
  username: 'enterprise-active',
  accountStatus: 'ACTIVE',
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
  expiresAt: '2099-12-31T00:00:00Z',
  tags: ['Java', 'MySQL'],
  status: 'PENDING_REVIEW',
  version: 4,
  contentVersion: 2,
  submittedContentVersion: 2,
  approvedContentVersion: null,
  submittedAt: '2026-07-28T10:00:00Z',
  publishedAt: null,
  offlineAt: null,
  createdAt: '2026-07-28T09:00:00Z',
  updatedAt: '2026-07-28T10:00:00Z',
  events: [
    {
      eventId: 1,
      eventType: 'SUBMIT_REVIEW',
      beforeStatus: 'DRAFT',
      afterStatus: 'PENDING_REVIEW',
      jobVersionBefore: 3,
      jobVersionAfter: 4,
      contentVersion: 2,
      reason: null,
      operatorPrincipalType: 'ENTERPRISE',
      operatorPrincipalId: 2002,
      traceId: 'trace-submit',
      occurredAt: '2026-07-28T10:00:00Z',
    },
  ],
}

function mountPage() {
  return mount(AdminJobReviewPage, { attachTo: document.body })
}

function findButton(
  wrapper: ReturnType<typeof mountPage>,
  text: string,
) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

describe('AdminJobReviewPage', () => {
  beforeEach(() => {
    mockedList.mockReset()
    mockedGet.mockReset()
    mockedDecide.mockReset()
    mockedList.mockResolvedValue({
      items: [summary],
      page: 1,
      size: 20,
      total: 1,
    })
    mockedGet.mockResolvedValue(detail)
  })

  it('loads the oldest pending queue and shows Job, Company, account and events', async () => {
    const wrapper = mountPage()
    await flushPromises()

    expect(mockedList).toHaveBeenCalledWith(
      {
        page: 1,
        size: 20,
        keyword: undefined,
        status: 'PENDING_REVIEW',
        employmentType: undefined,
        city: undefined,
      },
      expect.any(AbortSignal),
    )
    await wrapper.get('.job-review-list-item').trigger('click')
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledWith(31002, expect.any(AbortSignal))
    expect(wrapper.text()).toContain('Company 状态')
    expect(wrapper.text()).toContain('企业账号')
    expect(wrapper.text()).toContain('提交审核')
    expect(wrapper.text()).toContain('通过')
    expect(wrapper.text()).toContain('拒绝')
    wrapper.unmount()
  })

  it('requires confirmation and sends both versions when approving', async () => {
    mockedDecide.mockResolvedValue({
      ...detail,
      status: 'PUBLISHED',
      version: 5,
      approvedContentVersion: 2,
      publishedAt: '2026-07-28T11:00:00Z',
    })
    const wrapper = mountPage()
    await flushPromises()
    await wrapper.get('.job-review-list-item').trigger('click')
    await flushPromises()

    await findButton(wrapper, '通过')?.trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('确认通过职位审核')
    expect(mockedDecide).not.toHaveBeenCalled()
    const confirm = findButton(wrapper, '确认决定')
    expect(document.activeElement).toBe(confirm?.element)
    await confirm?.trigger('click')
    await flushPromises()

    expect(mockedDecide).toHaveBeenCalledWith(
      31002,
      {
        decision: 'APPROVE',
        reason: null,
        version: 4,
        submittedContentVersion: 2,
      },
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('职位已通过审核并发布')
    wrapper.unmount()
  })

  it('validates and trims rejection reasons', async () => {
    mockedDecide.mockResolvedValue({
      ...detail,
      status: 'REJECTED',
      version: 5,
    })
    const wrapper = mountPage()
    await flushPromises()
    await wrapper.get('.job-review-list-item').trigger('click')
    await flushPromises()
    await findButton(wrapper, '拒绝')?.trigger('click')

    await wrapper.get('textarea[name="rejectReason"]').setValue(' ')
    await findButton(wrapper, '确认决定')?.trigger('click')
    expect(mockedDecide).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('拒绝理由需填写 2 至 500 个字符')

    await wrapper
      .get('textarea[name="rejectReason"]')
      .setValue('  请补充技术职责  ')
    await findButton(wrapper, '确认决定')?.trigger('click')
    await flushPromises()
    expect(mockedDecide).toHaveBeenCalledWith(
      31002,
      expect.objectContaining({
        decision: 'REJECT',
        reason: '请补充技术职责',
        version: 4,
        submittedContentVersion: 2,
      }),
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('closes a conflicting decision and refreshes detail and list', async () => {
    mockedDecide.mockRejectedValue(
      new ApiError('conflict', {
        status: 409,
        code: 'JOB_REVIEW_VERSION_CONFLICT',
        traceId: 'trace-conflict',
      }),
    )
    const wrapper = mountPage()
    await flushPromises()
    await wrapper.get('.job-review-list-item').trigger('click')
    await flushPromises()
    await findButton(wrapper, '通过')?.trigger('click')
    await findButton(wrapper, '确认决定')?.trigger('click')
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledTimes(2)
    expect(mockedList).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="dialog"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('trace-conflict')
    wrapper.unmount()
  })

  it('renders empty and forbidden lists explicitly', async () => {
    mockedList.mockResolvedValueOnce({
      items: [],
      page: 1,
      size: 20,
      total: 0,
    })
    const empty = mountPage()
    await flushPromises()
    expect(empty.text()).toContain('没有符合条件的职位')
    empty.unmount()

    mockedList.mockRejectedValueOnce(
      new ApiError('forbidden', {
        status: 403,
        code: 'AUTH_FORBIDDEN',
      }),
    )
    const forbidden = mountPage()
    await flushPromises()
    expect(forbidden.text()).toContain('没有职位审核权限')
    forbidden.unmount()
  })
})
