import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import AdminAnnouncementListPage from '../admin/AdminAnnouncementListPage.vue'
import { listAdminAnnouncements } from '../admin/adminAnnouncementApi'
import ApplicantInterviewListPage from './ApplicantInterviewListPage.vue'
import EnterpriseInterviewListPage from './EnterpriseInterviewListPage.vue'
import {
  listApplicantInterviews,
  listEnterpriseInterviews,
} from './interviewApi'
import { interviewDetail } from './interviewTestFixtures'

vi.mock('./interviewApi', () => ({
  listApplicantInterviews: vi.fn(),
  listEnterpriseInterviews: vi.fn(),
}))

vi.mock('../admin/adminAnnouncementApi', () => ({
  listAdminAnnouncements: vi.fn(),
}))

const mockedApplicantList = vi.mocked(listApplicantInterviews)
const mockedInterviewList = vi.mocked(listEnterpriseInterviews)
const mockedAnnouncementList = vi.mocked(listAdminAnnouncements)
const RouterLinkStub = { template: '<a><slot /></a>' }

describe('Unicode filter boundaries', () => {
  beforeEach(() => {
    mockedApplicantList.mockReset()
    mockedApplicantList.mockResolvedValue({
      items: [],
      page: 1,
      size: 20,
      total: 0,
    })
    mockedInterviewList.mockReset()
    mockedInterviewList.mockResolvedValue({
      items: [],
      page: 1,
      size: 20,
      total: 0,
    })
    mockedAnnouncementList.mockReset()
    mockedAnnouncementList.mockResolvedValue({
      items: [],
      page: 1,
      size: 20,
      total: 0,
    })
  })

  it('uses the latest applicant filter request and exposes a forbidden state', async () => {
    let resolveFirst:
      | ((value: {
          items: [typeof interviewDetail]
          page: number
          size: number
          total: number
        }) => void)
      | undefined
    mockedApplicantList.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveFirst = resolve
        }),
    )
    const wrapper = mount(ApplicantInterviewListPage, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await wrapper.get('select').setValue('SCHEDULED')
    const dates = wrapper.findAll('input[type="datetime-local"]')
    await dates[0]?.setValue('2026-07-29T10:00')
    await dates[1]?.setValue('2026-07-30T10:00')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedApplicantList).toHaveBeenLastCalledWith(
      {
        page: 1,
        size: 20,
        status: 'SCHEDULED',
        dateFrom: '2026-07-29T10:00:00+08:00',
        dateTo: '2026-07-30T10:00:00+08:00',
      },
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('没有符合条件的面试')

    resolveFirst?.({
      items: [interviewDetail],
      page: 1,
      size: 20,
      total: 1,
    })
    await flushPromises()
    expect(wrapper.text()).toContain('没有符合条件的面试')
    expect(wrapper.text()).not.toContain(interviewDetail.jobTitle)
    wrapper.unmount()

    mockedApplicantList.mockReset()
    mockedApplicantList.mockRejectedValueOnce(
      new ApiError('forbidden', { status: 403, code: 'AUTH_FORBIDDEN' }),
    )
    const forbidden = mount(ApplicantInterviewListPage, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()
    expect(forbidden.text()).toContain('没有本人面试访问权限')
    forbidden.unmount()
  })

  it('accepts 100 supplementary-plane enterprise interview keyword code points', async () => {
    const wrapper = mount(EnterpriseInterviewListPage, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()
    const keyword = wrapper.get('input[placeholder^="候选人"]')
    expect(keyword.attributes('maxlength')).toBeUndefined()

    await keyword.setValue('𠮷'.repeat(100))
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(mockedInterviewList).toHaveBeenLastCalledWith(
      expect.objectContaining({ keyword: '𠮷'.repeat(100) }),
      expect.any(AbortSignal),
    )

    await keyword.setValue('𠮷'.repeat(101))
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(mockedInterviewList).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('不能超过 100 个 Unicode 字符')

    await keyword.setValue('')
    await wrapper
      .get('input[placeholder="可选"]')
      .setValue('9007199254740993')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(mockedInterviewList).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('请检查职位 ID')
    wrapper.unmount()

    mockedInterviewList.mockReset()
    mockedInterviewList.mockRejectedValueOnce(
      new ApiError('forbidden', { status: 403, code: 'AUTH_FORBIDDEN' }),
    )
    const forbidden = mount(EnterpriseInterviewListPage, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()
    expect(forbidden.text()).toContain('没有企业面试读取权限')
    forbidden.unmount()
  })

  it('accepts 100 supplementary-plane announcement keyword code points', async () => {
    const wrapper = mount(AdminAnnouncementListPage, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()
    const keyword = wrapper.get('input[placeholder="标题或正文"]')
    expect(keyword.attributes('maxlength')).toBeUndefined()

    await keyword.setValue('𠮷'.repeat(100))
    const selects = wrapper.findAll('select')
    await selects[0]?.setValue('PUBLISHED')
    await selects[1]?.setValue('ALL')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(mockedAnnouncementList).toHaveBeenLastCalledWith(
      expect.objectContaining({
        keyword: '𠮷'.repeat(100),
        status: 'PUBLISHED',
        audienceType: 'ALL',
      }),
      expect.any(AbortSignal),
    )

    await keyword.setValue('𠮷'.repeat(101))
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(mockedAnnouncementList).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('关键词需为 1 至 100 个非空字符')
    wrapper.unmount()

    mockedAnnouncementList.mockReset()
    mockedAnnouncementList.mockRejectedValueOnce(
      new ApiError('forbidden', { status: 403, code: 'AUTH_FORBIDDEN' }),
    )
    const forbidden = mount(AdminAnnouncementListPage, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()
    expect(forbidden.text()).toContain('没有公告管理权限')
    forbidden.unmount()
  })
})
