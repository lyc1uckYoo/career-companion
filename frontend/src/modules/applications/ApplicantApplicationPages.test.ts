import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import ApplicantApplicationDetailPage from './ApplicantApplicationDetailPage.vue'
import ApplicantApplicationListPage from './ApplicantApplicationListPage.vue'
import {
  getApplicantApplication,
  listApplicantApplications,
  withdrawApplicantApplication,
} from './applicationApi'
import {
  applicantApplicationSummary,
  applicationDetail,
} from './applicationTestFixtures'

const { route } = vi.hoisted(() => ({
  route: {
    params: { applicationId: '49001' } as Record<string, string>,
  },
}))

vi.mock('vue-router', () => ({
  useRoute: () => route,
}))

vi.mock('./applicationApi', () => ({
  getApplicantApplication: vi.fn(),
  listApplicantApplications: vi.fn(),
  withdrawApplicantApplication: vi.fn(),
}))

const mockedList = vi.mocked(listApplicantApplications)
const mockedGet = vi.mocked(getApplicantApplication)
const mockedWithdraw = vi.mocked(withdrawApplicantApplication)
const RouterLinkStub = {
  template: '<a><slot /></a>',
}

function mountList() {
  return mount(ApplicantApplicationListPage, {
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

function mountDetail() {
  return mount(ApplicantApplicationDetailPage, {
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

describe('applicant application pages', () => {
  beforeEach(() => {
    route.params = { applicationId: '49001' }
    mockedList.mockReset()
    mockedGet.mockReset()
    mockedWithdraw.mockReset()
    mockedList.mockResolvedValue({
      items: [applicantApplicationSummary],
      page: 1,
      size: 20,
      total: 1,
    })
    mockedGet.mockResolvedValue(applicationDetail)
  })

  it('loads and filters the current applicant list', async () => {
    const wrapper = mountList()
    await flushPromises()

    expect(wrapper.text()).toContain('Java 后端工程师')
    expect(wrapper.text()).toContain('已投递')
    await wrapper.get('select[name="status"]').setValue('SUBMITTED')
    await wrapper.get('input[name="keyword"]').setValue('星海')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(mockedList).toHaveBeenLastCalledWith(
      expect.objectContaining({
        status: 'SUBMITTED',
        keyword: '星海',
      }),
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('shows the immutable snapshot and withdraws with the current version', async () => {
    mockedWithdraw.mockResolvedValue({
      ...applicationDetail,
      status: 'WITHDRAWN',
      version: 1,
      terminalAt: '2026-07-28T11:00:00Z',
      timeline: [
        ...applicationDetail.timeline,
        {
          id: 2,
          action: 'WITHDRAW',
          beforeStatus: 'SUBMITTED',
          afterStatus: 'WITHDRAWN',
          beforeVersion: 0,
          afterVersion: 1,
          actorType: 'USER',
          reason: '已接受其他机会',
          occurredAt: '2026-07-28T11:00:00Z',
        },
      ],
    })
    const wrapper = mountDetail()
    await flushPromises()

    expect(wrapper.text()).toContain('投递时快照')
    expect(wrapper.text()).toContain('示例大学')
    expect(wrapper.text()).toContain('仅展示主体类型')
    expect(wrapper.text()).not.toContain('principalId')
    await findButton(wrapper, '撤回投递')?.trigger('click')
    await wrapper
      .get('textarea[name="withdrawReason"]')
      .setValue('  已接受其他机会  ')
    await findButton(wrapper, '确认撤回')?.trigger('click')
    await flushPromises()

    expect(mockedWithdraw).toHaveBeenCalledWith(
      49001,
      0,
      '已接受其他机会',
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('投递已撤回')
    expect(findButton(wrapper, '撤回投递')).toBeUndefined()
    wrapper.unmount()
  })

  it('refreshes a version conflict without discarding the entered reason', async () => {
    mockedWithdraw.mockRejectedValueOnce(
      new ApiError('conflict', {
        status: 409,
        code: 'APPLICATION_VERSION_CONFLICT',
        traceId: 'trace-version',
      }),
    )
    const wrapper = mountDetail()
    await flushPromises()
    await findButton(wrapper, '撤回投递')?.trigger('click')
    await wrapper
      .get('textarea[name="withdrawReason"]')
      .setValue('需要重新考虑')
    await findButton(wrapper, '确认撤回')?.trigger('click')
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledTimes(2)
    expect(wrapper.get('textarea[name="withdrawReason"]').element).toHaveProperty(
      'value',
      '需要重新考虑',
    )
    expect(wrapper.text()).toContain('trace-version')
    wrapper.unmount()
  })
})
