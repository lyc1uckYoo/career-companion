import { httpClient, requestConfig } from '../../services/httpClient'
import type {
  ApplicantProfile,
  ApplicantProfileUpdateRequest,
} from '../../types/applicant'

export async function getApplicantProfile(signal?: AbortSignal): Promise<ApplicantProfile> {
  const response = await httpClient.get<ApplicantProfile>(
    '/applicant/profile',
    requestConfig(signal),
  )
  return response.data
}
export async function updateApplicantProfile(
  payload: ApplicantProfileUpdateRequest,
  signal?: AbortSignal,
): Promise<ApplicantProfile> {
  const response = await httpClient.put<ApplicantProfile>(
    '/applicant/profile',
    payload,
    requestConfig(signal),
  )
  return response.data
}
