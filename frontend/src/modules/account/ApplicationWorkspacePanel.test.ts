import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ApplicationWorkspacePanel from './ApplicationWorkspacePanel.vue'
import {
  applicationWorkspace,
  updateNote,
} from './accountAuxiliaryApi'

vi.mock('./accountAuxiliaryApi', () => ({
  applicationWorkspace: vi.fn(),
  completeRecap: vi.fn(),
  createNote: vi.fn(),
  deleteNote: vi.fn(),
  updateNote: vi.fn(),
  updateWorkspace: vi.fn(),
}))

const mockedWorkspace = vi.mocked(applicationWorkspace)
const mockedUpdateNote = vi.mocked(updateNote)
const fixture = {
  applicationId: 41001,
  applicationStatus: 'SUBMITTED' as const,
  jobId: 39001,
  jobTitle: 'Java Engineer',
  companyId: 25001,
  companyName: 'Example Company',
  remark: 'follow up',
  reminderAt: null,
  recapOutcome: null,
  recapCompletedAt: null,
  version: 4,
  notes: [{
    id: 43001,
    content: 'original note',
    version: 2,
    createdAt: '2026-07-28T07:00:00Z',
    updatedAt: '2026-07-28T07:00:00Z',
  }],
}

describe('application workspace panel', () => {
  beforeEach(() => {
    mockedWorkspace.mockReset()
    mockedUpdateNote.mockReset()
    mockedWorkspace.mockResolvedValue(fixture)
  })

  it('edits a persisted note with optimistic versioning', async () => {
    mockedUpdateNote.mockResolvedValue({
      ...fixture.notes[0],
      content: 'updated note',
      version: 3,
    })
    const wrapper = mount(ApplicationWorkspacePanel, {
      props: { applicationId: 41001 },
    })
    await flushPromises()

    const edit = wrapper.findAll('button')
      .find((button) => button.text() === '编辑')
    await edit?.trigger('click')
    await wrapper.get('input[aria-label="编辑跟进记录"]')
      .setValue('  updated note  ')
    const save = wrapper.findAll('button')
      .find((button) => button.text() === '保存')
    await save?.trigger('click')
    await flushPromises()

    expect(mockedUpdateNote).toHaveBeenCalledWith(
      41001,
      43001,
      'updated note',
      2,
    )
    expect(wrapper.text()).toContain('updated note')
    expect(wrapper.text()).toContain('跟进记录已更新')
  })
})
