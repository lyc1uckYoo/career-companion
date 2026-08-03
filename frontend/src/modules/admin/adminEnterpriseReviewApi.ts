import { httpClient, requestConfig } from '../../services/httpClient'
import type {
  AdminEnterpriseReviewDecisionRequest,
  AdminEnterpriseReviewDetail,
  AdminEnterpriseReviewPage,
  AdminEnterpriseReviewQuery,
} from '../../types/enterprise'

export async function listAdminEnterpriseReviews(
  query: AdminEnterpriseReviewQuery,
  signal?: AbortSignal,
): Promise<AdminEnterpriseReviewPage> {
  const response = await httpClient.get<AdminEnterpriseReviewPage>(
    '/admin/enterprise-reviews',
    {
      ...requestConfig(signal),
      params: query,
    },
  )
  return response.data
}

export async function getAdminEnterpriseReview(
  companyId: number,
  signal?: AbortSignal,
): Promise<AdminEnterpriseReviewDetail> {
  const response = await httpClient.get<AdminEnterpriseReviewDetail>(
    `/admin/enterprise-reviews/${companyId}`,
    requestConfig(signal),
  )
  return response.data
}

export async function decideAdminEnterpriseReview(
  companyId: number,
  payload: AdminEnterpriseReviewDecisionRequest,
  signal?: AbortSignal,
): Promise<AdminEnterpriseReviewDetail> {
  const response = await httpClient.post<AdminEnterpriseReviewDetail>(
    `/admin/enterprise-reviews/${companyId}/decisions`,
    payload,
    requestConfig(signal),
  )
  return response.data
}
