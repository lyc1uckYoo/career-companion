import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type { PublicJobSummary } from '../../types/job'
import PublicJobListPage from './PublicJobListPage.vue'
import { listPublicJobs } from './publicJobApi'

const { route, push } = vi.hoisted(() => ({
  route: {
    query: {} as Record<string, string | string[]>,
  },
  push: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => route,
  useRouter: () => ({ push }),
}))

vi.mock('./publicJobApi', () => ({
  listPublicJobs: vi.fn(),
}))

const mockedList = vi.mocked(listPublicJobs)

const summary: PublicJobSummary = {
  jobId: 31003,
  companyId: 21002,
  companyName: '星海智能',
  companyLogoUrl: null,
  title: 'Java 后端工程师',
  employmentType: 'FULL_TIME',
  city: '杭州',
  salaryMin: 18000,
  salaryMax: 28000,
  salaryDescription: null,
  experienceLevel: 'ONE_TO_THREE_YEARS',
  educationLevel: 'BACHELOR',
  tags: ['Java', 'MySQL'],
  descriptionExcerpt: '负责招聘平台后端服务开发。',
  urgent: false,
  publishedAt: '2026-07-28T10:00:00Z',
  expiresAt: '2099-12-31T00:00:00Z',
}

const RouterLinkStub = {
  template: '<a><slot /></a>',
}

function mountPage() {
  return mount(PublicJobListPage, {
    global: {
      stubs: { RouterLink: RouterLinkStub },
    },
  })
}

describe('PublicJobListPage', () => {
  beforeEach(() => {
    route.query = {}
    push.mockReset()
    push.mockResolvedValue(undefined)
    mockedList.mockReset()
    mockedList.mockResolvedValue({
      items: [summary],
      page: 1,
      size: 12,
      total: 1,
    })
  })

  it('restores repeated filters and page from the URL', async () => {
    route.query = {
      page: '2',
      keywords: 'Java',
      city: ['杭州', '上海'],
      skills: ['Java', 'MySQL'],
      employmentType: ['FULL_TIME', 'INTERNSHIP'],
      sort: 'SALARY_DESC',
    }
    mockedList.mockResolvedValueOnce({
      items: [summary],
      page: 2,
      size: 12,
      total: 13,
    })
    const wrapper = mountPage()
    await flushPromises()

    expect(mockedList).toHaveBeenCalledWith(
      expect.objectContaining({
        page: 2,
        size: 12,
        keywords: 'Java',
        city: ['杭州', '上海'],
        skills: ['Java', 'MySQL'],
        employmentType: ['FULL_TIME', 'INTERNSHIP'],
        sort: 'SALARY_DESC',
      }),
      expect.any(AbortSignal),
    )
    expect(wrapper.get<HTMLInputElement>('input[name="city"]').element.value)
      .toBe('杭州，上海')
    expect(wrapper.text()).toContain('Java 后端工程师')
    wrapper.unmount()
  })

  it('writes normalized combination filters to the URL', async () => {
    const wrapper = mountPage()
    await flushPromises()

    await wrapper.get('input[name="keywords"]').setValue(' Java ')
    await wrapper.get('input[name="city"]').setValue('杭州，上海')
    await wrapper.get('input[name="skills"]').setValue('Java, MySQL')
    await wrapper.get('input[name="salaryMin"]').setValue('15000')
    await wrapper
      .get('input[name="employmentType"][value="FULL_TIME"]')
      .setValue(true)
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(push).toHaveBeenCalledWith({
      name: 'public-jobs',
      query: expect.objectContaining({
        keywords: 'Java',
        city: ['杭州', '上海'],
        skills: ['Java', 'MySQL'],
        salaryMin: '15000',
        employmentType: ['FULL_TIME'],
      }),
    })
    wrapper.unmount()
  })

  it('validates salary ranges before navigation or HTTP', async () => {
    const wrapper = mountPage()
    await flushPromises()
    mockedList.mockClear()

    await wrapper.get('input[name="salaryMin"]').setValue('30000')
    await wrapper.get('input[name="salaryMax"]').setValue('10000')
    await wrapper.get('form').trigger('submit')

    expect(wrapper.text()).toContain('最低薪资不能高于最高薪资')
    expect(push).not.toHaveBeenCalled()
    expect(mockedList).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('renders empty and network error states explicitly', async () => {
    mockedList.mockResolvedValueOnce({
      items: [],
      page: 1,
      size: 12,
      total: 0,
    })
    const empty = mountPage()
    await flushPromises()
    expect(empty.text()).toContain('没有符合条件的公开职位')
    empty.unmount()

    mockedList.mockRejectedValueOnce(
      new ApiError('network', {
        status: null,
        code: 'NETWORK_ERROR',
      }),
    )
    const error = mountPage()
    await flushPromises()
    expect(error.text()).toContain('职位搜索失败')
    expect(error.text()).toContain('本地后端')
    error.unmount()
  })
})
