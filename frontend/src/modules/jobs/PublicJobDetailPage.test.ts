import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type { PublicJobDetail } from '../../types/job'
import PublicJobDetailPage from './PublicJobDetailPage.vue'
import { getPublicJob, getRelatedPublicJobs } from './publicJobApi'

const { route } = vi.hoisted(() => ({
  route: {
    params: { jobId: '31003' } as Record<string, string>,
    query: { keywords: 'Java' } as Record<string, string>,
  },
}))

vi.mock('vue-router', () => ({
  useRoute: () => route,
}))

vi.mock('./publicJobApi', () => ({
  getPublicJob: vi.fn(),
  getRelatedPublicJobs: vi.fn(),
}))

const mockedGet = vi.mocked(getPublicJob)
const mockedRelated = vi.mocked(getRelatedPublicJobs)

const detail: PublicJobDetail = {
  jobId: 31003,
  companyId: 21002,
  companyName: '星海智能',
  companyLogoUrl: null,
  title: 'Java 后端工程师',
  employmentType: 'FULL_TIME',
  city: '杭州',
  address: '滨江区',
  salaryMin: 18000,
  salaryMax: 28000,
  salaryDescription: null,
  experienceLevel: 'ONE_TO_THREE_YEARS',
  educationLevel: 'BACHELOR',
  majorRequirement: '计算机相关专业',
  tags: ['Java', 'MySQL'],
  description: '负责招聘平台后端服务开发。',
  requirements: '熟悉 Java、Spring Boot 与 MySQL。',
  responsibilities: '维护职位与投递领域服务。',
  urgent: false,
  publishedAt: '2026-07-28T10:00:00Z',
  expiresAt: '2099-12-31T00:00:00Z',
}

const RouterLinkStub = {
  template: '<a><slot /></a>',
}

function mountPage() {
  return mount(PublicJobDetailPage, {
    global: {
      stubs: {
        RouterLink: RouterLinkStub,
        ApplicationSubmitPanel: {
          props: ['jobId'],
          template: '<div>真实投递入口 {{ jobId }}</div>',
        },
      },
    },
  })
}

describe('PublicJobDetailPage', () => {
  beforeEach(() => {
    route.params = { jobId: '31003' }
    mockedGet.mockReset()
    mockedGet.mockResolvedValue(detail)
    mockedRelated.mockReset()
    mockedRelated.mockResolvedValue([])
  })

  it('shows the public contract and the real application entry', async () => {
    const wrapper = mountPage()
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledWith(31003, expect.any(AbortSignal))
    expect(wrapper.text()).toContain('Java 后端工程师')
    expect(wrapper.text()).toContain('计算机相关专业')
    expect(wrapper.text()).toContain('真实投递入口 31003')
    expect(wrapper.text()).not.toContain('投递功能尚未开放')
    expect(wrapper.text()).not.toContain('收藏职位')
    wrapper.unmount()
  })

  it('uses one safe not-found state for hidden and absent jobs', async () => {
    mockedGet.mockRejectedValueOnce(
      new ApiError('not found', {
        status: 404,
        code: 'JOB_NOT_FOUND',
        traceId: 'trace-hidden',
      }),
    )
    const wrapper = mountPage()
    await flushPromises()

    expect(wrapper.text()).toContain('职位不存在或当前不可查看')
    expect(wrapper.text()).not.toContain('已下线')
    expect(wrapper.text()).not.toContain('企业账号不可用')
    wrapper.unmount()
  })
})
