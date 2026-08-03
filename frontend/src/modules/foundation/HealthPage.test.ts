import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import HealthPage from './HealthPage.vue'
import { getHealth } from '../../services/healthService'

vi.mock('../../services/healthService', () => ({
  getHealth: vi.fn(),
}))

const mockedGetHealth = vi.mocked(getHealth)

describe('HealthPage', () => {
  beforeEach(() => {
    mockedGetHealth.mockReset()
  })

  it('shows the backend status after loading', async () => {
    mockedGetHealth.mockResolvedValue({
      status: 'UP',
      application: 'career-companion',
    })

    const wrapper = mount(HealthPage)

    expect(wrapper.text()).toContain('正在连接后端')
    await flushPromises()

    expect(wrapper.text()).toContain('后端运行正常')
    expect(wrapper.text()).toContain('UP')
    expect(wrapper.text()).toContain('career-companion')
  })

  it('shows an actionable error when the backend is unavailable', async () => {
    mockedGetHealth.mockRejectedValue(new Error('network unavailable'))

    const wrapper = mount(HealthPage)
    await flushPromises()

    expect(wrapper.text()).toContain('暂时无法连接后端')
    expect(wrapper.get('button').text()).toBe('重新检查')
  })

  it('retries a failed request and recovers', async () => {
    mockedGetHealth
      .mockRejectedValueOnce(new Error('network unavailable'))
      .mockResolvedValueOnce({
        status: 'UP',
        application: 'career-companion',
      })

    const wrapper = mount(HealthPage)
    await flushPromises()
    await wrapper.get('button').trigger('click')
    await flushPromises()

    expect(mockedGetHealth).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('后端运行正常')
  })
})
