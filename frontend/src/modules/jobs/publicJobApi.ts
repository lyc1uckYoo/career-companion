import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  PublicJobDetail,
  PublicJobPage,
  PublicJobQuery,
  PublicJobSummary,
} from '../../types/job'

export function buildPublicJobSearchParams(
  query: PublicJobQuery,
): URLSearchParams {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    sort: query.sort,
  })
  if (query.keywords) params.set('keywords', query.keywords)
  query.city.forEach((city) => params.append('city', city))
  query.skills.forEach((skill) => params.append('skills', skill))
  if (query.salaryMin !== undefined) {
    params.set('salaryMin', String(query.salaryMin))
  }
  if (query.salaryMax !== undefined) {
    params.set('salaryMax', String(query.salaryMax))
  }
  if (query.education) params.set('education', query.education)
  if (query.company) params.set('company', query.company)
  query.employmentType.forEach((type) =>
    params.append('employmentType', type),
  )
  if (query.experience) params.set('experience', query.experience)
  return params
}

export async function listPublicJobs(
  query: PublicJobQuery,
  signal?: AbortSignal,
): Promise<PublicJobPage> {
  const response = await httpClient.get<ApiSuccessPayload<PublicJobPage>>(
    '/jobs',
    {
      ...requestConfig(signal),
      params: buildPublicJobSearchParams(query),
    },
  )
  return response.data.data
}

export async function getPublicJob(
  jobId: number,
  signal?: AbortSignal,
): Promise<PublicJobDetail> {
  const response = await httpClient.get<ApiSuccessPayload<PublicJobDetail>>(
    `/jobs/${jobId}`,
    requestConfig(signal),
  )
  return response.data.data
}

export async function getRelatedPublicJobs(
  jobId: number,
  signal?: AbortSignal,
): Promise<PublicJobSummary[]> {
  const response = await httpClient.get<ApiSuccessPayload<PublicJobSummary[]>>(
    `/jobs/${jobId}/related`,
    {
      ...requestConfig(signal),
      params: { limit: 4 },
    },
  )
  return response.data.data
}
