import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import AdminUsersPage from './AdminUsersPage.vue'
import {
  adminUser,
  adminUsers,
  adminUserStatistics,
} from './accountAuxiliaryApi'

vi.mock('./accountAuxiliaryApi', () => ({
  adminUser: vi.fn(),
  adminUsers: vi.fn(),
  adminUserStatistics: vi.fn(),
  updateAdminUserStatus: vi.fn(),
}))

const mockedUser = vi.mocked(adminUser)
const mockedUsers = vi.mocked(adminUsers)
const mockedStatistics = vi.mocked(adminUserStatistics)
const user = {
  id: 1011,
  username: 'application-submitted',
  displayName: 'Demo Applicant',
  status: 'ACTIVE' as const,
  version: 0,
  createdAt: '2026-07-28T07:00:00Z',
  updatedAt: '2026-07-28T07:00:00Z',
}

describe('administrator user page', () => {
  beforeEach(() => {
    mockedUser.mockReset()
    mockedUsers.mockReset()
    mockedStatistics.mockReset()
    mockedUsers.mockResolvedValue({
      items: [user],
      page: 1,
      size: 50,
      total: 1,
    })
    mockedStatistics.mockResolvedValue({
      total: 6,
      active: 5,
      disabled: 1,
      newLast7Days: 2,
    })
    mockedUser.mockResolvedValue(user)
  })

  it('loads statistics and fetches a dedicated minimal detail record', async () => {
    const wrapper = mount(AdminUsersPage)
    await flushPromises()

    expect(wrapper.text()).toContain('账号总数')
    expect(wrapper.text()).toContain('近 7 日新增')
    const detail = wrapper.findAll('button')
      .find((button) => button.text() === '详情')
    await detail?.trigger('click')
    await flushPromises()

    expect(mockedUser).toHaveBeenCalledWith(1011)
    expect(wrapper.text()).toContain('账号详情')
    expect(wrapper.text()).toContain('application-submitted')
  })
})
