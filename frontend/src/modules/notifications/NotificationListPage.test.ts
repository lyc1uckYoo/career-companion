import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import type {
  NotificationPage,
  NotificationSummary,
} from '../../types/notification'
import NotificationListPage from './NotificationListPage.vue'
import {
  getUnreadCount,
  listNotifications,
  readAllNotifications,
} from './notificationApi'

const { route } = vi.hoisted(() => ({
  route: { query: {} as Record<string, string> },
}))

vi.mock('vue-router', () => ({
  useRoute: () => route,
}))

vi.mock('./notificationApi', () => ({
  getUnreadCount: vi.fn(),
  listNotifications: vi.fn(),
  readAllNotifications: vi.fn(),
}))

const summary: NotificationSummary = {
  id: 69001,
  category: 'INTERVIEW',
  type: 'INTERVIEW_SCHEDULED',
  title: '面试已安排',
  contentExcerpt: '请按时参加第一轮面试。',
  actionKind: 'INTERVIEW_DETAIL',
  actionResourceId: 59001,
  readAt: null,
  archivedAt: null,
  withdrawnAt: null,
  createdAt: '2026-07-28T18:00:00+08:00',
}

const pageWithItem: NotificationPage = {
  items: [summary],
  page: 1,
  size: 20,
  total: 1,
}

const mockedList = vi.mocked(listNotifications)
const mockedUnread = vi.mocked(getUnreadCount)
const mockedReadAll = vi.mocked(readAllNotifications)
const RouterLinkStub = { template: '<a><slot /></a>' }

function mountList(surface: 'applicant' | 'enterprise' = 'applicant') {
  return mount(NotificationListPage, {
    props: { surface },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

function findButton(
  wrapper: ReturnType<typeof mountList>,
  text: string,
) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

describe('notification list page', () => {
  beforeEach(() => {
    route.query = {}
    mockedList.mockReset()
    mockedList.mockResolvedValue(pageWithItem)
    mockedUnread.mockReset()
    mockedUnread.mockResolvedValue({ unreadCount: 2 })
    mockedReadAll.mockReset()
    mockedReadAll.mockResolvedValue({ updatedCount: 0 })
  })

  it('sends half-open filters and refreshes list plus unread count after read-all', async () => {
    mockedUnread
      .mockResolvedValueOnce({ unreadCount: 2 })
      .mockResolvedValueOnce({ unreadCount: 2 })
      .mockResolvedValue({ unreadCount: 0 })
    let resolveReadAll:
      | ((value: { updatedCount: number }) => void)
      | undefined
    mockedReadAll.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          resolveReadAll = resolve
        }),
    )
    const wrapper = mountList('applicant')
    await flushPromises()

    const selects = wrapper.findAll('select')
    await selects[0]?.setValue('UNREAD')
    await selects[1]?.setValue('SYSTEM')
    const dates = wrapper.findAll('input[type="datetime-local"]')
    await dates[0]?.setValue('2026-07-29T10:00')
    await dates[1]?.setValue('2026-07-30T10:00')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedList).toHaveBeenLastCalledWith(
      'applicant',
      {
        page: 1,
        size: 20,
        readStatus: 'UNREAD',
        category: 'SYSTEM',
        dateFrom: '2026-07-29T10:00:00+08:00',
        dateTo: '2026-07-30T10:00:00+08:00',
      },
      expect.any(AbortSignal),
    )

    const readAllButton = findButton(wrapper, '全部标记已读')
    await Promise.all([
      readAllButton?.trigger('click'),
      readAllButton?.trigger('click'),
    ])
    expect(mockedReadAll).toHaveBeenCalledTimes(1)
    resolveReadAll?.({ updatedCount: 2 })
    await flushPromises()

    expect(mockedList).toHaveBeenCalledTimes(3)
    expect(mockedUnread).toHaveBeenCalledTimes(3)
    expect(wrapper.text()).toContain('已将 2 条通知标记为已读')
    expect(wrapper.text()).toContain('未读 0')
    wrapper.unmount()
  })

  it('ignores an older list response after a newer filter finishes', async () => {
    let resolveFirst: ((value: NotificationPage) => void) | undefined
    mockedList
      .mockImplementationOnce(
        () =>
          new Promise((resolve) => {
            resolveFirst = resolve
          }),
      )
      .mockResolvedValueOnce({
        items: [],
        page: 1,
        size: 20,
        total: 0,
      })
    const wrapper = mountList('enterprise')
    await wrapper.findAll('select')[0]?.setValue('READ')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(wrapper.text()).toContain('没有符合条件的通知')

    resolveFirst?.(pageWithItem)
    await flushPromises()
    expect(wrapper.text()).toContain('没有符合条件的通知')
    expect(wrapper.text()).not.toContain(summary.title)
    wrapper.unmount()
  })

  it('renders a forbidden list without leaking notification rows', async () => {
    mockedList.mockRejectedValueOnce(
      new ApiError('forbidden', {
        status: 403,
        code: 'AUTH_FORBIDDEN',
      }),
    )
    const wrapper = mountList('enterprise')
    await flushPromises()

    expect(wrapper.text()).toContain('没有当前通知中心访问权限')
    expect(wrapper.text()).not.toContain(summary.title)
    wrapper.unmount()
  })
})
