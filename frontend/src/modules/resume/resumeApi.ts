import { httpClient, requestConfig } from '../../services/httpClient'
import type {
  ResumeContentRequest,
  ResumeDetail,
  ResumePage,
  ResumeReplaceRequest,
  ResumeStatus,
  ResumeSummary,
} from '../../types/resume'

export async function listResumes(
  page: number,
  size: number,
  signal?: AbortSignal,
): Promise<ResumePage> {
  const response = await httpClient.get<ResumePage>('/applicant/resumes', {
    ...requestConfig(signal),
    params: { page, size },
  })
  return response.data
}
export async function getResume(id: number, signal?: AbortSignal): Promise<ResumeDetail> {
  const response = await httpClient.get<ResumeDetail>(
    `/applicant/resumes/${id}`,
    requestConfig(signal),
  )
  return response.data
}

export async function createResume(
  payload: ResumeContentRequest,
  signal?: AbortSignal,
): Promise<ResumeDetail> {
  const response = await httpClient.post<ResumeDetail>(
    '/applicant/resumes',
    payload,
    requestConfig(signal),
  )
  return response.data
}

export async function replaceResume(
  id: number,
  payload: ResumeReplaceRequest,
  signal?: AbortSignal,
): Promise<ResumeDetail> {
  const response = await httpClient.put<ResumeDetail>(
    `/applicant/resumes/${id}`,
    payload,
    requestConfig(signal),
  )
  return response.data
}

export async function changeResumeStatus(
  id: number,
  status: ResumeStatus,
  version: number,
  signal?: AbortSignal,
): Promise<ResumeSummary> {
  const response = await httpClient.patch<ResumeSummary>(
    `/applicant/resumes/${id}/status`,
    { status, version },
    requestConfig(signal),
  )
  return response.data
}

export async function setDefaultResume(
  id: number,
  version: number,
  signal?: AbortSignal,
): Promise<ResumeSummary> {
  const response = await httpClient.put<ResumeSummary>(
    `/applicant/resumes/${id}/default`,
    { version },
    requestConfig(signal),
  )
  return response.data
}

export async function deleteResume(
  id: number,
  version: number,
  signal?: AbortSignal,
): Promise<void> {
  await httpClient.delete(`/applicant/resumes/${id}`, {
    ...requestConfig(signal),
    params: { version },
  })
}
