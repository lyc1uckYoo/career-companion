import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type { EnterpriseJobDetail } from '../../types/job'
import EnterpriseJobEditorPage from './EnterpriseJobEditorPage.vue'
import {
  createEnterpriseJob,
  getEnterpriseJob,
  republishEnterpriseJob,
  submitEnterpriseJobReview,
  takeEnterpriseJobOffline,
  updateEnterpriseJob,
} from './enterpriseJobApi'

const { route, replace, refreshPermissions } = vi.hoisted(() => ({
  route: {
    name: 'enterprise-job-detail',
    params: { jobId: '31001' } as Record<string, string>,
  },
  replace: vi.fn(),
  refreshPermissions: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => route,
  useRouter: () => ({ replace }),
}))

vi.mock('../../stores/authStore', () => ({
  authStore: { refreshPermissions },
}))

vi.mock('./enterpriseJobApi', () => ({
  createEnterpriseJob: vi.fn(),
  getEnterpriseJob: vi.fn(),
  republishEnterpriseJob: vi.fn(),
  submitEnterpriseJobReview: vi.fn(),
  takeEnterpriseJobOffline: vi.fn(),
  updateEnterpriseJob: vi.fn(),
}))

const mockedCreate = vi.mocked(createEnterpriseJob)
const mockedGet = vi.mocked(getEnterpriseJob)
const mockedRepublish = vi.mocked(republishEnterpriseJob)
const mockedSubmit = vi.mocked(submitEnterpriseJobReview)
const mockedOffline = vi.mocked(takeEnterpriseJobOffline)
const mockedUpdate = vi.mocked(updateEnterpriseJob)

const detail: EnterpriseJobDetail = {
  jobId: 31001,
  companyId: 21002,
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
  status: 'DRAFT',
  version: 3,
  contentVersion: 2,
  submittedContentVersion: null,
  approvedContentVersion: null,
  submittedAt: null,
  publishedAt: null,
  offlineAt: null,
  effectiveVisibility: 'NOT_PUBLISHED',
  latestRejectionReason: null,
  latestRejectionAt: null,
  createdAt: '2026-07-28T09:00:00Z',
  updatedAt: '2026-07-28T10:00:00Z',
  events: [],
}

function buttonByText(
  wrapper: ReturnType<typeof mount>,
  text: string,
) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

describe('EnterpriseJobEditorPage', () => {
  beforeEach(() => {
    route.name = 'enterprise-job-detail'
    route.params = { jobId: '31001' }
    replace.mockReset()
    replace.mockResolvedValue(undefined)
    refreshPermissions.mockReset()
    refreshPermissions.mockResolvedValue(undefined)
    mockedCreate.mockReset()
    mockedGet.mockReset()
    mockedRepublish.mockReset()
    mockedSubmit.mockReset()
    mockedOffline.mockReset()
    mockedUpdate.mockReset()
    mockedGet.mockResolvedValue(detail)
  })

  it('creates only a typed draft and routes to the returned Job ID', async () => {
    route.name = 'enterprise-job-create'
    route.params = {}
    mockedCreate.mockResolvedValue({ ...detail, version: 0, contentVersion: 0 })
    const wrapper = mount(EnterpriseJobEditorPage)
    await flushPromises()

    await wrapper.get('input[name="title"]').setValue('Java 后端工程师')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedCreate).toHaveBeenCalledWith(
      expect.objectContaining({
        title: 'Java 后端工程师',
        employmentType: null,
        city: null,
        tags: [],
      }),
      expect.any(AbortSignal),
    )
    expect(replace).toHaveBeenCalledWith({
      name: 'enterprise-job-detail',
      params: { jobId: 31001 },
    })
    wrapper.unmount()
  })

  it('submits the current complete saved version for review', async () => {
    mockedSubmit.mockResolvedValue({
      ...detail,
      status: 'PENDING_REVIEW',
      version: 4,
      submittedContentVersion: 2,
      submittedAt: '2026-07-28T11:00:00Z',
    })
    const wrapper = mount(EnterpriseJobEditorPage)
    await flushPromises()

    await buttonByText(wrapper, '提交审核')?.trigger('click')
    await flushPromises()

    expect(mockedSubmit).toHaveBeenCalledWith(
      31001,
      3,
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('审核中的内容只读')
    wrapper.unmount()
  })

  it('confirms offline and republish commands without changing content', async () => {
    mockedGet.mockResolvedValueOnce({
      ...detail,
      status: 'PUBLISHED',
      version: 5,
      approvedContentVersion: 2,
      publishedAt: '2026-07-28T11:00:00Z',
      effectiveVisibility: 'VISIBLE',
    })
    mockedOffline.mockResolvedValue({
      ...detail,
      status: 'OFFLINE',
      version: 6,
      approvedContentVersion: 2,
      offlineAt: '2026-07-28T12:00:00Z',
    })
    const wrapper = mount(EnterpriseJobEditorPage, {
      attachTo: document.body,
    })
    await flushPromises()

    await buttonByText(wrapper, '下线职位')?.trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('确认下线职位')
    await wrapper.get('textarea[name="offlineReason"]').setValue('招聘名额已满')
    const confirm = buttonByText(wrapper, '确认操作')
    expect(document.activeElement).toBe(confirm?.element)
    await confirm?.trigger('click')
    await flushPromises()
    expect(mockedOffline).toHaveBeenCalledWith(
      31001,
      5,
      '招聘名额已满',
      expect.any(AbortSignal),
    )

    mockedRepublish.mockResolvedValue({
      ...detail,
      status: 'PUBLISHED',
      version: 7,
      approvedContentVersion: 2,
      effectiveVisibility: 'VISIBLE',
    })
    await buttonByText(wrapper, '原内容重发')?.trigger('click')
    await wrapper
      .get('input[name="actionExpiresAt"]')
      .setValue('2099-11-30T12:00')
    await buttonByText(wrapper, '确认操作')?.trigger('click')
    await flushPromises()
    expect(mockedRepublish).toHaveBeenCalledWith(
      31001,
      6,
      new Date('2099-11-30T12:00').toISOString(),
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('preserves edited content on a version conflict', async () => {
    mockedUpdate.mockRejectedValue(
      new ApiError('conflict', {
        status: 409,
        code: 'JOB_VERSION_CONFLICT',
        traceId: 'trace-job',
      }),
    )
    const wrapper = mount(EnterpriseJobEditorPage)
    await flushPromises()

    await wrapper.get('input[name="city"]').setValue('深圳')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.get<HTMLInputElement>('input[name="city"]').element.value)
      .toBe('深圳')
    expect(wrapper.text()).toContain('职位已被其他操作更新')
    expect(wrapper.text()).toContain('trace-job')
    expect(wrapper.text()).toContain('放弃本地输入并重新读取')
    wrapper.unmount()
  })

  it('refreshes permissions and returns to profile on a runtime 403', async () => {
    mockedGet.mockRejectedValueOnce(
      new ApiError('forbidden', {
        status: 403,
        code: 'AUTH_FORBIDDEN',
      }),
    )
    const wrapper = mount(EnterpriseJobEditorPage)
    await flushPromises()

    expect(refreshPermissions).toHaveBeenCalledTimes(1)
    expect(replace).toHaveBeenCalledWith({ name: 'enterprise-profile' })
    wrapper.unmount()
  })
})
