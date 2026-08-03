import type { ApplicationStatus } from './application'
import type { PrincipalType } from './auth'

export type ContactType = 'PHONE' | 'EMAIL'
export type VerificationPurpose =
  | 'USER_REGISTER'
  | 'USER_PASSWORD_RESET'
  | 'USER_PASSWORD_CHANGE'

export interface VerificationDelivery {
  contactType: ContactType
  maskedTarget: string
  expiresInSeconds: number
  retryAfterSeconds: number
  localCode: string | null
}

export interface RegisteredApplicant {
  principalType: PrincipalType
  principalId: number
  username: string
  displayName: string
  status: string
  version: number
  createdAt: string
}

export interface RegisteredEnterprise {
  principalType: PrincipalType
  principalId: number
  username: string
  status: string
  version: number
  companyId: number
  companyName: string
  companyReviewStatus: string
  createdAt: string
}

export interface WorkspaceNote {
  id: number
  content: string
  version: number
  createdAt: string
  updatedAt: string
}

export interface ApplicationWorkspace {
  applicationId: number
  applicationStatus: ApplicationStatus
  jobId: number
  jobTitle: string
  companyId: number
  companyName: string
  remark: string | null
  reminderAt: string | null
  recapOutcome: RecapOutcome | null
  recapCompletedAt: string | null
  version: number
  notes: WorkspaceNote[]
}

export type RecapOutcome =
  | 'NO_OFFER'
  | 'ONBOARDED'
  | 'COMPANY_REJECTED'
  | 'APPLICANT_DECLINED'

export interface ApplicantDashboard {
  statusCounts: Record<ApplicationStatus, number>
  totalApplications: number
  thisWeekApplications: number
  lastWeekApplications: number
  weeklyChangePercent: number
  scheduledInterviewCount: number
  nextInterview: {
    interviewId: number
    applicationId: number
    jobTitle: string
    companyName: string
    scheduledStartAt: string
    method: string
  } | null
  offerCount: number
  favoriteCount: number
  newFavoriteCount7Days: number
  recentApplications: Array<{
    applicationId: number
    status: ApplicationStatus
    jobTitle: string
    companyName: string
    updatedAt: string
  }>
  reminders: Array<{
    applicationId: number
    status: ApplicationStatus
    jobTitle: string
    companyName: string
    reminderAt: string
  }>
}

export interface ApplicationTrendPoint {
  date: string
  count: number
}

export interface RecapItem {
  applicationId: number
  applicationStatus: ApplicationStatus
  jobTitle: string
  companyName: string
  outcome: RecapOutcome
  completedAt: string
  remark: string | null
}

export interface RecapPage {
  items: RecapItem[]
  page: number
  size: number
  total: number
}

export interface RecapSummary {
  totalCompleted: number
  offersReceived: number
  onboarded: number
  offerRate: number
}

export interface EnterpriseDashboard {
  activeJobs: number
  totalApplications: number
  pendingApplications: number
  monthlyInterviews: number
  publishRate: number
  applicationProcessRate: number
  interviewCompletionRate: number
  offerRate: number
  asOf: string
}

export interface AdminDashboard {
  totalUsers: number
  totalResumes: number
  totalJobs: number
  totalEnterprises: number
  trend: {
    granularity: 'DAY' | 'MONTH'
    points: Array<{
      period: string
      newUsers: number
      newJobs: number
      newEnterprises: number
    }>
  }
  distribution: Array<{ type: 'USER' | 'JOB' | 'ENTERPRISE'; value: number }>
}

export interface Page<T> {
  items: T[]
  page: number
  size: number
  total: number
}

export interface AdminUserItem {
  id: number
  username: string
  displayName: string
  status: 'ACTIVE' | 'DISABLED'
  version: number
  createdAt: string
  updatedAt: string
}

export interface AdminUserStatistics {
  total: number
  active: number
  disabled: number
  newLast7Days: number
}

export interface AdminAccountItem extends AdminUserItem {
  roleCode: 'ADMIN' | 'SUPER_ADMIN'
  maskedPhone: string | null
  maskedEmail: string | null
}

export interface OperationLogItem {
  id: number
  actorType: string
  actorId: number | null
  module: string
  action: string
  targetType: string | null
  targetId: number | null
  result: 'SUCCESS' | 'FAILURE'
  errorCode: string | null
  durationMs: number
  traceId: string
  occurredAt: string
}
