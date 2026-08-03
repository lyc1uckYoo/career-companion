import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type { EnterpriseProfile } from '../../types/enterprise'
import EnterpriseProfilePage from './EnterpriseProfilePage.vue'
import {
  getEnterpriseProfile,
  submitEnterpriseProfileReview,
  updateEnterpriseProfile,
} from './enterpriseApi'

const { refreshPermissions } = vi.hoisted(() => ({
  refreshPermissions: vi.fn(),
}))

vi.mock('../../stores/authStore', () => ({
  authStore: {
    refreshPermissions,
  },
}))

vi.mock('./enterpriseApi', () => ({
  getEnterpriseProfile: vi.fn(),
  submitEnterpriseProfileReview: vi.fn(),
  updateEnterpriseProfile: vi.fn(),
}))

const mockedGet = vi.mocked(getEnterpriseProfile)
const mockedUpdate = vi.mocked(updateEnterpriseProfile)
const mockedSubmit = vi.mocked(submitEnterpriseProfileReview)

const profile: EnterpriseProfile = {
  companyId: 41,
  name: '星海智能',
  logoUrl: null,
  industry: '人工智能',
  city: '上海',
  address: null,
  websiteUrl: null,
  recruitmentUrl: null,
  scaleCode: 3,
  description: '面向企业的智能体平台',
  reviewStatus: 'DRAFT',
  version: 4,
  submittedAt: null,
  lastReviewReason: null,
  lastReviewedAt: null,
  createdAt: '2026-07-27T09:00:00',
  updatedAt: '2026-07-27T10:00:00',
}

describe('EnterpriseProfilePage', () => {
  beforeEach(() => {
    mockedGet.mockReset()
    mockedUpdate.mockReset()
    mockedSubmit.mockReset()
    refreshPermissions.mockReset()
    refreshPermissions.mockResolvedValue(undefined)
    mockedGet.mockResolvedValue(profile)
  })

  it('saves a complete PUT and submits the returned version for review', async () => {
    mockedUpdate.mockResolvedValue({
      ...profile,
      city: '杭州',
      version: 5,
    })
    mockedSubmit.mockResolvedValue({
      ...profile,
      city: '杭州',
      reviewStatus: 'PENDING_REVIEW',
      version: 6,
      submittedAt: '2026-07-27T12:00:00',
    })
    const wrapper = mount(EnterpriseProfilePage)
    await flushPromises()

    await wrapper.get('input[name="city"]').setValue(' 杭州 ')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedUpdate).toHaveBeenCalledWith(
      {
        name: '星海智能',
        logoUrl: null,
        industry: '人工智能',
        city: '杭州',
        address: null,
        websiteUrl: null,
        recruitmentUrl: null,
        scaleCode: 3,
        description: '面向企业的智能体平台',
        version: 4,
      },
      expect.any(AbortSignal),
    )
    await wrapper
      .findAll('button')
      .find((button) => button.text() === '提交审核')
      ?.trigger('click')
    await flushPromises()

    expect(mockedSubmit).toHaveBeenCalledWith(5, expect.any(AbortSignal))
    expect(wrapper.text()).toContain('审核中')
    expect(wrapper.get('input[name="companyName"]').attributes('disabled')).toBeDefined()
    expect(refreshPermissions).toHaveBeenCalledTimes(2)
  })

  it('shows rejected feedback and requires confirmation before changing approved data', async () => {
    mockedGet.mockResolvedValue({
      ...profile,
      reviewStatus: 'APPROVED',
      lastReviewReason: '信息核验通过',
    })
    mockedUpdate.mockResolvedValue({
      ...profile,
      name: '星海智能科技',
      version: 5,
    })
    const wrapper = mount(EnterpriseProfilePage, { attachTo: document.body })
    await flushPromises()

    await wrapper.get('input[name="companyName"]').setValue('星海智能科技')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('确认修改已通过资料')
    expect(mockedUpdate).not.toHaveBeenCalled()
    const confirm = wrapper
      .findAll('button')
      .find((button) => button.text() === '确认保存')
    expect(document.activeElement).toBe(confirm?.element)
    await confirm?.trigger('click')
    await flushPromises()
    expect(mockedUpdate).toHaveBeenCalledTimes(1)
    wrapper.unmount()
  })

  it('preserves edited input and offers reload on a version conflict', async () => {
    mockedUpdate.mockRejectedValue(
      new ApiError('conflict', {
        status: 409,
        code: 'ENTERPRISE_PROFILE_VERSION_CONFLICT',
        traceId: 'trace-enterprise',
      }),
    )
    const wrapper = mount(EnterpriseProfilePage)
    await flushPromises()

    await wrapper.get('input[name="city"]').setValue('深圳')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.get<HTMLInputElement>('input[name="city"]').element.value)
      .toBe('深圳')
    expect(wrapper.text()).toContain('企业资料已被其他操作更新')
    expect(wrapper.text()).toContain('trace-enterprise')
    expect(wrapper.text()).toContain('重新读取最新资料')
  })

  it('renders rejected feedback and forbidden page states explicitly', async () => {
    mockedGet.mockResolvedValueOnce({
      ...profile,
      reviewStatus: 'REJECTED',
      lastReviewReason: '请补充招聘主页',
      lastReviewedAt: '2026-07-27T12:00:00',
    })
    const rejected = mount(EnterpriseProfilePage)
    await flushPromises()
    expect(rejected.text()).toContain('请补充招聘主页')
    rejected.unmount()

    mockedGet.mockRejectedValueOnce(
      new ApiError('forbidden', {
        status: 403,
        code: 'AUTH_FORBIDDEN',
      }),
    )
    const forbidden = mount(EnterpriseProfilePage)
    await flushPromises()
    expect(forbidden.text()).toContain('没有企业资料管理权限')
  })
})
