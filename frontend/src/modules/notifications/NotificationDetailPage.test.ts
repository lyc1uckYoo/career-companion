import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type { NotificationDetail } from '../../types/notification'
import NotificationDetailPage from './NotificationDetailPage.vue'
import {
  archiveNotification,
  getNotification,
  getUnreadCount,
  readNotification,
} from './notificationApi'

const { route, replace, hasPermission } = vi.hoisted(() => ({
  route: {
    params: { notificationId: '69001' } as Record<string, string>,
  },
  replace: vi.fn(),
  hasPermission: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => route,
  useRouter: () => ({ replace }),
}))

vi.mock('../../stores/authStore', () => ({
  authStore: { hasPermission },
}))

vi.mock('./notificationApi', () => ({
  archiveNotification: vi.fn(),
  getNotification: vi.fn(),
  getUnreadCount: vi.fn(),
  readNotification: vi.fn(),
}))

const notificationDetail: NotificationDetail = {
  id: 69001,
  category: 'INTERVIEW',
  type: 'INTERVIEW_SCHEDULED',
  title: '面试已安排',
  content: '请按时参加第一轮面试。',
  actionKind: 'INTERVIEW_DETAIL',
  actionResourceId: 59001,
  readAt: null,
  archivedAt: null,
  withdrawnAt: null,
  createdAt: '2026-07-28T18:00:00+08:00',
}

const mockedGet = vi.mocked(getNotification)
const mockedUnread = vi.mocked(getUnreadCount)
const mockedRead = vi.mocked(readNotification)
const mockedArchive = vi.mocked(archiveNotification)
const RouterLinkStub = {
  props: ['to'],
  template: '<a><slot /></a>',
}

function findButton(
  wrapper: ReturnType<typeof mount>,
  text: string,
) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

describe('notification detail page', () => {
  beforeEach(() => {
    route.params = { notificationId: '69001' }
    replace.mockReset()
    replace.mockResolvedValue(undefined)
    hasPermission.mockReset()
    hasPermission.mockReturnValue(true)
    mockedGet.mockReset()
    mockedGet.mockResolvedValue(notificationDetail)
    mockedUnread.mockReset()
    mockedUnread.mockResolvedValue({ unreadCount: 1 })
    mockedRead.mockReset()
    mockedRead.mockResolvedValue({
      ...notificationDetail,
      readAt: '2026-07-28T18:01:00+08:00',
    })
    mockedArchive.mockReset()
    mockedArchive.mockResolvedValue({
      ...notificationDetail,
      archivedAt: '2026-07-28T18:02:00+08:00',
    })
  })

  it('does not mark a notification read until the explicit action is clicked', async () => {
    const wrapper = mount(NotificationDetailPage, {
      props: { surface: 'applicant' },
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()

    expect(mockedGet).toHaveBeenCalledWith(
      'applicant',
      69001,
      expect.any(AbortSignal),
    )
    expect(mockedRead).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('未读数 1')

    await findButton(wrapper, '标记已读')?.trigger('click')
    await flushPromises()

    expect(mockedRead).toHaveBeenCalledWith(
      'applicant',
      69001,
      expect.any(AbortSignal),
    )
    expect(mockedUnread).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('首次已读时间由服务端保留')
    wrapper.unmount()
  })

  it('does not expose an enterprise application action without JOB permission', async () => {
    hasPermission.mockReturnValue(false)
    mockedGet.mockResolvedValue({
      ...notificationDetail,
      category: 'APPLICATION',
      type: 'NEW_APPLICATION',
      actionKind: 'APPLICATION_DETAIL',
      actionResourceId: 49001,
    })
    const wrapper = mount(NotificationDetailPage, {
      props: { surface: 'enterprise' },
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('关联投递暂不可访问')
    expect(wrapper.text()).not.toContain('查看关联业务')
    wrapper.unmount()
  })

  it('archives explicitly, refreshes unread count and blocks duplicate submission', async () => {
    let resolveArchive:
      | ((value: NotificationDetail) => void)
      | undefined
    mockedArchive.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveArchive = resolve
        }),
    )
    const wrapper = mount(NotificationDetailPage, {
      props: { surface: 'applicant' },
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()

    const archiveButton = findButton(wrapper, '归档通知')
    await Promise.all([
      archiveButton?.trigger('click'),
      archiveButton?.trigger('click'),
    ])
    expect(mockedArchive).toHaveBeenCalledTimes(1)

    resolveArchive?.({
      ...notificationDetail,
      archivedAt: '2026-07-28T18:02:00+08:00',
    })
    await flushPromises()
    expect(mockedArchive).toHaveBeenCalledWith(
      'applicant',
      69001,
      expect.any(AbortSignal),
    )
    expect(mockedUnread).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('通知已归档')
    expect(wrapper.text()).toContain('已归档（再次确认）')
    wrapper.unmount()
  })

  it('returns withdrawn or unavailable notification IDs to the owning list', async () => {
    mockedGet.mockRejectedValueOnce(
      new ApiError('not found', {
        status: 404,
        code: 'RESOURCE_NOT_FOUND',
      }),
    )
    const wrapper = mount(NotificationDetailPage, {
      props: { surface: 'enterprise' },
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()

    expect(replace).toHaveBeenCalledWith({
      path: '/enterprise/notifications',
      query: { notice: 'unavailable' },
    })
    expect(wrapper.text()).not.toContain(notificationDetail.content)
    wrapper.unmount()
  })
})
