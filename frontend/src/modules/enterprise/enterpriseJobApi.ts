import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  EnterpriseJobCreateRequest,
  EnterpriseJobDetail,
  EnterpriseJobPage,
  EnterpriseJobQuery,
  EnterpriseJobUpdateRequest,
} from '../../types/job'

function buildEnterpriseJobParams(query: EnterpriseJobQuery): URLSearchParams {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
  })
  if (query.keyword) params.set('keyword', query.keyword)
  if (query.status) params.set('status', query.status)
  if (query.employmentType) {
    params.set('employmentType', query.employmentType)
  }
  if (query.city) params.set('city', query.city)
  return params
}

export async function listEnterpriseJobs(
  query: EnterpriseJobQuery,
  signal?: AbortSignal,
): Promise<EnterpriseJobPage> {
  const response = await httpClient.get<ApiSuccessPayload<EnterpriseJobPage>>(
    '/enterprise/jobs',
    {
      ...requestConfig(signal),
      params: buildEnterpriseJobParams(query),
    },
  )
  return response.data.data
}

export async function createEnterpriseJob(
  payload: EnterpriseJobCreateRequest,
  signal?: AbortSignal,
): Promise<EnterpriseJobDetail> {
  const response = await httpClient.post<
    ApiSuccessPayload<EnterpriseJobDetail>
  >('/enterprise/jobs', payload, requestConfig(signal))
  return response.data.data
}

export async function getEnterpriseJob(
  jobId: number,
  signal?: AbortSignal,
): Promise<EnterpriseJobDetail> {
  const response = await httpClient.get<
    ApiSuccessPayload<EnterpriseJobDetail>
  >(`/enterprise/jobs/${jobId}`, requestConfig(signal))
  return response.data.data
}

export async function updateEnterpriseJob(
  jobId: number,
  payload: EnterpriseJobUpdateRequest,
  signal?: AbortSignal,
): Promise<EnterpriseJobDetail> {
  const response = await httpClient.put<
    ApiSuccessPayload<EnterpriseJobDetail>
  >(`/enterprise/jobs/${jobId}`, payload, requestConfig(signal))
  return response.data.data
}

export async function submitEnterpriseJobReview(
  jobId: number,
  version: number,
  signal?: AbortSignal,
): Promise<EnterpriseJobDetail> {
  const response = await httpClient.post<
    ApiSuccessPayload<EnterpriseJobDetail>
  >(
    `/enterprise/jobs/${jobId}/review-submissions`,
    { version },
    requestConfig(signal),
  )
  return response.data.data
}

export async function takeEnterpriseJobOffline(
  jobId: number,
  version: number,
  reason: string | null,
  signal?: AbortSignal,
): Promise<EnterpriseJobDetail> {
  const response = await httpClient.post<
    ApiSuccessPayload<EnterpriseJobDetail>
  >(
    `/enterprise/jobs/${jobId}/offline`,
    { version, reason },
    requestConfig(signal),
  )
  return response.data.data
}

export async function republishEnterpriseJob(
  jobId: number,
  version: number,
  expiresAt: string | null,
  signal?: AbortSignal,
): Promise<EnterpriseJobDetail> {
  const response = await httpClient.post<
    ApiSuccessPayload<EnterpriseJobDetail>
  >(
    `/enterprise/jobs/${jobId}/republish`,
    { version, expiresAt },
    requestConfig(signal),
  )
  return response.data.data
}
