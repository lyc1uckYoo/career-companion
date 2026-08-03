import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { getApplicantProfile } from '../applicant/applicantApi'
import ResumeEditorPage from './ResumeEditorPage.vue'
import { createResume, getResume, replaceResume } from './resumeApi'

const replace = vi.fn()

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: {} }),
  useRouter: () => ({ replace }),
}))

vi.mock('../applicant/applicantApi', () => ({
  getApplicantProfile: vi.fn(),
}))

vi.mock('./resumeApi', () => ({
  createResume: vi.fn(),
  getResume: vi.fn(),
  replaceResume: vi.fn(),
}))

const mockedGetProfile = vi.mocked(getApplicantProfile)
const mockedCreate = vi.mocked(createResume)

describe('ResumeEditorPage', () => {
  beforeEach(() => {
    replace.mockReset()
    mockedGetProfile.mockReset()
    mockedCreate.mockReset()
    vi.mocked(getResume).mockReset()
    vi.mocked(replaceResume).mockReset()
    mockedGetProfile.mockResolvedValue({
      principalId: 1,
      username: 'applicant-alpha',
      displayName: 'Alpha',
      avatarUrl: null,
      phone: '+8613800000000',
      email: 'alpha@example.com',
      gender: 'UNSPECIFIED',
      schoolName: null,
      majorName: null,
      educationLevel: null,
      graduationYear: null,
      version: 0,
      createdAt: null,
      updatedAt: null,
    })
  })

  it('creates an exact draft payload without client-owned lifecycle fields', async () => {
    mockedCreate.mockResolvedValue({
      id: 21,
      title: 'AI 应用后端',
      description: null,
      status: 'DRAFT',
      defaultResume: false,
      templateCode: 'BASIC_01',
      name: 'Alpha',
      phone: '+8613800000000',
      email: 'alpha@example.com',
      targetPosition: null,
      avatarUrl: null,
      completeness: 50,
      version: 0,
      createdAt: '2026-07-27T10:00:00',
      updatedAt: '2026-07-27T10:00:00',
      education: [],
      experience: [],
      skills: [{ id: 1, name: 'Spring Boot', sortOrder: 0 }],
    })

    const wrapper = mount(ResumeEditorPage, {
      global: { stubs: ['RouterLink'] },
    })
    await flushPromises()

    const inputs = wrapper.findAll('input')
    await inputs[0]?.setValue('AI 应用后端')
    const addSkillButton = wrapper
      .findAll('button')
      .find((button) => button.text() === '添加技能')
    await addSkillButton?.trigger('click')
    await wrapper.get('.skill-input input').setValue('Spring Boot')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedCreate).toHaveBeenCalledWith(
      {
        title: 'AI 应用后端',
        description: null,
        templateCode: 'BASIC_01',
        name: 'Alpha',
        phone: '+8613800000000',
        email: 'alpha@example.com',
        targetPosition: null,
        avatarUrl: null,
        education: [],
        experience: [],
        skills: [{ name: 'Spring Boot' }],
      },
      expect.any(AbortSignal),
    )
    expect(replace).toHaveBeenCalledWith('/app/resumes/21/preview')
  })
})
