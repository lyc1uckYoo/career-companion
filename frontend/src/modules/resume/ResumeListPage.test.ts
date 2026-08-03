import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ResumeListPage from './ResumeListPage.vue'
import {
  changeResumeStatus,
  deleteResume,
  listResumes,
  setDefaultResume,
} from './resumeApi'

vi.mock('./resumeApi', () => ({
  changeResumeStatus: vi.fn(),
  deleteResume: vi.fn(),
  listResumes: vi.fn(),
  setDefaultResume: vi.fn(),
}))

const mockedList = vi.mocked(listResumes)
const mockedChangeStatus = vi.mocked(changeResumeStatus)
const summary = {
  id: 11,
  title: 'Agent 后端简历',
  description: null,
  status: 'DRAFT' as const,
  defaultResume: false,
  templateCode: 'BASIC_01' as const,
  name: 'Alpha',
  phone: '+8613800000000',
  email: 'alpha@example.com',
  targetPosition: 'AI 应用后端',
  avatarUrl: null,
  completeness: 60,
  version: 3,
  createdAt: '2026-07-27T10:00:00',
  updatedAt: '2026-07-27T11:00:00',
}

describe('ResumeListPage', () => {
  beforeEach(() => {
    vi.mocked(deleteResume).mockReset()
    vi.mocked(setDefaultResume).mockReset()
    mockedChangeStatus.mockReset()
    mockedList.mockReset()
  })

  it('shows an actionable empty state', async () => {
    mockedList.mockResolvedValue({ items: [], page: 1, size: 6, total: 0 })
    const wrapper = mount(ResumeListPage, {
      global: {
        stubs: {
          RouterLink: { template: '<a><slot /></a>' },
        },
      },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('还没有简历')
    expect(wrapper.text()).toContain('创建第一份简历')
  })

  it('uses the current version for a semantic status transition', async () => {
    mockedList.mockResolvedValue({ items: [summary], page: 1, size: 6, total: 1 })
    mockedChangeStatus.mockResolvedValue({ ...summary, status: 'ACTIVE', version: 4 })
    const wrapper = mount(ResumeListPage, {
      global: {
        stubs: {
          RouterLink: { template: '<a><slot /></a>' },
        },
      },
    })
    await flushPromises()

    const activateButton = wrapper
      .findAll('button')
      .find((button) => button.text() === '启用')
    expect(activateButton).toBeDefined()
    await activateButton?.trigger('click')
    await flushPromises()

    expect(mockedChangeStatus).toHaveBeenCalledWith(
      11,
      'ACTIVE',
      3,
      expect.any(AbortSignal),
    )
  })

  it('requires an in-page confirmation before deleting with the current version', async () => {
    mockedList
      .mockResolvedValueOnce({ items: [summary], page: 1, size: 6, total: 1 })
      .mockResolvedValueOnce({ items: [], page: 1, size: 6, total: 0 })
    vi.mocked(deleteResume).mockResolvedValue()
    const wrapper = mount(ResumeListPage, {
      attachTo: document.body,
      global: {
        stubs: {
          RouterLink: { template: '<a><slot /></a>' },
        },
      },
    })
    await flushPromises()

    const deleteButton = wrapper
      .findAll('button')
      .find((button) => button.text() === '删除')
    await deleteButton?.trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('确认删除简历')
    expect(deleteResume).not.toHaveBeenCalled()

    const confirmButton = wrapper
      .findAll('button')
      .find((button) => button.text() === '确认删除')
    expect(document.activeElement).toBe(confirmButton?.element)
    await confirmButton?.trigger('click')
    await flushPromises()

    expect(deleteResume).toHaveBeenCalledWith(
      11,
      3,
      expect.any(AbortSignal),
    )
  })
})
