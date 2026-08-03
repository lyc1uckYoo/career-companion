import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  AnnouncementContentPayload,
  AnnouncementDetail,
  AnnouncementPage,
  AnnouncementQuery,
} from '../../types/announcement'

export function buildAnnouncementParams(
  query: AnnouncementQuery,
): URLSearchParams {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
  })
  if (query.status) params.set('status', query.status)
  if (query.audienceType) params.set('audienceType', query.audienceType)
  if (query.keyword) params.set('keyword', query.keyword)
  return params
}

export async function listAdminAnnouncements(
  query: AnnouncementQuery,
  signal?: AbortSignal,
): Promise<AnnouncementPage> {
  const response = await httpClient.get<ApiSuccessPayload<AnnouncementPage>>(
    '/admin/system-announcements',
    {
      ...requestConfig(signal),
      params: buildAnnouncementParams(query),
    },
  )
  return response.data.data
}

export async function getAdminAnnouncement(
  announcementId: number,
  signal?: AbortSignal,
): Promise<AnnouncementDetail> {
  const response = await httpClient.get<ApiSuccessPayload<AnnouncementDetail>>(
    `/admin/system-announcements/${announcementId}`,
    requestConfig(signal),
  )
  return response.data.data
}

export async function createAdminAnnouncement(
  payload: AnnouncementContentPayload,
  signal?: AbortSignal,
): Promise<AnnouncementDetail> {
  const response = await httpClient.post<ApiSuccessPayload<AnnouncementDetail>>(
    '/admin/system-announcements',
    payload,
    requestConfig(signal),
  )
  return response.data.data
}

export async function updateAdminAnnouncement(
  announcementId: number,
  payload: AnnouncementContentPayload & { version: number },
  signal?: AbortSignal,
): Promise<AnnouncementDetail> {
  const response = await httpClient.put<ApiSuccessPayload<AnnouncementDetail>>(
    `/admin/system-announcements/${announcementId}`,
    payload,
    requestConfig(signal),
  )
  return response.data.data
}

export async function publishAdminAnnouncement(
  announcementId: number,
  version: number,
  signal?: AbortSignal,
): Promise<AnnouncementDetail> {
  const response = await httpClient.post<ApiSuccessPayload<AnnouncementDetail>>(
    `/admin/system-announcements/${announcementId}/publish`,
    { version },
    requestConfig(signal),
  )
  return response.data.data
}

export async function withdrawAdminAnnouncement(
  announcementId: number,
  version: number,
  reason: string,
  signal?: AbortSignal,
): Promise<AnnouncementDetail> {
  const response = await httpClient.post<ApiSuccessPayload<AnnouncementDetail>>(
    `/admin/system-announcements/${announcementId}/withdraw`,
    { version, reason },
    requestConfig(signal),
  )
  return response.data.data
}
