import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  ApplicantInterviewQuery,
  EnterpriseInterviewQuery,
  InterviewDetail,
  InterviewPage,
  InterviewReschedulePayload,
  InterviewResponse,
  InterviewSchedulePayload,
  InterviewStatus,
} from '../../types/interview'

export function buildApplicantInterviewParams(
  query: ApplicantInterviewQuery,
): URLSearchParams {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
  })
  if (query.status) params.set('status', query.status)
  if (query.dateFrom) params.set('dateFrom', query.dateFrom)
  if (query.dateTo) params.set('dateTo', query.dateTo)
  return params
}
export function buildEnterpriseInterviewParams(
  query: EnterpriseInterviewQuery,
): URLSearchParams {
  const params = buildApplicantInterviewParams(query)
  if (query.method) params.set('method', query.method)
  if (query.jobId !== undefined) params.set('jobId', String(query.jobId))
  if (query.keyword) params.set('keyword', query.keyword)
  if (query.sort) params.set('sort', query.sort)
  return params
}

export async function listApplicantInterviews(
  query: ApplicantInterviewQuery,
  signal?: AbortSignal,
): Promise<InterviewPage> {
  const response = await httpClient.get<ApiSuccessPayload<InterviewPage>>(
    '/applicant/interviews',
    {
      ...requestConfig(signal),
      params: buildApplicantInterviewParams(query),
    },
  )
  return response.data.data
}

export async function getApplicantInterview(
  interviewId: number,
  signal?: AbortSignal,
): Promise<InterviewDetail> {
  const response = await httpClient.get<ApiSuccessPayload<InterviewDetail>>(
    `/applicant/interviews/${interviewId}`,
    requestConfig(signal),
  )
  return response.data.data
}

export async function respondToApplicantInterview(
  interviewId: number,
  responseValue: Exclude<InterviewResponse, 'PENDING'>,
  version: number,
  reason: string | undefined,
  signal?: AbortSignal,
): Promise<InterviewDetail> {
  const payload =
    responseValue === 'DECLINED' && reason !== undefined
      ? { response: responseValue, version, reason }
      : { response: responseValue, version }
  const response = await httpClient.post<ApiSuccessPayload<InterviewDetail>>(
    `/applicant/interviews/${interviewId}/responses`,
    payload,
    requestConfig(signal),
  )
  return response.data.data
}

export async function scheduleEnterpriseInterview(
  applicationId: number,
  payload: InterviewSchedulePayload,
  signal?: AbortSignal,
): Promise<InterviewDetail> {
  const response = await httpClient.post<ApiSuccessPayload<InterviewDetail>>(
    `/enterprise/applications/${applicationId}/interviews`,
    payload,
    requestConfig(signal),
  )
  return response.data.data
}

export async function listEnterpriseInterviews(
  query: EnterpriseInterviewQuery,
  signal?: AbortSignal,
): Promise<InterviewPage> {
  const response = await httpClient.get<ApiSuccessPayload<InterviewPage>>(
    '/enterprise/interviews',
    {
      ...requestConfig(signal),
      params: buildEnterpriseInterviewParams(query),
    },
  )
  return response.data.data
}

export async function getEnterpriseInterview(
  interviewId: number,
  signal?: AbortSignal,
): Promise<InterviewDetail> {
  const response = await httpClient.get<ApiSuccessPayload<InterviewDetail>>(
    `/enterprise/interviews/${interviewId}`,
    requestConfig(signal),
  )
  return response.data.data
}

export async function rescheduleEnterpriseInterview(
  interviewId: number,
  payload: InterviewReschedulePayload,
  signal?: AbortSignal,
): Promise<InterviewDetail> {
  const response = await httpClient.post<ApiSuccessPayload<InterviewDetail>>(
    `/enterprise/interviews/${interviewId}/reschedules`,
    payload,
    requestConfig(signal),
  )
  return response.data.data
}

export async function transitionEnterpriseInterview(
  interviewId: number,
  targetStatus: Extract<
    InterviewStatus,
    'COMPLETED' | 'CANCELLED' | 'NO_SHOW'
  >,
  version: number,
  reason: string | undefined,
  signal?: AbortSignal,
): Promise<InterviewDetail> {
  const payload =
    targetStatus === 'CANCELLED'
      ? { targetStatus, version, reason }
      : { targetStatus, version }
  const response = await httpClient.post<ApiSuccessPayload<InterviewDetail>>(
    `/enterprise/interviews/${interviewId}/transitions`,
    payload,
    requestConfig(signal),
  )
  return response.data.data
}
