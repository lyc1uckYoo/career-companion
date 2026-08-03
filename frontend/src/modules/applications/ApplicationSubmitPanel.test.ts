import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type { ResumeSummary } from '../../types/resume'
import { listResumes } from '../resume/resumeApi'
import ApplicationSubmitPanel from './ApplicationSubmitPanel.vue'
import { submitApplicantApplication } from './applicationApi'
import { applicationDetail } from './applicationTestFixtures'

const { authState, createIdempotencyKey, hasPermission } = vi.hoisted(() => ({
  authState: {
    session: {
      principal: {
        principalId: 1001,
        principalType: 'USER',
        username: 'applicant',
        roles: ['USER'],
      },
    } as {
      principal: {
        principalId: number
        principalType: 'USER' | 'ENTERPRISE' | 'ADMIN'
        username: string
        roles: string[]
      }
    } | null,
  },
  createIdempotencyKey: vi.fn(),
  hasPermission: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ fullPath: '/jobs/39001' }),
}))

vi.mock('../../stores/authStore', () => ({
  authStore: {
    state: authState,
    hasPermission,
  },
}))

vi.mock('../resume/resumeApi', () => ({
  listResumes: vi.fn(),
}))

vi.mock('./applicationApi', async (importOriginal) => {
  const original =
    await importOriginal<typeof import('./applicationApi')>()
  return {
    ...original,
    createApplicationIdempotencyKey: createIdempotencyKey,
    submitApplicantApplication: vi.fn(),
  }
})

const mockedListResumes = vi.mocked(listResumes)
const mockedSubmit = vi.mocked(submitApplicantApplication)

const draftResume: ResumeSummary = {
  id: 18001,
  title: '草稿简历',
  description: null,
  status: 'DRAFT',
  defaultResume: false,
  templateCode: 'BASIC_01',
  name: '候选人甲',
  phone: '+8613800000000',
  email: 'candidate@example.test',
  targetPosition: null,
  avatarUrl: null,
  completeness: 40,
  version: 0,
  createdAt: '2026-07-28T09:00:00Z',
  updatedAt: '2026-07-28T09:00:00Z',
}

const activeResume: ResumeSummary = {
  ...draftResume,
  id: 18002,
  title: '后端求职简历',
  status: 'ACTIVE',
  defaultResume: true,
  targetPosition: 'Java 后端工程师',
  completeness: 100,
}

const RouterLinkStub = {
  template: '<a><slot /></a>',
}

function mountPanel() {
  return mount(ApplicationSubmitPanel, {
    props: { jobId: 39001 },
    global: {
      stubs: { RouterLink: RouterLinkStub },
    },
  })
}

describe('ApplicationSubmitPanel', () => {
  beforeEach(() => {
    authState.session = {
      principal: {
        principalId: 1001,
        principalType: 'USER',
        username: 'applicant',
        roles: ['USER'],
      },
    }
    hasPermission.mockReset()
    hasPermission.mockReturnValue(true)
    createIdempotencyKey.mockReset()
    createIdempotencyKey.mockReturnValue('application:stable-test-key')
    mockedListResumes.mockReset()
    mockedSubmit.mockReset()
    mockedListResumes
      .mockResolvedValueOnce({
        items: [draftResume],
        page: 1,
        size: 20,
        total: 2,
      })
      .mockResolvedValueOnce({
        items: [activeResume],
        page: 2,
        size: 20,
        total: 2,
      })
  })

  it('reads every resume page and only offers ACTIVE resumes', async () => {
    const wrapper = mountPanel()
    await flushPromises()

    expect(mockedListResumes).toHaveBeenCalledTimes(2)
    expect(wrapper.findAll('option')).toHaveLength(1)
    expect(wrapper.text()).toContain('后端求职简历')
    expect(wrapper.text()).not.toContain('草稿简历')
    wrapper.unmount()
  })

  it('reuses one idempotency key across a failed retry', async () => {
    mockedSubmit
      .mockRejectedValueOnce(
        new ApiError('network', {
          status: null,
          code: 'NETWORK_ERROR',
        }),
      )
      .mockResolvedValueOnce(applicationDetail)
    const wrapper = mountPanel()
    await flushPromises()

    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(wrapper.text()).toContain('无法连接服务')

    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(mockedSubmit).toHaveBeenCalledTimes(2)
    expect(mockedSubmit.mock.calls[0]?.[2]).toBe(
      mockedSubmit.mock.calls[1]?.[2],
    )
    expect(mockedSubmit).toHaveBeenLastCalledWith(
      39001,
      18002,
      'application:stable-test-key',
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('投递成功')
    wrapper.unmount()
  })

  it('starts a new idempotent intent after the selected resume changes', async () => {
    const secondActiveResume: ResumeSummary = {
      ...activeResume,
      id: 18003,
      title: 'Agent 求职简历',
      defaultResume: false,
    }
    createIdempotencyKey
      .mockReset()
      .mockReturnValueOnce('application:first-intent')
      .mockReturnValueOnce('application:second-intent')
    mockedListResumes.mockReset()
    mockedListResumes.mockResolvedValueOnce({
      items: [activeResume, secondActiveResume],
      page: 1,
      size: 20,
      total: 2,
    })
    mockedSubmit
      .mockRejectedValueOnce(
        new ApiError('network', {
          status: null,
          code: 'NETWORK_ERROR',
        }),
      )
      .mockResolvedValueOnce(applicationDetail)
    const wrapper = mountPanel()
    await flushPromises()

    await wrapper.get('form').trigger('submit')
    await flushPromises()
    await wrapper.get('select[name="resumeId"]').setValue('18003')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedSubmit.mock.calls[0]?.[2]).toBe('application:first-intent')
    expect(mockedSubmit.mock.calls[1]?.[2]).toBe('application:second-intent')
    wrapper.unmount()
  })

  it('shows a login path without reading private resumes for anonymous users', async () => {
    authState.session = null
    const wrapper = mountPanel()
    await flushPromises()

    expect(wrapper.text()).toContain('登录求职者账号后投递')
    expect(mockedListResumes).not.toHaveBeenCalled()
    wrapper.unmount()
  })
})
