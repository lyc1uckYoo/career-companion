import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ApplicantSecurityPage from './ApplicantSecurityPage.vue'
import RegisterPage from './RegisterPage.vue'
import {
  sendPasswordChangeCode,
  sendVerificationCode,
} from './accountAuxiliaryApi'

const { replace } = vi.hoisted(() => ({ replace: vi.fn() }))

vi.mock('vue-router', () => ({
  useRouter: () => ({ replace }),
}))

vi.mock('./accountAuxiliaryApi', () => ({
  changePassword: vi.fn(),
  registerApplicant: vi.fn(),
  registerEnterprise: vi.fn(),
  sendPasswordChangeCode: vi.fn(),
  sendVerificationCode: vi.fn(),
}))

const mockedChangeCode = vi.mocked(sendPasswordChangeCode)
const mockedRegistrationCode = vi.mocked(sendVerificationCode)
const RouterLinkStub = { template: '<a><slot /></a>' }

describe('account registration and security pages', () => {
  beforeEach(() => {
    replace.mockReset()
    mockedChangeCode.mockReset()
    mockedRegistrationCode.mockReset()
  })

  it('shows the explicit local registration code only after delivery', async () => {
    mockedRegistrationCode.mockResolvedValue({
      contactType: 'PHONE',
      maskedTarget: '+********5678',
      expiresInSeconds: 300,
      retryAfterSeconds: 60,
      localCode: '654321',
    })
    const wrapper = mount(RegisterPage, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    const inputs = wrapper.findAll('input')
    await inputs[4].setValue('13900005678')
    const send = wrapper.findAll('button')
      .find((button) => button.text() === '发送验证码')
    await send?.trigger('click')
    await flushPromises()

    expect(mockedRegistrationCode).toHaveBeenCalledWith(
      'USER_REGISTER',
      'PHONE',
      '13900005678',
    )
    expect(wrapper.text()).toContain('本地验证码：654321')
  })

  it('uses the authenticated password-change code endpoint', async () => {
    mockedChangeCode.mockResolvedValue({
      contactType: 'EMAIL',
      maskedTarget: 'd***@example.com',
      expiresInSeconds: 300,
      retryAfterSeconds: 60,
      localCode: '123456',
    })
    const wrapper = mount(ApplicantSecurityPage)
    const send = wrapper.findAll('button')
      .find((button) => button.text() === '发送验证码')
    await send?.trigger('click')
    await flushPromises()

    expect(mockedChangeCode).toHaveBeenCalledOnce()
    expect(wrapper.text()).toContain('仅本次页面内显示')
  })
})
