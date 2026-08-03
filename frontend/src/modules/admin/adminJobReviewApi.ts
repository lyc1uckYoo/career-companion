import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  AdminJobReviewDecisionRequest,
  AdminJobReviewDetail,
  AdminJobReviewPage,
  AdminJobReviewQuery,
} from '../../types/job'

export function buildAdminJobReviewParams(
  query: AdminJobReviewQuery,
): URLSearchParams {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
    status: query.status,
  })
  if (query.keyword) params.set('keyword', query.keyword)
  if (query.employmentType) {
    params.set('employmentType', query.employmentType)
  }
  if (query.city) params.set('city', query.city)
  return params
}

export async function listAdminJobReviews(
  query: AdminJobReviewQuery,
  signal?: AbortSignal,
): Promise<AdminJobReviewPage> {
  const response = await httpClient.get<
    ApiSuccessPayload<AdminJobReviewPage>
  >('/admin/job-reviews', {
    ...requestConfig(signal),
    params: buildAdminJobReviewParams(query),
  })
  return response.data.data
}

export async function getAdminJobReview(
  jobId: number,
  signal?: AbortSignal,
): Promise<AdminJobReviewDetail> {
  const response = await httpClient.get<
    ApiSuccessPayload<AdminJobReviewDetail>
  >(`/admin/job-reviews/${jobId}`, requestConfig(signal))
  return response.data.data
}

export async function decideAdminJobReview(
  jobId: number,
  payload: AdminJobReviewDecisionRequest,
  signal?: AbortSignal,
): Promise<AdminJobReviewDetail> {
  const response = await httpClient.post<
    ApiSuccessPayload<AdminJobReviewDetail>
  >(
    `/admin/job-reviews/${jobId}/decisions`,
    payload,
    requestConfig(signal),
  )
  return response.data.data
}
