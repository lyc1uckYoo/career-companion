import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type { EnterpriseJobSummary } from '../../types/job'
import EnterpriseJobListPage from './EnterpriseJobListPage.vue'
import { listEnterpriseJobs } from './enterpriseJobApi'

const { replace, refreshPermissions } = vi.hoisted(() => ({
  replace: vi.fn(),
  refreshPermissions: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRouter: () => ({ replace }),
}))

vi.mock('../../stores/authStore', () => ({
  authStore: { refreshPermissions },
}))

vi.mock('./enterpriseJobApi', () => ({
  listEnterpriseJobs: vi.fn(),
}))

const mockedList = vi.mocked(listEnterpriseJobs)

const summary: EnterpriseJobSummary = {
  jobId: 31001,
  title: 'Java 后端工程师',
  employmentType: 'FULL_TIME',
  city: '杭州',
  salaryMin: 18000,
  salaryMax: 28000,
  salaryDescription: null,
  urgent: false,
  status: 'DRAFT',
  version: 3,
  contentVersion: 2,
  submittedAt: null,
  publishedAt: null,
  expiresAt: '2099-12-31T00:00:00Z',
  effectiveVisibility: 'NOT_PUBLISHED',
  latestRejectionReason: null,
  updatedAt: '2026-07-28T10:00:00Z',
}

const RouterLinkStub = {
  template: '<a><slot /></a>',
}

function mountPage() {
  return mount(EnterpriseJobListPage, {
    global: {
      stubs: { RouterLink: RouterLinkStub },
    },
  })
}

describe('EnterpriseJobListPage', () => {
  beforeEach(() => {
    replace.mockReset()
    replace.mockResolvedValue(undefined)
    refreshPermissions.mockReset()
    refreshPermissions.mockResolvedValue(undefined)
    mockedList.mockReset()
    mockedList.mockResolvedValue({
      items: [summary],
      page: 1,
      size: 20,
      total: 1,
    })
  })

  it('loads and filters the current company job list', async () => {
    const wrapper = mountPage()
    await flushPromises()

    expect(mockedList).toHaveBeenCalledWith(
      {
        page: 1,
        size: 20,
        keyword: undefined,
        status: undefined,
        employmentType: undefined,
        city: undefined,
      },
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('Java 后端工程师')
    expect(wrapper.text()).toContain('未公开')

    await wrapper.get('select[name="status"]').setValue('DRAFT')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(mockedList).toHaveBeenLastCalledWith(
      expect.objectContaining({ status: 'DRAFT' }),
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('refreshes permissions and returns to profile after a 403', async () => {
    mockedList.mockRejectedValueOnce(
      new ApiError('forbidden', {
        status: 403,
        code: 'AUTH_FORBIDDEN',
      }),
    )
    const wrapper = mountPage()
    await flushPromises()

    expect(refreshPermissions).toHaveBeenCalledTimes(1)
    expect(replace).toHaveBeenCalledWith({ name: 'enterprise-profile' })
    wrapper.unmount()
  })
})
