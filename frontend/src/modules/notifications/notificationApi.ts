import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  NotificationDetail,
  NotificationPage,
  NotificationQuery,
  NotificationReadAllResult,
  NotificationSurface,
  NotificationUnreadCount,
} from '../../types/notification'

function basePath(surface: NotificationSurface): string {
  return `/${surface}/notifications`
}
export function buildNotificationParams(
  query: NotificationQuery,
): URLSearchParams {
  const params = new URLSearchParams({
    page: String(query.page),
    size: String(query.size),
  })
  if (query.readStatus) params.set('readStatus', query.readStatus)
  if (query.category) params.set('category', query.category)
  if (query.dateFrom) params.set('dateFrom', query.dateFrom)
  if (query.dateTo) params.set('dateTo', query.dateTo)
  return params
}

export async function listNotifications(
  surface: NotificationSurface,
  query: NotificationQuery,
  signal?: AbortSignal,
): Promise<NotificationPage> {
  const response = await httpClient.get<ApiSuccessPayload<NotificationPage>>(
    basePath(surface),
    {
      ...requestConfig(signal),
      params: buildNotificationParams(query),
    },
  )
  return response.data.data
}

export async function getUnreadCount(
  surface: NotificationSurface,
  signal?: AbortSignal,
): Promise<NotificationUnreadCount> {
  const response = await httpClient.get<
    ApiSuccessPayload<NotificationUnreadCount>
  >(`${basePath(surface)}/unread-count`, requestConfig(signal))
  return response.data.data
}

export async function getNotification(
  surface: NotificationSurface,
  notificationId: number,
  signal?: AbortSignal,
): Promise<NotificationDetail> {
  const response = await httpClient.get<ApiSuccessPayload<NotificationDetail>>(
    `${basePath(surface)}/${notificationId}`,
    requestConfig(signal),
  )
  return response.data.data
}

export async function readNotification(
  surface: NotificationSurface,
  notificationId: number,
  signal?: AbortSignal,
): Promise<NotificationDetail> {
  const response = await httpClient.post<ApiSuccessPayload<NotificationDetail>>(
    `${basePath(surface)}/${notificationId}/read`,
    undefined,
    requestConfig(signal),
  )
  return response.data.data
}

export async function readAllNotifications(
  surface: NotificationSurface,
  signal?: AbortSignal,
): Promise<NotificationReadAllResult> {
  const response = await httpClient.post<
    ApiSuccessPayload<NotificationReadAllResult>
  >(`${basePath(surface)}/read-all`, undefined, requestConfig(signal))
  return response.data.data
}

export async function archiveNotification(
  surface: NotificationSurface,
  notificationId: number,
  signal?: AbortSignal,
): Promise<NotificationDetail> {
  const response = await httpClient.post<ApiSuccessPayload<NotificationDetail>>(
    `${basePath(surface)}/${notificationId}/archive`,
    undefined,
    requestConfig(signal),
  )
  return response.data.data
}
