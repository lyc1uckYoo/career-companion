export type ApplicationStatus =
  | 'SUBMITTED'
  | 'SCREENING'
  | 'INTERVIEW'
  | 'OFFER'
  | 'REJECTED'
  | 'WITHDRAWN'

export type ApplicationAction =
  | 'SUBMIT'
  | 'START_SCREENING'
  | 'ENTER_INTERVIEW'
  | 'MAKE_OFFER'
  | 'REJECT'
  | 'WITHDRAW'

export type ApplicationActorType = 'USER' | 'ENTERPRISE'

export type EnterpriseApplicationTargetStatus =
  | 'SCREENING'
  | 'INTERVIEW'
  | 'OFFER'
  | 'REJECTED'

export const applicationStatusLabels: Record<ApplicationStatus, string> = {
  SUBMITTED: '已投递',
  SCREENING: '筛选中',
  INTERVIEW: '面试阶段',
  OFFER: '已发放 Offer',
  REJECTED: '已拒绝',
  WITHDRAWN: '已撤回',
}

export const applicationActionLabels: Record<ApplicationAction, string> = {
  SUBMIT: '提交申请',
  START_SCREENING: '进入筛选',
  ENTER_INTERVIEW: '进入面试阶段',
  MAKE_OFFER: '发放 Offer',
  REJECT: '企业拒绝',
  WITHDRAW: '求职者撤回',
}

export const applicationActorLabels: Record<ApplicationActorType, string> = {
  USER: '求职者',
  ENTERPRISE: '企业',
}

export interface ApplicationEvent {
  id: number
  action: ApplicationAction
  beforeStatus: ApplicationStatus | null
  afterStatus: ApplicationStatus
  beforeVersion: number | null
  afterVersion: number
  actorType: ApplicationActorType
  reason: string | null
  occurredAt: string
}

export interface ApplicationSnapshotEducation {
  id: number
  schoolName: string
  majorName: string
  degree: string | null
  startMonth: string
  endMonth: string | null
  current: boolean
  description: string | null
  sortOrder: number
}

export interface ApplicationSnapshotExperience {
  id: number
  companyName: string
  position: string
  employmentType: string
  startMonth: string
  endMonth: string | null
  current: boolean
  description: string | null
  sortOrder: number
}

export interface ApplicationSnapshotSkill {
  id: number
  name: string
  sortOrder: number
}

export interface ApplicationResumeSnapshot {
  schemaVersion: number
  title: string
  description: string | null
  templateCode: string
  name: string
  phone: string
  email: string
  targetPosition: string | null
  avatarUrl: string | null
  completeness: number
  education: ApplicationSnapshotEducation[]
  experiences: ApplicationSnapshotExperience[]
  skills: ApplicationSnapshotSkill[]
  contentHash: string
  createdAt: string
}

export interface ApplicationDetail {
  id: number
  jobId: number
  jobTitle: string
  companyId: number
  companyName: string
  status: ApplicationStatus
  version: number
  submittedAt: string
  updatedAt: string
  terminalAt: string | null
  resumeSnapshot: ApplicationResumeSnapshot
  timeline: ApplicationEvent[]
}

export interface ApplicantApplicationSummary {
  id: number
  jobId: number
  jobTitle: string
  companyId: number
  companyName: string
  status: ApplicationStatus
  version: number
  submittedAt: string
  updatedAt: string
  terminalAt: string | null
}

export interface ApplicantApplicationPage {
  items: ApplicantApplicationSummary[]
  page: number
  size: number
  total: number
}

export interface ApplicantApplicationQuery {
  page: number
  size: number
  status?: ApplicationStatus
  keyword?: string
}

export interface EnterpriseApplicationSummary
  extends ApplicantApplicationSummary {
  applicantName: string
  email: string
  targetPosition: string | null
  completeness: number
}

export interface EnterpriseApplicationPage {
  items: EnterpriseApplicationSummary[]
  page: number
  size: number
  total: number
}

export interface EnterpriseApplicationQuery
  extends ApplicantApplicationQuery {
  jobId?: number
}
