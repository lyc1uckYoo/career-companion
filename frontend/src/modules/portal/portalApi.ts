import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type { PublicJobSummary } from '../../types/job'
import type {
  CollectedJob,
  CompanyDetail,
  CompanySummary,
  FollowedCompany,
  PortalPage,
  PortalStats,
  PublicMajorGroup,
  PublicSchool,
  RelationStatus,
  Testimonial,
} from '../../types/portal'

async function data<T>(
  promise: ReturnType<typeof httpClient.get<ApiSuccessPayload<T>>>,
): Promise<T> {
  return (await promise).data.data
}

export function listCompanies(
  params: {
    page: number
    size: number
    keywords?: string
    industry?: string
    city?: string
  },
  signal?: AbortSignal,
): Promise<PortalPage<CompanySummary>> {
  return data(httpClient.get('/companies', { ...requestConfig(signal), params }))
}

export function getCompany(
  companyId: number,
  signal?: AbortSignal,
): Promise<CompanyDetail> {
  return data(httpClient.get(`/companies/${companyId}`, requestConfig(signal)))
}

export function getSimilarCompanies(
  companyId: number,
  signal?: AbortSignal,
): Promise<CompanySummary[]> {
  return data(
    httpClient.get(`/companies/${companyId}/similar`, {
      ...requestConfig(signal),
      params: { limit: 4 },
    }),
  )
}

export function getHomeJobs(signal?: AbortSignal): Promise<PublicJobSummary[]> {
  return data(
    httpClient.get('/public/home/jobs', {
      ...requestConfig(signal),
      params: { tab: 'HOT', size: 6 },
    }),
  )
}

export function getHomeCompanies(
  signal?: AbortSignal,
): Promise<CompanySummary[]> {
  return data(
    httpClient.get('/public/home/companies', {
      ...requestConfig(signal),
      params: { size: 6 },
    }),
  )
}

export function getHomeStats(signal?: AbortSignal): Promise<PortalStats> {
  return data(httpClient.get('/public/home/stats', requestConfig(signal)))
}

export function getTestimonials(
  signal?: AbortSignal,
): Promise<Testimonial[]> {
  return data(
    httpClient.get('/public/home/testimonials', requestConfig(signal)),
  )
}

export function getPublicSchools(signal?: AbortSignal): Promise<PublicSchool[]> {
  return data(httpClient.get('/public-data/schools', requestConfig(signal)))
}

export function getPublicMajors(
  signal?: AbortSignal,
): Promise<PublicMajorGroup[]> {
  return data(httpClient.get('/public-data/majors', requestConfig(signal)))
}

export function getSchoolBlessings(signal?: AbortSignal): Promise<string[]> {
  return data(
    httpClient.get('/public-data/school-blessings', requestConfig(signal)),
  )
}

export function getJobCollectionStatus(
  jobId: number,
): Promise<RelationStatus> {
  return data(httpClient.get(`/applicant/collections/jobs/${jobId}`))
}

export function setJobCollected(
  jobId: number,
  active: boolean,
): Promise<RelationStatus> {
  return data(
    active
      ? httpClient.put(`/applicant/collections/jobs/${jobId}`)
      : httpClient.delete(`/applicant/collections/jobs/${jobId}`),
  )
}

export function getCompanyFollowStatus(
  companyId: number,
): Promise<RelationStatus> {
  return data(httpClient.get(`/applicant/follows/companies/${companyId}`))
}

export function setCompanyFollowed(
  companyId: number,
  active: boolean,
): Promise<RelationStatus> {
  return data(
    active
      ? httpClient.put(`/applicant/follows/companies/${companyId}`)
      : httpClient.delete(`/applicant/follows/companies/${companyId}`),
  )
}

export function listCollectedJobs(
  params: {
    page: number
    size: number
    city?: string
    employmentType?: string
    companyScale?: number
    sort?: 'COLLECTED_AT' | 'SALARY' | 'DEADLINE'
  },
  signal?: AbortSignal,
): Promise<PortalPage<CollectedJob>> {
  return data(
    httpClient.get('/applicant/collections/jobs', {
      ...requestConfig(signal),
      params,
    }),
  )
}

export function listFollowedCompanies(
  params: {
    page: number
    size: number
    city?: string
    employmentType?: string
    companyScale?: number
  },
  signal?: AbortSignal,
): Promise<PortalPage<FollowedCompany>> {
  return data(
    httpClient.get('/applicant/follows/companies', {
      ...requestConfig(signal),
      params,
    }),
  )
}
