import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import AdminDashboardPage from './AdminDashboardPage.vue'
import ApplicantDashboardPage from './ApplicantDashboardPage.vue'
import EnterpriseDashboardPage from './EnterpriseDashboardPage.vue'
import {
  adminDashboard,
  applicantDashboard,
  applicationTrend,
  enterpriseDashboard,
} from './accountAuxiliaryApi'

vi.mock('./accountAuxiliaryApi', () => ({
  adminDashboard: vi.fn(),
  applicantDashboard: vi.fn(),
  applicationTrend: vi.fn(),
  enterpriseDashboard: vi.fn(),
}))

const mockedAdmin = vi.mocked(adminDashboard)
const mockedApplicant = vi.mocked(applicantDashboard)
const mockedTrend = vi.mocked(applicationTrend)
const mockedEnterprise = vi.mocked(enterpriseDashboard)
const RouterLinkStub = { template: '<a><slot /></a>' }

describe('three role dashboards', () => {
  beforeEach(() => {
    mockedAdmin.mockReset()
    mockedApplicant.mockReset()
    mockedTrend.mockReset()
    mockedEnterprise.mockReset()
  })

  it('renders applicant totals and the zero-filled seven-day trend', async () => {
    mockedApplicant.mockResolvedValue({
      statusCounts: {
        SUBMITTED: 1,
        SCREENING: 0,
        INTERVIEW: 0,
        OFFER: 0,
        REJECTED: 0,
        WITHDRAWN: 0,
      },
      totalApplications: 1,
      thisWeekApplications: 1,
      lastWeekApplications: 0,
      weeklyChangePercent: 0,
      scheduledInterviewCount: 0,
      nextInterview: null,
      offerCount: 0,
      favoriteCount: 2,
      newFavoriteCount7Days: 1,
      recentApplications: [],
      reminders: [],
    })
    mockedTrend.mockResolvedValue([
      { date: '2026-07-27', count: 0 },
      { date: '2026-07-28', count: 1 },
    ])

    const wrapper = mount(ApplicantDashboardPage, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('近 7 日投递趋势')
    expect(wrapper.text()).toContain('2026-07-27')
    expect(wrapper.text()).toContain('0 次投递')
    expect(mockedTrend).toHaveBeenCalledOnce()
  })

  it('renders company-scoped rates from the enterprise endpoint', async () => {
    mockedEnterprise.mockResolvedValue({
      activeJobs: 2,
      totalApplications: 10,
      pendingApplications: 3,
      monthlyInterviews: 4,
      publishRate: 0.5,
      applicationProcessRate: 0.7,
      interviewCompletionRate: 0.8,
      offerRate: 0.25,
      asOf: '2026-07-28T08:00:00Z',
    })

    const wrapper = mount(EnterpriseDashboardPage)
    await flushPromises()

    expect(wrapper.text()).toContain('企业概览')
    expect(wrapper.text()).toContain('25.0%')
  })

  it('renders administrator totals and filled trend points', async () => {
    mockedAdmin.mockResolvedValue({
      totalUsers: 10,
      totalResumes: 8,
      totalJobs: 6,
      totalEnterprises: 4,
      trend: {
        granularity: 'DAY',
        points: [{
          period: '2026-07-28',
          newUsers: 1,
          newJobs: 0,
          newEnterprises: 0,
        }],
      },
      distribution: [
        { type: 'USER', value: 10 },
        { type: 'JOB', value: 6 },
        { type: 'ENTERPRISE', value: 4 },
      ],
    })

    const wrapper = mount(AdminDashboardPage)
    await flushPromises()

    expect(wrapper.text()).toContain('运营总览')
    expect(wrapper.text()).toContain('2026-07-28')
    expect(mockedAdmin).toHaveBeenCalledWith('7_DAYS')
  })
})
