import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  getCompany,
  getPublicMajors,
  getPublicSchools,
  getSchoolBlessings,
  listCollectedJobs,
  listFollowedCompanies,
  listCompanies,
  setCompanyFollowed,
  setJobCollected,
} from './portalApi'

const { get, put, remove } = vi.hoisted(() => ({
  get: vi.fn(),
  put: vi.fn(),
  remove: vi.fn(),
}))

vi.mock('../../services/httpClient', () => ({
  httpClient: { get, put, delete: remove },
  requestConfig: (signal?: AbortSignal) => (signal ? { signal } : {}),
}))

function ok<T>(value: T) {
  return Promise.resolve({
    data: { code: 'OK', message: 'Success', data: value, traceId: 'trace' },
  })
}

describe('portal API contracts', () => {
  beforeEach(() => {
    get.mockReset()
    put.mockReset()
    remove.mockReset()
  })

  it('passes company filters and unwraps the page', async () => {
    const page = { items: [], page: 1, size: 20, total: 0 }
    get.mockReturnValue(ok(page))

    await expect(
      listCompanies({
        page: 1,
        size: 20,
        keywords: '智能',
        city: '杭州',
      }),
    ).resolves.toEqual(page)

    expect(get).toHaveBeenCalledWith('/companies', {
      params: {
        page: 1,
        size: 20,
        keywords: '智能',
        city: '杭州',
      },
    })
  })

  it('uses public company detail and protected collection paths', async () => {
    get
      .mockReturnValueOnce(ok({ id: 21, name: '演示企业' }))
      .mockReturnValueOnce(ok({ items: [], page: 1, size: 50, total: 0 }))
    put.mockReturnValue(ok({ targetId: 31, active: true, updatedAt: null }))
    remove.mockReturnValue(ok({ targetId: 21, active: false, updatedAt: null }))

    await getCompany(21)
    await listCollectedJobs({ page: 2, size: 10, city: '杭州', sort: 'SALARY' })
    await setJobCollected(31, true)
    await setCompanyFollowed(21, false)

    expect(get).toHaveBeenNthCalledWith(1, '/companies/21', {})
    expect(get).toHaveBeenNthCalledWith(2, '/applicant/collections/jobs', {
      params: { page: 2, size: 10, city: '杭州', sort: 'SALARY' },
    })
    expect(put).toHaveBeenCalledWith('/applicant/collections/jobs/31')
    expect(remove).toHaveBeenCalledWith('/applicant/follows/companies/21')
  })

  it('uses all public resume-data endpoints and collection query contracts', async () => {
    get.mockReturnValue(ok([]))

    await getPublicSchools()
    await getPublicMajors()
    await getSchoolBlessings()
    await listFollowedCompanies({
      page: 3,
      size: 10,
      employmentType: 'CAMPUS_FULL_TIME',
      companyScale: 4,
    })

    expect(get).toHaveBeenNthCalledWith(1, '/public-data/schools', {})
    expect(get).toHaveBeenNthCalledWith(2, '/public-data/majors', {})
    expect(get).toHaveBeenNthCalledWith(3, '/public-data/school-blessings', {})
    expect(get).toHaveBeenNthCalledWith(4, '/applicant/follows/companies', {
      params: {
        page: 3,
        size: 10,
        employmentType: 'CAMPUS_FULL_TIME',
        companyScale: 4,
      },
    })
  })
})
