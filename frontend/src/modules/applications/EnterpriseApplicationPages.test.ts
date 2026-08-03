import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import EnterpriseApplicationDetailPage from './EnterpriseApplicationDetailPage.vue'
import EnterpriseApplicationListPage from './EnterpriseApplicationListPage.vue'
import {
  getEnterpriseApplication,
  listEnterpriseApplications,
  transitionEnterpriseApplication,
} from './applicationApi'
import {
  applicationDetail,
  enterpriseApplicationSummary,
} from './applicationTestFixtures'
import {
  listEnterpriseInterviews,
  scheduleEnterpriseInterview,
} from '../interviews/interviewApi'
import { interviewDetail } from '../interviews/interviewTestFixtures'

const { route, replace, push, refreshPermissions, hasPermission } = vi.hoisted(() => ({
  route: {
    params: { applicationId: '49001' } as Record<string, string>,
  },
  replace: vi.fn(),
  push: vi.fn(),
  refreshPermissions: vi.fn(),
  hasPermission: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => route,
  useRouter: () => ({ replace, push }),
}))

vi.mock('../../stores/authStore', () => ({
  authStore: { refreshPermissions, hasPermission },
}))

vi.mock('./applicationApi', () => ({
  getEnterpriseApplication: vi.fn(),
  listEnterpriseApplications: vi.fn(),
  transitionEnterpriseApplication: vi.fn(),
}))

vi.mock('../interviews/interviewApi', () => ({
  listEnterpriseInterviews: vi.fn(),
  scheduleEnterpriseInterview: vi.fn(),
}))

const mockedList = vi.mocked(listEnterpriseApplications)
const mockedGet = vi.mocked(getEnterpriseApplication)
const mockedTransition = vi.mocked(transitionEnterpriseApplication)
const mockedListInterviews = vi.mocked(listEnterpriseInterviews)
const mockedSchedule = vi.mocked(scheduleEnterpriseInterview)
const RouterLinkStub = {
  template: '<a><slot /></a>',
}

function mountList() {
  return mount(EnterpriseApplicationListPage, {
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

function mountDetail() {
  return mount(EnterpriseApplicationDetailPage, {
    attachTo: document.body,
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

function findButton(
  wrapper: ReturnType<typeof mountDetail>,
  text: string,
) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

describe('enterprise application pages', () => {
  beforeEach(() => {
    route.params = { applicationId: '49001' }
    replace.mockReset()
    replace.mockResolvedValue(undefined)
    push.mockReset()
    push.mockResolvedValue(undefined)
    refreshPermissions.mockReset()
    refreshPermissions.mockResolvedValue(undefined)
    hasPermission.mockReset()
    hasPermission.mockReturnValue(true)
    mockedList.mockReset()
    mockedGet.mockReset()
    mockedTransition.mockReset()
    mockedListInterviews.mockReset()
    mockedSchedule.mockReset()
    mockedListInterviews.mockResolvedValue({
      items: [],
      page: 1,
      size: 100,
      total: 0,
    })
    mockedSchedule.mockResolvedValue(interviewDetail)
    mockedList.mockResolvedValue({
      items: [enterpriseApplicationSummary],
      page: 1,
      size: 20,
      total: 1,
    })
    mockedGet.mockResolvedValue(applicationDetail)
  })

  it('loads current-company candidates and sends typed filters', async () => {
    const wrapper = mountList()
    await flushPromises()

    expect(wrapper.text()).toContain('候选人甲')
    expect(wrapper.text()).toContain('candidate@example.test')
    await wrapper.get('select[name="status"]').setValue('SUBMITTED')
    await wrapper.get('input[name="jobId"]').setValue('39001')
    await flushPromises()
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedList).toHaveBeenLastCalledWith(
      expect.objectContaining({
        status: 'SUBMITTED',
        jobId: 39001,
      }),
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('omits a job filter after the numeric input is cleared', async () => {
    const wrapper = mountList()
    await flushPromises()

    await wrapper.get('input[name="jobId"]').setValue('39001')
    await wrapper.get('input[name="jobId"]').setValue('')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedList).toHaveBeenLastCalledWith(
      expect.objectContaining({
        jobId: undefined,
      }),
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('shows only legal actions and transitions with the current version', async () => {
    mockedGet.mockResolvedValueOnce({
      ...applicationDetail,
      status: 'SCREENING',
      version: 1,
    })
    mockedTransition.mockResolvedValue({
      ...applicationDetail,
      status: 'INTERVIEW',
      version: 2,
    })
    const wrapper = mountDetail()
    await flushPromises()

    expect(wrapper.text()).toContain('进入面试阶段')
    expect(wrapper.text()).toContain('拒绝候选人')
    expect(wrapper.text()).not.toContain('发放 Offer')
    await findButton(wrapper, '进入面试阶段')?.trigger('click')
    expect(mockedTransition).not.toHaveBeenCalled()
    await findButton(wrapper, '确认进入面试阶段')?.trigger('click')
    await flushPromises()

    expect(mockedTransition).toHaveBeenCalledWith(
      49001,
      'INTERVIEW',
      1,
      null,
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('最新状态和时间线已同步')
    wrapper.unmount()
  })

  it('requires a trimmed rejection reason', async () => {
    mockedTransition.mockResolvedValue({
      ...applicationDetail,
      status: 'REJECTED',
      version: 1,
    })
    const wrapper = mountDetail()
    await flushPromises()
    await findButton(wrapper, '拒绝候选人')?.trigger('click')
    await wrapper.get('textarea[name="rejectionReason"]').setValue(' ')
    await findButton(wrapper, '确认拒绝候选人')?.trigger('click')
    expect(mockedTransition).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('拒绝理由需填写 2 至 500 个字符')

    await wrapper
      .get('textarea[name="rejectionReason"]')
      .setValue('  经验暂不匹配  ')
    await findButton(wrapper, '确认拒绝候选人')?.trigger('click')
    await flushPromises()
    expect(mockedTransition).toHaveBeenCalledWith(
      49001,
      'REJECTED',
      0,
      '经验暂不匹配',
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('creates a real interview from an INTERVIEW application with a Shanghai offset', async () => {
    mockedGet.mockResolvedValueOnce({
      ...applicationDetail,
      status: 'INTERVIEW',
      version: 2,
    })
    const wrapper = mountDetail()
    await flushPromises()

    await findButton(wrapper, '安排真实面试')?.trigger('click')
    await wrapper.get('input[type="datetime-local"]').setValue('2026-07-30T09:30')
    await wrapper.get('input[placeholder]').setValue('  https://meeting.example.test/new  ')
    await findButton(wrapper, '创建排期')?.trigger('submit')
    await flushPromises()

    expect(mockedSchedule).toHaveBeenCalledWith(
      49001,
      {
        scheduledStartAt: '2026-07-30T09:30:00+08:00',
        durationMinutes: 60,
        method: 'ONLINE',
        locationDetails: 'https://meeting.example.test/new',
        enterpriseNote: null,
      },
      expect.any(AbortSignal),
    )
    expect(push).toHaveBeenCalledWith('/enterprise/interviews/59001')
    wrapper.unmount()
  })

  it('preserves the schedule form and reloads application plus interview facts after a conflict', async () => {
    mockedGet.mockResolvedValue({
      ...applicationDetail,
      status: 'INTERVIEW',
      version: 2,
    })
    mockedSchedule.mockRejectedValueOnce(
      new ApiError('active interview exists', {
        status: 409,
        code: 'INTERVIEW_ACTIVE_SCHEDULE_EXISTS',
      }),
    )
    mockedListInterviews.mockResolvedValueOnce({
      items: [interviewDetail],
      page: 1,
      size: 100,
      total: 1,
    })
    const wrapper = mountDetail()
    await flushPromises()

    await findButton(wrapper, '安排真实面试')?.trigger('click')
    await wrapper
      .get('input[type="datetime-local"]')
      .setValue('2026-07-30T09:30')
    await wrapper
      .get('input[placeholder]')
      .setValue('https://meeting.example.test/conflict')
    await findButton(wrapper, '创建排期')?.trigger('submit')
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledTimes(2)
    expect(mockedListInterviews).toHaveBeenCalledWith(
      {
        page: 1,
        size: 100,
        jobId: applicationDetail.jobId,
        keyword: applicationDetail.resumeSnapshot.email,
        sort: 'TIME_DESC',
      },
      expect.any(AbortSignal),
    )
    expect(
      (wrapper.get('input[type="datetime-local"]').element as HTMLInputElement)
        .value,
    ).toBe('2026-07-30T09:30')
    expect(
      (wrapper.get('input[placeholder]').element as HTMLInputElement).value,
    ).toBe('https://meeting.example.test/conflict')
    expect(wrapper.text()).toContain('该投递已有有效排期')
    expect(wrapper.text()).toContain('已同步投递与当前企业面试事实')
    expect(wrapper.text()).toContain('当前为第 1 轮、 已安排、 v0')
    expect(push).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('fails closed when the application reload fails during schedule conflict recovery', async () => {
    mockedGet
      .mockResolvedValueOnce({
        ...applicationDetail,
        status: 'INTERVIEW',
        version: 2,
      })
      .mockRejectedValueOnce(
        new ApiError('offline', {
          status: 0,
          code: 'NETWORK_ERROR',
        }),
      )
    mockedSchedule.mockRejectedValueOnce(
      new ApiError('active interview exists', {
        status: 409,
        code: 'INTERVIEW_ACTIVE_SCHEDULE_EXISTS',
      }),
    )
    mockedListInterviews.mockResolvedValueOnce({
      items: [interviewDetail],
      page: 1,
      size: 100,
      total: 1,
    })
    const wrapper = mountDetail()
    await flushPromises()

    await findButton(wrapper, '安排真实面试')?.trigger('click')
    await wrapper
      .get('input[type="datetime-local"]')
      .setValue('2026-07-30T09:30')
    await wrapper
      .get('input[placeholder]')
      .setValue('https://meeting.example.test/conflict')
    await findButton(wrapper, '创建排期')?.trigger('submit')
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('候选人详情加载失败')
    expect(wrapper.text()).toContain('该投递已有有效排期')
    expect(wrapper.text()).toContain('无法连接服务')
    expect(wrapper.find('input[type="datetime-local"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('已同步投递与当前企业面试事实')
    wrapper.unmount()
  })

  it('refreshes permissions and returns to profile after a list 403', async () => {
    mockedList.mockRejectedValueOnce(
      new ApiError('forbidden', {
        status: 403,
        code: 'AUTH_FORBIDDEN',
      }),
    )
    const wrapper = mountList()
    await flushPromises()

    expect(refreshPermissions).toHaveBeenCalledTimes(1)
    expect(replace).toHaveBeenCalledWith({ name: 'enterprise-profile' })
    wrapper.unmount()
  })
})
