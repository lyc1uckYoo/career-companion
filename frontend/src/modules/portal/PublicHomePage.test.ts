import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import PublicHomePage from './PublicHomePage.vue'
import * as api from './portalApi'

vi.mock('./portalApi', () => ({
  getHomeJobs: vi.fn(),
  getHomeCompanies: vi.fn(),
  getHomeStats: vi.fn(),
  getTestimonials: vi.fn(),
  getPublicSchools: vi.fn(),
  getPublicMajors: vi.fn(),
  getSchoolBlessings: vi.fn(),
}))

const mocks = {
  jobs: vi.mocked(api.getHomeJobs),
  companies: vi.mocked(api.getHomeCompanies),
  stats: vi.mocked(api.getHomeStats),
  testimonials: vi.mocked(api.getTestimonials),
  schools: vi.mocked(api.getPublicSchools),
  majors: vi.mocked(api.getPublicMajors),
  blessings: vi.mocked(api.getSchoolBlessings),
}

function mountPage() {
  return mount(PublicHomePage, {
    global: {
      stubs: {
        RouterLink: { template: '<a><slot /></a>' },
        PublicJobCard: { template: '<article>职位卡片</article>' },
      },
    },
  })
}

function resolvePublicData(withValues = true): void {
  mocks.jobs.mockResolvedValue([])
  mocks.companies.mockResolvedValue([])
  mocks.stats.mockResolvedValue({
    jobCount: 0,
    companyCount: 0,
    applicantCount: 0,
    successCaseCount: 0,
  })
  mocks.testimonials.mockResolvedValue([])
  mocks.schools.mockResolvedValue(
    withValues
      ? [{ id: 1, name: '测试大学', type: '综合类', location: '杭州' }]
      : [],
  )
  mocks.majors.mockResolvedValue(
    withValues
      ? [{ label: '工学', options: [{ id: 1, name: '人工智能' }] }]
      : [],
  )
  mocks.blessings.mockResolvedValue(withValues ? ['前程似锦'] : [])
}

describe('PublicHomePage public data', () => {
  beforeEach(() => {
    Object.values(mocks).forEach((mock) => mock.mockReset())
  })

  it('renders loading and then all three public datasets', async () => {
    resolvePublicData()
    const wrapper = mountPage()
    expect(wrapper.text()).toContain('正在读取')
    await flushPromises()
    expect(wrapper.text()).toContain('测试大学')
    expect(wrapper.text()).toContain('人工智能')
    expect(wrapper.text()).toContain('前程似锦')
  })

  it('renders independent empty states', async () => {
    resolvePublicData(false)
    const wrapper = mountPage()
    await flushPromises()
    expect(wrapper.text()).toContain('暂无院校数据')
    expect(wrapper.text()).toContain('暂无专业数据')
    expect(wrapper.text()).toContain('暂无毕业寄语')
  })

  it('renders an error and retries successfully', async () => {
    resolvePublicData()
    mocks.schools.mockRejectedValueOnce(new Error('network'))
    const wrapper = mountPage()
    await flushPromises()
    expect(wrapper.text()).toContain('首页数据加载失败')
    await wrapper.get('button').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('测试大学')
  })
})
