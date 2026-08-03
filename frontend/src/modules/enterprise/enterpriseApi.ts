import { httpClient, requestConfig } from '../../services/httpClient'
import type {
  EnterpriseProfile,
  EnterpriseProfileUpdateRequest,
} from '../../types/enterprise'

export async function getEnterpriseProfile(
  signal?: AbortSignal,
): Promise<EnterpriseProfile> {
  const response = await httpClient.get<EnterpriseProfile>(
    '/enterprise/profile',
    requestConfig(signal),
  )
  return response.data
}

export async function updateEnterpriseProfile(
  payload: EnterpriseProfileUpdateRequest,
  signal?: AbortSignal,
): Promise<EnterpriseProfile> {
  const response = await httpClient.put<EnterpriseProfile>(
    '/enterprise/profile',
    payload,
    requestConfig(signal),
  )
  return response.data
}

export async function submitEnterpriseProfileReview(
  version: number,
  signal?: AbortSignal,
): Promise<EnterpriseProfile> {
  const response = await httpClient.post<EnterpriseProfile>(
    '/enterprise/profile/review-submissions',
    { version },
    requestConfig(signal),
  )
  return response.data
}
