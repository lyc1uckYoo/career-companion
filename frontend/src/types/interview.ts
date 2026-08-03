export type InterviewStatus =
  | 'SCHEDULED'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'NO_SHOW'

export type InterviewResponse = 'PENDING' | 'CONFIRMED' | 'DECLINED'
export type InterviewMethod = 'ONLINE' | 'OFFLINE'
export type InterviewSort = 'TIME_ASC' | 'TIME_DESC'
export type InterviewActorType = 'USER' | 'ENTERPRISE' | 'SYSTEM'
export type InterviewAction =
  | 'SCHEDULE'
  | 'RESCHEDULE'
  | 'CONFIRM'
  | 'DECLINE'
  | 'COMPLETE'
  | 'CANCEL'
  | 'MARK_NO_SHOW'
  | 'AUTO_CANCEL'

export const interviewStatusLabels: Record<InterviewStatus, string> = {
  SCHEDULED: '已安排',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  NO_SHOW: '未到场',
}
export const interviewResponseLabels: Record<InterviewResponse, string> = {
  PENDING: '待确认',
  CONFIRMED: '已确认',
  DECLINED: '已拒绝',
}

export const interviewMethodLabels: Record<InterviewMethod, string> = {
  ONLINE: '线上',
  OFFLINE: '线下',
}

export const interviewActionLabels: Record<InterviewAction, string> = {
  SCHEDULE: '创建排期',
  RESCHEDULE: '调整排期',
  CONFIRM: '求职者确认',
  DECLINE: '求职者拒绝',
  COMPLETE: '完成面试',
  CANCEL: '取消面试',
  MARK_NO_SHOW: '标记未到场',
  AUTO_CANCEL: '流程自动取消',
}

export const interviewActorLabels: Record<InterviewActorType, string> = {
  USER: '求职者',
  ENTERPRISE: '企业',
  SYSTEM: '系统',
}

export interface InterviewSummary {
  id: number
  applicationId: number
  applicantId: number
  applicantName: string
  jobId: number
  jobTitle: string
  companyId: number
  companyName: string
  roundNo: number
  scheduledStartAt: string
  durationMinutes: number
  method: InterviewMethod
  locationDetails: string
  status: InterviewStatus
  applicantResponse: InterviewResponse
  version: number
  createdAt: string
  updatedAt: string
  terminalAt: string | null
}

export interface InterviewEvent {
  id: number
  action: InterviewAction
  beforeStatus: InterviewStatus | null
  afterStatus: InterviewStatus
  beforeResponse: InterviewResponse | null
  afterResponse: InterviewResponse
  beforeVersion: number | null
  afterVersion: number
  scheduledStartAt: string
  durationMinutes: number
  method: InterviewMethod
  locationDetails: string
  enterpriseNote: string | null
  actorType: InterviewActorType
  reason: string | null
  occurredAt: string
}

export interface InterviewDetail extends InterviewSummary {
  applicantPhone: string | null
  applicantEmail: string | null
  targetPosition: string | null
  enterpriseNote: string | null
  timeline: InterviewEvent[]
}

export interface InterviewPage {
  items: InterviewSummary[]
  page: number
  size: number
  total: number
}

export interface ApplicantInterviewQuery {
  page: number
  size: number
  status?: InterviewStatus
  dateFrom?: string
  dateTo?: string
}

export interface EnterpriseInterviewQuery extends ApplicantInterviewQuery {
  method?: InterviewMethod
  jobId?: number
  keyword?: string
  sort?: InterviewSort
}

export interface InterviewSchedulePayload {
  scheduledStartAt: string
  durationMinutes?: number
  method: InterviewMethod
  locationDetails: string
  enterpriseNote?: string | null
}

export interface InterviewReschedulePayload {
  version: number
  scheduledStartAt: string
  durationMinutes: number
  method: InterviewMethod
  locationDetails: string
  enterpriseNote?: string | null
}
