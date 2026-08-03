import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ApplicantCollectionsPage from './ApplicantCollectionsPage.vue'
import * as api from './portalApi'

vi.mock('./portalApi', () => ({
  listCollectedJobs: vi.fn(),
  listFollowedCompanies: vi.fn(),
  setJobCollected: vi.fn(),
  setCompanyFollowed: vi.fn(),
}))

const listJobs = vi.mocked(api.listCollectedJobs)
const listCompanies = vi.mocked(api.listFollowedCompanies)
const removeJob = vi.mocked(api.setJobCollected)
const removeCompany = vi.mocked(api.setCompanyFollowed)

const job = {
  job: {
    jobId: 1,
    companyId: 2,
    companyName: '测试企业',
    companyLogoUrl: null,
    title: 'Agent 工程师',
    employmentType: 'CAMPUS_FULL_TIME' as const,
    city: '杭州',
    salaryMin: 10000,
    salaryMax: 20000,
    salaryDescription: null,
    experienceLevel: 'FRESH_GRADUATE' as const,
    educationLevel: 'BACHELOR' as const,
    tags: [],
    descriptionExcerpt: '',
    urgent: false,
    publishedAt: '2026-07-01T00:00:00Z',
    expiresAt: null,
  },
  collectedAt: '2026-07-28T00:00:00Z',
}

function page<T>(items: T[], current = 1, total = items.length) {
  return { items, page: current, size: 10, total }
}

function mountPage() {
  return mount(ApplicantCollectionsPage, {
    global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
  })
}

describe('ApplicantCollectionsPage', () => {
  beforeEach(() => {
    listJobs.mockReset()
    listCompanies.mockReset()
    removeJob.mockReset()
    removeCompany.mockReset()
    listJobs.mockResolvedValue(page([job]))
    listCompanies.mockResolvedValue(page([]))
    removeJob.mockResolvedValue({ targetId: 1, active: false, updatedAt: null })
    removeCompany.mockResolvedValue({
      targetId: 2,
      active: false,
      updatedAt: null,
    })
  })

  it('keeps job and company filters and pagination independent', async () => {
    const wrapper = mountPage()
    await flushPromises()
    const forms = wrapper.findAll('form')
    await forms[0].get('input').setValue('上海')
    await forms[0].findAll('select')[2].setValue('SALARY')
    await forms[0].trigger('submit')
    await flushPromises()
    expect(listJobs).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 1, city: '上海', sort: 'SALARY' }),
      expect.any(AbortSignal),
    )
    expect(listCompanies).toHaveBeenCalledTimes(1)

    await forms[1].get('input').setValue('北京')
    await forms[1].trigger('submit')
    await flushPromises()
    expect(listCompanies).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 1, city: '北京' }),
      expect.any(AbortSignal),
    )
  })

  it('moves to page two and returns to page one after deleting its last item', async () => {
    listJobs
      .mockResolvedValueOnce(page([job], 1, 11))
      .mockResolvedValueOnce(page([job], 2, 11))
      .mockResolvedValueOnce(page([job], 1, 10))
    const wrapper = mountPage()
    await flushPromises()
    const next = wrapper.findAll('.pagination button')[1]
    await next.trigger('click')
    await flushPromises()
    expect(listJobs).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 2 }),
      expect.any(AbortSignal),
    )
    await wrapper.get('.collection-item button').trigger('click')
    await flushPromises()
    expect(removeJob).toHaveBeenCalledWith(1, false)
    expect(listJobs).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 1 }),
      expect.any(AbortSignal),
    )
  })

  it('shows a stable failure state', async () => {
    listJobs.mockRejectedValueOnce(new Error('failed'))
    const wrapper = mountPage()
    await flushPromises()
    expect(wrapper.find('.notice--error').exists()).toBe(true)
  })

  it('returns the company list to page one after deleting its last page item', async () => {
    const company = {
      company: {
        id: 2,
        name: '测试企业',
        logoUrl: null,
        industry: '人工智能',
        city: '杭州',
        scaleCode: 3,
        description: null,
        openJobCount: 1,
        followCount: 1,
      },
      followedAt: '2026-07-28T00:00:00Z',
      hasNewJob: true,
    }
    listCompanies
      .mockResolvedValueOnce(page([company], 1, 11))
      .mockResolvedValueOnce(page([company], 2, 11))
      .mockResolvedValueOnce(page([company], 1, 10))
    const wrapper = mountPage()
    await flushPromises()
    const companyNext = wrapper.findAll('.pagination button')[3]
    await companyNext.trigger('click')
    await flushPromises()
    const companyRemove = wrapper.findAll('.collection-item button')[1]
    await companyRemove.trigger('click')
    await flushPromises()
    expect(removeCompany).toHaveBeenCalledWith(2, false)
    expect(listCompanies).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 1 }),
      expect.any(AbortSignal),
    )
  })
})
