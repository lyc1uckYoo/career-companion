import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import ApplicantInterviewDetailPage from './ApplicantInterviewDetailPage.vue'
import EnterpriseInterviewDetailPage from './EnterpriseInterviewDetailPage.vue'
import InterviewScheduleForm from './InterviewScheduleForm.vue'
import {
  getApplicantInterview,
  getEnterpriseInterview,
  rescheduleEnterpriseInterview,
  respondToApplicantInterview,
  transitionEnterpriseInterview,
} from './interviewApi'
import { interviewDetail } from './interviewTestFixtures'

const {
  route,
  replace,
  refreshPermissions,
  permissionState,
  hasPermission,
} = vi.hoisted(() => {
  const permissionState = {
    values: new Set([
      'ENTERPRISE_PROFILE_MANAGE',
      'ENTERPRISE_JOB_MANAGE',
    ]),
  }
  return {
    route: {
      params: { interviewId: '59001' } as Record<string, string>,
    },
    replace: vi.fn(),
    refreshPermissions: vi.fn(),
    permissionState,
    hasPermission: vi.fn((permission: string) =>
      permissionState.values.has(permission),
    ),
  }
})

vi.mock('vue-router', () => ({
  useRoute: () => route,
  useRouter: () => ({ replace }),
}))

vi.mock('../../stores/authStore', () => ({
  authStore: { refreshPermissions, hasPermission },
}))

vi.mock('./interviewApi', () => ({
  getApplicantInterview: vi.fn(),
  getEnterpriseInterview: vi.fn(),
  rescheduleEnterpriseInterview: vi.fn(),
  respondToApplicantInterview: vi.fn(),
  transitionEnterpriseInterview: vi.fn(),
}))

const mockedGetApplicant = vi.mocked(getApplicantInterview)
const mockedGetEnterprise = vi.mocked(getEnterpriseInterview)
const mockedRespond = vi.mocked(respondToApplicantInterview)
const mockedReschedule = vi.mocked(rescheduleEnterpriseInterview)
const mockedTransition = vi.mocked(transitionEnterpriseInterview)
const RouterLinkStub = { template: '<a><slot /></a>' }

function findButton(
  wrapper: ReturnType<typeof mount>,
  text: string,
) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

function mountApplicant() {
  return mount(ApplicantInterviewDetailPage, {
    attachTo: document.body,
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

function mountEnterprise() {
  return mount(EnterpriseInterviewDetailPage, {
    attachTo: document.body,
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

describe('interview detail pages', () => {
  beforeEach(() => {
    route.params = { interviewId: '59001' }
    replace.mockReset()
    replace.mockResolvedValue(undefined)
    permissionState.values = new Set([
      'ENTERPRISE_PROFILE_MANAGE',
      'ENTERPRISE_JOB_MANAGE',
    ])
    hasPermission.mockClear()
    refreshPermissions.mockReset()
    refreshPermissions.mockResolvedValue(undefined)
    mockedGetApplicant.mockReset()
    mockedGetApplicant.mockResolvedValue(interviewDetail)
    mockedGetEnterprise.mockReset()
    mockedGetEnterprise.mockResolvedValue(interviewDetail)
    mockedRespond.mockReset()
    mockedReschedule.mockReset()
    mockedTransition.mockReset()
  })

  it('submits applicant confirmation without a reason field', async () => {
    mockedRespond.mockResolvedValue({
      ...interviewDetail,
      applicantResponse: 'CONFIRMED',
      version: 1,
    })
    const wrapper = mountApplicant()
    await flushPromises()

    await findButton(wrapper, '确认参加')?.trigger('click')
    await findButton(wrapper, '确认提交')?.trigger('click')
    await flushPromises()

    expect(mockedRespond).toHaveBeenCalledWith(
      59001,
      'CONFIRMED',
      0,
      undefined,
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('已确认本轮面试')
    wrapper.unmount()
  })

  it('reloads a conflicting applicant response while preserving the decline reason', async () => {
    mockedRespond.mockRejectedValueOnce(
      new ApiError('版本冲突', {
        status: 409,
        code: 'INTERVIEW_VERSION_CONFLICT',
      }),
    )
    mockedGetApplicant
      .mockResolvedValueOnce(interviewDetail)
      .mockResolvedValueOnce({
        ...interviewDetail,
        applicantResponse: 'CONFIRMED',
        version: 1,
      })
    const wrapper = mountApplicant()
    await flushPromises()

    await findButton(wrapper, '拒绝本轮')?.trigger('click')
    await wrapper.get('textarea').setValue('  时间冲突  ')
    await findButton(wrapper, '确认提交')?.trigger('click')
    await flushPromises()

    expect(mockedRespond).toHaveBeenCalledWith(
      59001,
      'DECLINED',
      0,
      '时间冲突',
      expect.any(AbortSignal),
    )
    expect(mockedGetApplicant).toHaveBeenCalledTimes(2)
    expect((wrapper.get('textarea').element as HTMLTextAreaElement).value).toBe(
      '  时间冲突  ',
    )
    expect(wrapper.text()).toContain('当前 v1')
    wrapper.unmount()
  })

  it('accepts a 500-code-point supplementary-plane decline reason', async () => {
    const reason = '𠮷'.repeat(500)
    mockedRespond.mockResolvedValue({
      ...interviewDetail,
      status: 'CANCELLED',
      applicantResponse: 'DECLINED',
      version: 1,
    })
    const wrapper = mountApplicant()
    await flushPromises()

    await findButton(wrapper, '拒绝本轮')?.trigger('click')
    expect(wrapper.get('textarea').attributes('maxlength')).toBeUndefined()
    await wrapper.get('textarea').setValue(reason)
    await findButton(wrapper, '确认提交')?.trigger('click')
    await flushPromises()

    expect(mockedRespond).toHaveBeenCalledWith(
      59001,
      'DECLINED',
      0,
      reason,
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('accepts supplementary-plane schedule location and note limits', async () => {
    const wrapper = mount(InterviewScheduleForm)
    const inputs = wrapper.findAll('input')
    const locationInput = inputs.find(
      (input) => input.attributes('placeholder') !== undefined,
    )
    const noteInput = wrapper.get('textarea')
    expect(locationInput?.attributes('maxlength')).toBeUndefined()
    expect(noteInput.attributes('maxlength')).toBeUndefined()

    await wrapper
      .get('input[type="datetime-local"]')
      .setValue('2026-07-30T09:30')
    await locationInput?.setValue('𠮷'.repeat(512))
    await noteInput.setValue('𠮷'.repeat(500))
    await wrapper.get('form').trigger('submit')

    expect(wrapper.emitted('submit')?.[0]).toEqual([
      {
        scheduledStartAt: '2026-07-30T09:30:00+08:00',
        durationMinutes: 60,
        method: 'ONLINE',
        locationDetails: '𠮷'.repeat(512),
        enterpriseNote: '𠮷'.repeat(500),
      },
    ])
  })

  it('reloads a reschedule conflict without replacing the form input', async () => {
    mockedReschedule.mockRejectedValueOnce(
      new ApiError('排期冲突', {
        status: 409,
        code: 'INTERVIEW_TIME_CONFLICT',
      }),
    )
    mockedGetEnterprise
      .mockResolvedValueOnce(interviewDetail)
      .mockResolvedValueOnce({
        ...interviewDetail,
        scheduledStartAt: '2026-07-29T11:00:00+08:00',
        version: 1,
      })
    const wrapper = mountEnterprise()
    await flushPromises()

    await findButton(wrapper, '调整排期')?.trigger('click')
    const locationInput = wrapper.get('input[placeholder]')
    await locationInput.setValue('我尚未保存的会议地址')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedReschedule).toHaveBeenCalledWith(
      59001,
      expect.objectContaining({
        version: 0,
        locationDetails: '我尚未保存的会议地址',
      }),
      expect.any(AbortSignal),
    )
    expect(mockedGetEnterprise).toHaveBeenCalledTimes(2)
    expect(
      (wrapper.get('input[placeholder]').element as HTMLInputElement).value,
    ).toBe('我尚未保存的会议地址')
    expect(wrapper.text()).toContain('面试时间尚未到达允许的操作边界')
    wrapper.unmount()
  })

  it('downgrades a write-time 403 to PROFILE-only interview history', async () => {
    mockedTransition.mockRejectedValueOnce(
      new ApiError('写权限已收回', {
        status: 403,
        code: 'AUTH_FORBIDDEN',
      }),
    )
    refreshPermissions.mockImplementationOnce(async () => {
      permissionState.values.delete('ENTERPRISE_JOB_MANAGE')
    })
    const wrapper = mountEnterprise()
    await flushPromises()

    await findButton(wrapper, '取消面试')?.trigger('click')
    await wrapper.get('textarea').setValue('岗位流程调整')
    await findButton(wrapper, '确认操作')?.trigger('click')
    await flushPromises()

    expect(refreshPermissions).toHaveBeenCalledTimes(1)
    expect(replace).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('当前面试历史仍可只读查看')
    expect(wrapper.text()).toContain('当前账号仅可读取历史')
    expect(wrapper.text()).not.toContain('取消面试')
    wrapper.unmount()
  })

  it('fails closed when permission refresh itself fails after a write 403', async () => {
    mockedTransition.mockRejectedValueOnce(
      new ApiError('写权限已收回', {
        status: 403,
        code: 'AUTH_FORBIDDEN',
      }),
    )
    refreshPermissions.mockRejectedValueOnce(new Error('permission API down'))
    const wrapper = mountEnterprise()
    await flushPromises()

    await findButton(wrapper, '取消面试')?.trigger('click')
    await wrapper.get('textarea').setValue('岗位流程调整')
    await findButton(wrapper, '确认操作')?.trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('当前面试历史仍可只读查看')
    expect(wrapper.text()).toContain('权限状态刷新失败')
    expect(wrapper.text()).toContain('当前账号仅可读取历史')
    expect(wrapper.text()).not.toContain('取消面试')
    wrapper.unmount()
  })

  it('accepts a 500-code-point supplementary-plane cancellation reason', async () => {
    const reason = '𠮷'.repeat(500)
    mockedTransition.mockResolvedValue({
      ...interviewDetail,
      status: 'CANCELLED',
      version: 1,
      terminalAt: '2026-07-28T19:00:00+08:00',
    })
    const wrapper = mountEnterprise()
    await flushPromises()

    await findButton(wrapper, '取消面试')?.trigger('click')
    expect(wrapper.get('textarea').attributes('maxlength')).toBeUndefined()
    await wrapper.get('textarea').setValue(reason)
    await findButton(wrapper, '确认操作')?.trigger('click')
    await flushPromises()

    expect(mockedTransition).toHaveBeenCalledWith(
      59001,
      'CANCELLED',
      0,
      reason,
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })
})
