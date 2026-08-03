import type {
  CompanyReviewStatus,
  EnterpriseAccountStatus,
} from './enterprise'
import type { PrincipalType } from './auth'

export type JobLifecycleStatus =
  | 'DRAFT'
  | 'PENDING_REVIEW'
  | 'PUBLISHED'
  | 'REJECTED'
  | 'OFFLINE'

export type EffectiveVisibility =
  | 'VISIBLE'
  | 'NOT_PUBLISHED'
  | 'EXPIRED'
  | 'COMPANY_NOT_APPROVED'
  | 'ENTERPRISE_ACCOUNT_INACTIVE'

export type EmploymentType =
  | 'FULL_TIME'
  | 'PART_TIME'
  | 'INTERNSHIP'
  | 'CAMPUS_FULL_TIME'

export type ExperienceLevel =
  | 'ANY'
  | 'FRESH_GRADUATE'
  | 'LESS_THAN_ONE_YEAR'
  | 'ONE_TO_THREE_YEARS'
  | 'THREE_TO_FIVE_YEARS'
  | 'FIVE_PLUS_YEARS'

export type EducationLevel =
  | 'ANY'
  | 'COLLEGE'
  | 'BACHELOR'
  | 'MASTER'
  | 'DOCTORATE'

export type JobEventType =
  | 'CREATE'
  | 'UPDATE_CONTENT'
  | 'SUBMIT_REVIEW'
  | 'APPROVE'
  | 'REJECT'
  | 'OFFLINE'
  | 'REPUBLISH'
  | 'RENEW'

export type JobReviewDecision = 'APPROVE' | 'REJECT'
export type PublicJobSort = 'NEWEST' | 'SALARY_DESC'

export const jobStatusLabels: Record<JobLifecycleStatus, string> = {
  DRAFT: '草稿',
  PENDING_REVIEW: '待审核',
  PUBLISHED: '已发布',
  REJECTED: '已拒绝',
  OFFLINE: '已下线',
}

export const visibilityLabels: Record<EffectiveVisibility, string> = {
  VISIBLE: '公开可见',
  NOT_PUBLISHED: '未公开',
  EXPIRED: '已到期',
  COMPANY_NOT_APPROVED: '企业资料未通过',
  ENTERPRISE_ACCOUNT_INACTIVE: '企业账号不可用',
}

export const employmentTypeLabels: Record<EmploymentType, string> = {
  FULL_TIME: '全职',
  PART_TIME: '兼职',
  INTERNSHIP: '实习',
  CAMPUS_FULL_TIME: '校招全职',
}

export const experienceLevelLabels: Record<ExperienceLevel, string> = {
  ANY: '经验不限',
  FRESH_GRADUATE: '应届毕业生',
  LESS_THAN_ONE_YEAR: '1 年以内',
  ONE_TO_THREE_YEARS: '1-3 年',
  THREE_TO_FIVE_YEARS: '3-5 年',
  FIVE_PLUS_YEARS: '5 年以上',
}

export const educationLevelLabels: Record<EducationLevel, string> = {
  ANY: '学历不限',
  COLLEGE: '大专',
  BACHELOR: '本科',
  MASTER: '硕士',
  DOCTORATE: '博士',
}

export const jobEventLabels: Record<JobEventType, string> = {
  CREATE: '创建草稿',
  UPDATE_CONTENT: '更新内容',
  SUBMIT_REVIEW: '提交审核',
  APPROVE: '审核通过',
  REJECT: '审核拒绝',
  OFFLINE: '职位下线',
  REPUBLISH: '重新发布',
  RENEW: '职位续期',
}

export interface JobContent {
  title: string
  employmentType: EmploymentType | null
  city: string | null
  address: string | null
  salaryMin: number | null
  salaryMax: number | null
  salaryDescription: string | null
  experienceLevel: ExperienceLevel | null
  educationLevel: EducationLevel | null
  majorRequirement: string | null
  description: string | null
  requirements: string | null
  responsibilities: string | null
  urgent: boolean
  expiresAt: string | null
  tags: string[]
}

export type EnterpriseJobCreateRequest = JobContent

export interface EnterpriseJobUpdateRequest extends JobContent {
  version: number
}

export interface EnterpriseJobQuery {
  page: number
  size: number
  keyword?: string
  status?: JobLifecycleStatus
  employmentType?: EmploymentType
  city?: string
}

export interface EnterpriseJobSummary {
  jobId: number
  title: string
  employmentType: EmploymentType | null
  city: string | null
  salaryMin: number | null
  salaryMax: number | null
  salaryDescription: string | null
  urgent: boolean
  status: JobLifecycleStatus
  version: number
  contentVersion: number
  submittedAt: string | null
  publishedAt: string | null
  expiresAt: string | null
  effectiveVisibility: EffectiveVisibility
  latestRejectionReason: string | null
  updatedAt: string
}

export interface EnterpriseJobPage {
  items: EnterpriseJobSummary[]
  page: number
  size: number
  total: number
}

export interface EnterpriseJobEvent {
  eventId: number
  eventType: JobEventType
  beforeStatus: JobLifecycleStatus | null
  afterStatus: JobLifecycleStatus
  jobVersionBefore: number | null
  jobVersionAfter: number
  contentVersion: number
  reason: string | null
  occurredAt: string
}

export interface EnterpriseJobDetail extends JobContent {
  jobId: number
  companyId: number
  status: JobLifecycleStatus
  version: number
  contentVersion: number
  submittedContentVersion: number | null
  approvedContentVersion: number | null
  submittedAt: string | null
  publishedAt: string | null
  offlineAt: string | null
  effectiveVisibility: EffectiveVisibility
  latestRejectionReason: string | null
  latestRejectionAt: string | null
  createdAt: string
  updatedAt: string
  events: EnterpriseJobEvent[]
}

export interface AdminJobReviewQuery {
  page: number
  size: number
  keyword?: string
  status: '' | JobLifecycleStatus
  employmentType?: EmploymentType
  city?: string
}

export interface AdminJobReviewSummary {
  jobId: number
  title: string
  companyId: number
  companyName: string
  enterpriseAccountId: number
  username: string
  accountStatus: EnterpriseAccountStatus
  employmentType: EmploymentType | null
  city: string | null
  urgent: boolean
  status: JobLifecycleStatus
  version: number
  contentVersion: number
  submittedContentVersion: number | null
  submittedAt: string | null
  publishedAt: string | null
  expiresAt: string | null
  updatedAt: string
}

export interface AdminJobReviewPage {
  items: AdminJobReviewSummary[]
  page: number
  size: number
  total: number
}

export interface AdminJobReviewEvent {
  eventId: number
  eventType: JobEventType
  beforeStatus: JobLifecycleStatus | null
  afterStatus: JobLifecycleStatus
  jobVersionBefore: number | null
  jobVersionAfter: number
  contentVersion: number
  reason: string | null
  operatorPrincipalType: PrincipalType
  operatorPrincipalId: number
  traceId: string
  occurredAt: string
}

export interface AdminJobReviewDetail extends JobContent {
  jobId: number
  companyId: number
  companyName: string
  companyReviewStatus: CompanyReviewStatus
  enterpriseAccountId: number | null
  username: string | null
  accountStatus: EnterpriseAccountStatus | null
  status: JobLifecycleStatus
  version: number
  contentVersion: number
  submittedContentVersion: number | null
  approvedContentVersion: number | null
  submittedAt: string | null
  publishedAt: string | null
  offlineAt: string | null
  createdAt: string
  updatedAt: string
  events: AdminJobReviewEvent[]
}

export interface AdminJobReviewDecisionRequest {
  decision: JobReviewDecision
  reason: string | null
  version: number
  submittedContentVersion: number
}

export interface PublicJobQuery {
  page: number
  size: number
  keywords?: string
  city: string[]
  skills: string[]
  salaryMin?: number
  salaryMax?: number
  education?: EducationLevel
  company?: string
  employmentType: EmploymentType[]
  experience?: ExperienceLevel
  sort: PublicJobSort
}

export interface PublicJobSummary {
  jobId: number
  companyId: number
  companyName: string
  companyLogoUrl: string | null
  title: string
  employmentType: EmploymentType
  city: string
  salaryMin: number | null
  salaryMax: number | null
  salaryDescription: string | null
  experienceLevel: ExperienceLevel
  educationLevel: EducationLevel
  tags: string[]
  descriptionExcerpt: string
  urgent: boolean
  publishedAt: string
  expiresAt: string | null
}

export interface PublicJobPage {
  items: PublicJobSummary[]
  page: number
  size: number
  total: number
}

export interface PublicJobDetail {
  jobId: number
  companyId: number
  companyName: string
  companyLogoUrl: string | null
  title: string
  employmentType: EmploymentType
  city: string
  address: string | null
  salaryMin: number | null
  salaryMax: number | null
  salaryDescription: string | null
  experienceLevel: ExperienceLevel
  educationLevel: EducationLevel
  majorRequirement: string | null
  tags: string[]
  description: string
  requirements: string
  responsibilities: string | null
  urgent: boolean
  publishedAt: string
  expiresAt: string | null
}
