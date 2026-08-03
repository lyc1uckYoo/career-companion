import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  ApplicantApplicationPage,
  ApplicantApplicationQuery,
  ApplicationDetail,
  EnterpriseApplicationPage,
  EnterpriseApplicationQuery,
  EnterpriseApplicationTargetStatus,
} from '../../types/application'

export function buildApplicantApplicationParams(
  query: ApplicantApplicationQuery,
): URLSearchParams {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
  })
  if (query.status) params.set('status', query.status)
  if (query.keyword) params.set('keyword', query.keyword)
  return params
}

export function buildEnterpriseApplicationParams(
  query: EnterpriseApplicationQuery,
): URLSearchParams {
  const params = buildApplicantApplicationParams(query)
  if (query.jobId !== undefined) {
    params.set('jobId', String(query.jobId))
  }
  return params
}

export function createApplicationIdempotencyKey(): string {
  const randomId = globalThis.crypto?.randomUUID?.()
  if (randomId) return `application:${randomId}`
  const fallback = `${Date.now().toString(36)}-${Math.random()
    .toString(36)
    .slice(2)}`
  return `application:${fallback}`.slice(0, 64)
}

export async function submitApplicantApplication(
  jobId: number,
  resumeId: number,
  idempotencyKey: string,
  signal?: AbortSignal,
): Promise<ApplicationDetail> {
  const response = await httpClient.post<ApiSuccessPayload<ApplicationDetail>>(
    '/applicant/applications',
    { jobId, resumeId },
    {
      ...requestConfig(signal),
      headers: { 'Idempotency-Key': idempotencyKey },
    },
  )
  return response.data.data
}

export async function listApplicantApplications(
  query: ApplicantApplicationQuery,
  signal?: AbortSignal,
): Promise<ApplicantApplicationPage> {
  const response = await httpClient.get<
    ApiSuccessPayload<ApplicantApplicationPage>
  >('/applicant/applications', {
    ...requestConfig(signal),
    params: buildApplicantApplicationParams(query),
  })
  return response.data.data
}

export async function getApplicantApplication(
  applicationId: number,
  signal?: AbortSignal,
): Promise<ApplicationDetail> {
  const response = await httpClient.get<ApiSuccessPayload<ApplicationDetail>>(
    `/applicant/applications/${applicationId}`,
    requestConfig(signal),
  )
  return response.data.data
}

export async function withdrawApplicantApplication(
  applicationId: number,
  version: number,
  reason: string | null,
  signal?: AbortSignal,
): Promise<ApplicationDetail> {
  const response = await httpClient.post<ApiSuccessPayload<ApplicationDetail>>(
    `/applicant/applications/${applicationId}/withdraw`,
    { version, reason },
    requestConfig(signal),
  )
  return response.data.data
}

export async function listEnterpriseApplications(
  query: EnterpriseApplicationQuery,
  signal?: AbortSignal,
): Promise<EnterpriseApplicationPage> {
  const response = await httpClient.get<
    ApiSuccessPayload<EnterpriseApplicationPage>
  >('/enterprise/applications', {
    ...requestConfig(signal),
    params: buildEnterpriseApplicationParams(query),
  })
  return response.data.data
}

export async function getEnterpriseApplication(
  applicationId: number,
  signal?: AbortSignal,
): Promise<ApplicationDetail> {
  const response = await httpClient.get<ApiSuccessPayload<ApplicationDetail>>(
    `/enterprise/applications/${applicationId}`,
    requestConfig(signal),
  )
  return response.data.data
}

export async function transitionEnterpriseApplication(
  applicationId: number,
  targetStatus: EnterpriseApplicationTargetStatus,
  version: number,
  reason: string | null,
  signal?: AbortSignal,
): Promise<ApplicationDetail> {
  const response = await httpClient.post<ApiSuccessPayload<ApplicationDetail>>(
    `/enterprise/applications/${applicationId}/transitions`,
    { targetStatus, version, reason },
    requestConfig(signal),
  )
  return response.data.data
}
