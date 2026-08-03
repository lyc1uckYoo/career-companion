import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type {
  AdminEnterpriseReviewDetail,
  AdminEnterpriseReviewSummary,
} from '../../types/enterprise'
import AdminEnterpriseReviewPage from './AdminEnterpriseReviewPage.vue'
import {
  decideAdminEnterpriseReview,
  getAdminEnterpriseReview,
  listAdminEnterpriseReviews,
} from './adminEnterpriseReviewApi'

vi.mock('./adminEnterpriseReviewApi', () => ({
  decideAdminEnterpriseReview: vi.fn(),
  getAdminEnterpriseReview: vi.fn(),
  listAdminEnterpriseReviews: vi.fn(),
}))

const mockedList = vi.mocked(listAdminEnterpriseReviews)
const mockedGet = vi.mocked(getAdminEnterpriseReview)
const mockedDecide = vi.mocked(decideAdminEnterpriseReview)

const summary: AdminEnterpriseReviewSummary = {
  companyId: 41,
  companyName: '星海智能',
  logoUrl: null,
  industry: '人工智能',
  city: '上海',
  reviewStatus: 'PENDING_REVIEW',
  profileVersion: 7,
  submittedAt: '2026-07-27T10:00:00',
  accountId: 91,
  username: 'xinghai-enterprise',
  accountStatus: 'PENDING_REVIEW',
  updatedAt: '2026-07-27T10:00:00',
}

const detail: AdminEnterpriseReviewDetail = {
  companyId: 41,
  name: '星海智能',
  logoUrl: null,
  industry: '人工智能',
  city: '上海',
  address: '浦东新区',
  websiteUrl: 'https://example.com',
  recruitmentUrl: null,
  scaleCode: 3,
  description: '面向企业的智能体平台',
  reviewStatus: 'PENDING_REVIEW',
  profileVersion: 7,
  submittedAt: '2026-07-27T10:00:00',
  createdAt: '2026-07-27T09:00:00',
  updatedAt: '2026-07-27T10:00:00',
  accountId: 91,
  username: 'xinghai-enterprise',
  accountStatus: 'PENDING_REVIEW',
  reviewHistory: [
    {
      decision: 'REJECT',
      reason: '请补充所在城市',
      submittedProfileVersion: 5,
      reviewerPrincipalId: 1,
      traceId: 'trace-old',
      reviewedAt: '2026-07-26T10:00:00',
    },
  ],
}

function mountPage() {
  return mount(AdminEnterpriseReviewPage, { attachTo: document.body })
}

describe('AdminEnterpriseReviewPage', () => {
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

  it('loads the default pending list and shows explicit Company/account details', async () => {
    const wrapper = mountPage()
    await flushPromises()

    expect(mockedList).toHaveBeenCalledWith(
      {
        page: 1,
        size: 20,
        keyword: undefined,
        reviewStatus: 'PENDING_REVIEW',
        accountStatus: undefined,
      },
      expect.any(AbortSignal),
    )
    await wrapper.get('.review-list-item').trigger('click')
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledWith(41, expect.any(AbortSignal))
    expect(wrapper.text()).toContain('Company ID')
    expect(wrapper.text()).toContain('企业账号 ID')
    expect(wrapper.text()).toContain('请补充所在城市')
    expect(wrapper.text()).toContain('通过')
    expect(wrapper.text()).toContain('拒绝')
    wrapper.unmount()
  })

  it('requires confirmation before approving the current profile version', async () => {
    mockedDecide.mockResolvedValue({
      ...detail,
      reviewStatus: 'APPROVED',
      accountStatus: 'ACTIVE',
    })
    const wrapper = mountPage()
    await flushPromises()
    await wrapper.get('.review-list-item').trigger('click')
    await flushPromises()

    await wrapper
      .findAll('button')
      .find((button) => button.text() === '通过')
      ?.trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('确认通过企业审核')
    expect(mockedDecide).not.toHaveBeenCalled()

    const confirm = wrapper
      .findAll('button')
      .find((button) => button.text() === '确认决定')
    expect(document.activeElement).toBe(confirm?.element)
    await confirm?.trigger('click')
    await flushPromises()

    expect(mockedDecide).toHaveBeenCalledWith(
      41,
      {
        decision: 'APPROVE',
        reason: null,
        profileVersion: 7,
      },
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('企业资料已通过审核')
    wrapper.unmount()
  })

  it('validates and trims a rejection reason before sending it', async () => {
    mockedDecide.mockResolvedValue({
      ...detail,
      reviewStatus: 'REJECTED',
    })
    const wrapper = mountPage()
    await flushPromises()
    await wrapper.get('.review-list-item').trigger('click')
    await flushPromises()
    await wrapper
      .findAll('button')
      .find((button) => button.text() === '拒绝')
      ?.trigger('click')
    await flushPromises()

    await wrapper.get('textarea[name="rejectReason"]').setValue(' ')
    await wrapper
      .findAll('button')
      .find((button) => button.text() === '确认决定')
      ?.trigger('click')
    expect(mockedDecide).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('拒绝理由需填写 2 至 500 个字符')

    await wrapper.get('textarea[name="rejectReason"]').setValue('  资料来源无法核验  ')
    await wrapper
      .findAll('button')
      .find((button) => button.text() === '确认决定')
      ?.trigger('click')
    await flushPromises()
    expect(mockedDecide).toHaveBeenCalledWith(
      41,
      {
        decision: 'REJECT',
        reason: '资料来源无法核验',
        profileVersion: 7,
      },
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('closes a conflicting decision and refreshes the retained detail and list', async () => {
    mockedDecide.mockRejectedValue(
      new ApiError('conflict', {
        status: 409,
        code: 'ENTERPRISE_REVIEW_VERSION_CONFLICT',
        traceId: 'trace-conflict',
      }),
    )
    const wrapper = mountPage()
    await flushPromises()
    await wrapper.get('.review-list-item').trigger('click')
    await flushPromises()
    await wrapper
      .findAll('button')
      .find((button) => button.text() === '通过')
      ?.trigger('click')
    await wrapper
      .findAll('button')
      .find((button) => button.text() === '确认决定')
      ?.trigger('click')
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledTimes(2)
    expect(mockedList).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="dialog"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('星海智能')
    wrapper.unmount()
  })

  it('shows empty, forbidden, and disabled-account states without review actions', async () => {
    mockedList.mockResolvedValueOnce({ items: [], page: 1, size: 20, total: 0 })
    const empty = mountPage()
    await flushPromises()
    expect(empty.text()).toContain('没有符合条件的企业')
    empty.unmount()

    mockedList.mockRejectedValueOnce(
      new ApiError('forbidden', { status: 403, code: 'AUTH_FORBIDDEN' }),
    )
    const forbidden = mountPage()
    await flushPromises()
    expect(forbidden.text()).toContain('没有企业审核权限')
    forbidden.unmount()

    mockedList.mockResolvedValueOnce({
      items: [{ ...summary, accountStatus: 'DISABLED' }],
      page: 1,
      size: 20,
      total: 1,
    })
    mockedGet.mockResolvedValueOnce({ ...detail, accountStatus: 'DISABLED' })
    const disabled = mountPage()
    await flushPromises()
    await disabled.get('.review-list-item').trigger('click')
    await flushPromises()
    expect(disabled.text()).toContain('当前页面不提供账号启用或禁用入口')
    expect(
      disabled
        .findAll('button')
        .some((button) => ['通过', '拒绝'].includes(button.text())),
    ).toBe(false)
    disabled.unmount()
  })
})
