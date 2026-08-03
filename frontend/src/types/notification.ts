export type NotificationSurface = 'applicant' | 'enterprise'
export type NotificationReadStatus = 'READ' | 'UNREAD'
export type NotificationCategory =
  | 'APPLICATION'
  | 'INTERVIEW'
  | 'COMMUNITY'
  | 'SYSTEM'
export type NotificationActionKind =
  | 'APPLICATION_DETAIL'
  | 'INTERVIEW_DETAIL'
  | 'COMMUNITY_POST'
  | 'NONE'

export type NotificationType =
  | 'NEW_APPLICATION'
  | 'APPLICATION_SCREENING'
  | 'APPLICATION_INTERVIEW_STAGE'
  | 'APPLICATION_OFFER'
  | 'APPLICATION_REJECTED'
  | 'APPLICATION_WITHDRAWN'
  | 'INTERVIEW_SCHEDULED'
  | 'INTERVIEW_RESCHEDULED'
  | 'INTERVIEW_CONFIRMED'
  | 'INTERVIEW_DECLINED'
  | 'INTERVIEW_COMPLETED'
  | 'INTERVIEW_CANCELLED'
  | 'INTERVIEW_NO_SHOW'
  | 'INTERVIEW_AUTO_CANCELLED'
  | 'COMMUNITY_POST_LIKED'
  | 'COMMUNITY_POST_COMMENTED'
  | 'COMMUNITY_USER_FOLLOWED'
  | 'SYSTEM_ANNOUNCEMENT'

export const notificationCategoryLabels: Record<
  NotificationCategory,
  string
> = {
  APPLICATION: '投递进度',
  INTERVIEW: '面试安排',
  COMMUNITY: '社区互动',
  SYSTEM: '系统公告',
}
export const notificationTypeLabels: Record<NotificationType, string> = {
  NEW_APPLICATION: '收到新投递',
  APPLICATION_SCREENING: '进入筛选',
  APPLICATION_INTERVIEW_STAGE: '进入面试阶段',
  APPLICATION_OFFER: '收到 Offer',
  APPLICATION_REJECTED: '投递已拒绝',
  APPLICATION_WITHDRAWN: '求职者已撤回',
  INTERVIEW_SCHEDULED: '面试已安排',
  INTERVIEW_RESCHEDULED: '面试已改期',
  INTERVIEW_CONFIRMED: '面试已确认',
  INTERVIEW_DECLINED: '面试已拒绝',
  INTERVIEW_COMPLETED: '面试已完成',
  INTERVIEW_CANCELLED: '面试已取消',
  INTERVIEW_NO_SHOW: '面试未到场',
  INTERVIEW_AUTO_CANCELLED: '面试已自动取消',
  COMMUNITY_POST_LIKED: '帖子获赞',
  COMMUNITY_POST_COMMENTED: '帖子评论',
  COMMUNITY_USER_FOLLOWED: '新增关注',
  SYSTEM_ANNOUNCEMENT: '系统公告',
}

export interface NotificationSummary {
  id: number
  category: NotificationCategory
  type: NotificationType
  title: string
  contentExcerpt: string
  actionKind: NotificationActionKind
  actionResourceId: number | null
  readAt: string | null
  archivedAt: string | null
  withdrawnAt: string | null
  createdAt: string
}

export interface NotificationDetail {
  id: number
  category: NotificationCategory
  type: NotificationType
  title: string
  content: string
  actionKind: NotificationActionKind
  actionResourceId: number | null
  readAt: string | null
  archivedAt: string | null
  withdrawnAt: string | null
  createdAt: string
}

export interface NotificationPage {
  items: NotificationSummary[]
  page: number
  size: number
  total: number
}

export interface NotificationQuery {
  page: number
  size: number
  readStatus?: NotificationReadStatus
  category?: NotificationCategory
  dateFrom?: string
  dateTo?: string
}

export interface NotificationUnreadCount {
  unreadCount: number
}

export interface NotificationReadAllResult {
  updatedCount: number
}
