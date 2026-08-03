import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../services/httpClient'
import ApplicantProfilePage from './ApplicantProfilePage.vue'
import { getApplicantProfile, updateApplicantProfile } from './applicantApi'

vi.mock('./applicantApi', () => ({
  getApplicantProfile: vi.fn(),
  updateApplicantProfile: vi.fn(),
}))

const mockedGetProfile = vi.mocked(getApplicantProfile)
const mockedUpdateProfile = vi.mocked(updateApplicantProfile)

const profile = {
  principalId: 1,
  username: 'applicant-alpha',
  displayName: 'Alpha',
  avatarUrl: null,
  phone: '+8613800000000',
  email: 'alpha@example.com',
  gender: 'UNSPECIFIED' as const,
  schoolName: null,
  majorName: null,
  educationLevel: null,
  graduationYear: null,
  version: 0,
  createdAt: null,
  updatedAt: null,
}

describe('ApplicantProfilePage', () => {
  beforeEach(() => {
    mockedGetProfile.mockReset()
    mockedUpdateProfile.mockReset()
    mockedGetProfile.mockResolvedValue(profile)
  })

  it('loads and saves the exact profile contract with nullable fields', async () => {
    mockedUpdateProfile.mockResolvedValue({ ...profile, displayName: 'Alpha New', version: 1 })
    const wrapper = mount(ApplicantProfilePage)
    await flushPromises()

    const inputs = wrapper.findAll('input')
    await inputs[1]?.setValue('Alpha New')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mockedUpdateProfile).toHaveBeenCalledWith(
      {
        displayName: 'Alpha New',
        avatarUrl: null,
        phone: '+8613800000000',
        email: 'alpha@example.com',
        gender: 'UNSPECIFIED',
        schoolName: null,
        majorName: null,
        educationLevel: null,
        graduationYear: null,
        version: 0,
      },
      expect.any(AbortSignal),
    )
    expect(wrapper.text()).toContain('资料已保存')
    expect(wrapper.text()).toContain('当前版本：1')
  })

  it('keeps the form visible and reports a version conflict', async () => {
    mockedUpdateProfile.mockRejectedValue(
      new ApiError('conflict', {
        status: 409,
        code: 'PROFILE_VERSION_CONFLICT',
        traceId: 'trace-profile',
      }),
    )
    const wrapper = mount(ApplicantProfilePage)
    await flushPromises()
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('资料已在其他位置更新')
    expect(wrapper.text()).toContain('trace-profile')
    expect(wrapper.find('form').exists()).toBe(true)
  })
})
