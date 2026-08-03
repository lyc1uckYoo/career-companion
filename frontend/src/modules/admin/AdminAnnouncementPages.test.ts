import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import AdminAnnouncementDetailPage from './AdminAnnouncementDetailPage.vue'
import AdminAnnouncementEditor from './AdminAnnouncementEditor.vue'
import {
  getAdminAnnouncement,
  publishAdminAnnouncement,
  updateAdminAnnouncement,
  withdrawAdminAnnouncement,
} from './adminAnnouncementApi'
import { announcementDetail } from './adminAnnouncementTestFixtures'

const { route } = vi.hoisted(() => ({
  route: {
    params: { announcementId: '79001' } as Record<string, string>,
  },
}))

vi.mock('vue-router', () => ({
  useRoute: () => route,
}))

vi.mock('./adminAnnouncementApi', () => ({
  getAdminAnnouncement: vi.fn(),
  publishAdminAnnouncement: vi.fn(),
  updateAdminAnnouncement: vi.fn(),
  withdrawAdminAnnouncement: vi.fn(),
}))

const mockedGet = vi.mocked(getAdminAnnouncement)
const mockedPublish = vi.mocked(publishAdminAnnouncement)
const mockedUpdate = vi.mocked(updateAdminAnnouncement)
const mockedWithdraw = vi.mocked(withdrawAdminAnnouncement)
const RouterLinkStub = { template: '<a><slot /></a>' }

function findButton(
  wrapper: ReturnType<typeof mount>,
  text: string,
) {
  return wrapper.findAll('button').find((button) => button.text() === text)
}

function mountDetail() {
  return mount(AdminAnnouncementDetailPage, {
    attachTo: document.body,
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

describe('admin announcement pages', () => {
  beforeEach(() => {
    route.params = { announcementId: '79001' }
    mockedGet.mockReset()
    mockedGet.mockResolvedValue(announcementDetail)
    mockedPublish.mockReset()
    mockedUpdate.mockReset()
    mockedWithdraw.mockReset()
  })

  it('allows 100 supplementary-plane title characters without an HTML code-unit cap', async () => {
    const wrapper = mount(AdminAnnouncementEditor)
    const titleInput = wrapper.get('input')
    expect(titleInput.attributes('maxlength')).toBeUndefined()

    await titleInput.setValue(` ${'𠮷'.repeat(100)} `)
    await wrapper.get('textarea').setValue(' 正文内容 ')
    await wrapper.get('form').trigger('submit')

    expect(wrapper.emitted('submit')?.[0]).toEqual([
      {
        title: '𠮷'.repeat(100),
        content: '正文内容',
        audienceType: 'USER_ALL',
        targetPrincipalId: null,
      },
    ])
  })

  it('reloads a draft conflict while preserving unsaved editor input', async () => {
    mockedUpdate.mockRejectedValueOnce(
      new ApiError('版本冲突', {
        status: 409,
        code: 'ANNOUNCEMENT_VERSION_CONFLICT',
      }),
    )
    mockedGet
      .mockResolvedValueOnce(announcementDetail)
      .mockResolvedValueOnce({
        ...announcementDetail,
        status: 'PUBLISHED',
        version: 1,
        recipientCount: 3,
        publishedAt: '2026-07-28T18:05:00+08:00',
      })
    const wrapper = mountDetail()
    await flushPromises()

    await findButton(wrapper, '编辑草稿')?.trigger('click')
    await wrapper.get('.announcement-form input').setValue('我尚未保存的标题')
    await wrapper.get('form.announcement-form').trigger('submit')
    await flushPromises()

    expect(mockedUpdate).toHaveBeenCalledWith(
      79001,
      {
        title: '我尚未保存的标题',
        content: announcementDetail.content,
        audienceType: 'ALL',
        targetPrincipalId: null,
        version: 0,
      },
      expect.any(AbortSignal),
    )
    expect(mockedGet).toHaveBeenCalledTimes(2)
    expect(
      (
        wrapper.get('.announcement-form input').element as HTMLInputElement
      ).value,
    ).toBe('我尚未保存的标题')
    expect(
      wrapper.get('.announcement-form input').attributes('disabled'),
    ).toBeDefined()
    expect(wrapper.text()).toContain('当前 已发布 · v1')
    wrapper.unmount()
  })

  it('publishes the current version and renders the server recipient count', async () => {
    mockedPublish.mockResolvedValue({
      ...announcementDetail,
      status: 'PUBLISHED',
      version: 1,
      recipientCount: 3,
      publishedAt: '2026-07-28T18:05:00+08:00',
    })
    const wrapper = mountDetail()
    await flushPromises()

    await findButton(wrapper, '发布公告')?.trigger('click')
    await findButton(wrapper, '确认发布')?.trigger('click')
    await flushPromises()

    expect(mockedPublish).toHaveBeenCalledWith(
      79001,
      0,
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('服务端物化 3 条收件记录')
    expect(wrapper.text()).toContain('服务端收件数3')
    wrapper.unmount()
  })

  it('accepts a 500-code-point supplementary-plane withdraw reason', async () => {
    const reason = '𠮷'.repeat(500)
    mockedGet.mockResolvedValue({
      ...announcementDetail,
      status: 'PUBLISHED',
      version: 1,
      recipientCount: 3,
      publishedAt: '2026-07-28T18:05:00+08:00',
    })
    mockedWithdraw.mockResolvedValue({
      ...announcementDetail,
      status: 'WITHDRAWN',
      version: 2,
      recipientCount: 3,
      publishedAt: '2026-07-28T18:05:00+08:00',
      withdrawnAt: '2026-07-28T18:10:00+08:00',
    })
    const wrapper = mountDetail()
    await flushPromises()

    await findButton(wrapper, '撤回公告')?.trigger('click')
    expect(wrapper.get('textarea').attributes('maxlength')).toBeUndefined()
    await wrapper.get('textarea').setValue(reason)
    await findButton(wrapper, '确认撤回')?.trigger('click')
    await flushPromises()

    expect(mockedWithdraw).toHaveBeenCalledWith(
      79001,
      1,
      reason,
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('renders a withdrawn announcement as a read-only terminal state', async () => {
    mockedGet.mockResolvedValue({
      ...announcementDetail,
      status: 'WITHDRAWN',
      version: 2,
      recipientCount: 3,
      publishedAt: '2026-07-28T18:05:00+08:00',
      withdrawnAt: '2026-07-28T18:10:00+08:00',
    })
    const wrapper = mountDetail()
    await flushPromises()

    expect(wrapper.text()).toContain('撤回后为只读终态')
    expect(findButton(wrapper, '编辑草稿')).toBeUndefined()
    expect(findButton(wrapper, '发布公告')).toBeUndefined()
    expect(findButton(wrapper, '撤回公告')).toBeUndefined()
    expect(wrapper.text()).toContain('创建')
    expect(wrapper.text()).toContain('trace-announcement-create')
    wrapper.unmount()
  })
})
