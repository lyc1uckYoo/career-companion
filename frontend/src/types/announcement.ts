export type AnnouncementStatus = 'DRAFT' | 'PUBLISHED' | 'WITHDRAWN'
export type AnnouncementAudienceType =
  | 'USER_ALL'
  | 'ENTERPRISE_ALL'
  | 'ALL'
  | 'USER_ONE'
  | 'ENTERPRISE_ONE'
export type AnnouncementAction = 'CREATE' | 'UPDATE' | 'PUBLISH' | 'WITHDRAW'

export const announcementStatusLabels: Record<AnnouncementStatus, string> = {
  DRAFT: '草稿',
  PUBLISHED: '已发布',
  WITHDRAWN: '已撤回',
}

export const announcementAudienceLabels: Record<
  AnnouncementAudienceType,
  string
> = {
  USER_ALL: '全部求职者',
  ENTERPRISE_ALL: '全部企业账号',
  ALL: '全部求职者与企业',
  USER_ONE: '定向求职者',
  ENTERPRISE_ONE: '定向企业账号',
}

export const announcementActionLabels: Record<AnnouncementAction, string> = {
  CREATE: '创建',
  UPDATE: '修改',
  PUBLISH: '发布',
  WITHDRAW: '撤回',
}

export interface AnnouncementSummary {
  id: number
  title: string
  contentExcerpt: string
  audienceType: AnnouncementAudienceType
  targetPrincipalId: number | null
  status: AnnouncementStatus
  version: number
  createdBy: number
  recipientCount: number
  createdAt: string
  updatedAt: string
  publishedAt: string | null
  withdrawnAt: string | null
}

export interface AnnouncementEvent {
  id: number
  action: AnnouncementAction
  beforeStatus: AnnouncementStatus | null
  afterStatus: AnnouncementStatus
  beforeVersion: number | null
  afterVersion: number
  contentHash: string
  audienceType: AnnouncementAudienceType
  targetPrincipalId: number | null
  actorType: 'ADMIN'
  actorId: number
  reason: string | null
  occurredAt: string
  traceId: string
}

export interface AnnouncementDetail
  extends Omit<AnnouncementSummary, 'contentExcerpt'> {
  content: string
  events: AnnouncementEvent[]
}

export interface AnnouncementPage {
  items: AnnouncementSummary[]
  page: number
  size: number
  total: number
}

export interface AnnouncementQuery {
  page: number
  size: number
  status?: AnnouncementStatus
  audienceType?: AnnouncementAudienceType
  keyword?: string
}

export interface AnnouncementContentPayload {
  title: string
  content: string
  audienceType: AnnouncementAudienceType
  targetPrincipalId: number | null
}
