export type CompanyReviewStatus =
  | 'DRAFT'
  | 'PENDING_REVIEW'
  | 'APPROVED'
  | 'REJECTED'

export type EnterpriseAccountStatus =
  | 'PENDING_REVIEW'
  | 'ACTIVE'
  | 'DISABLED'

export type EnterpriseReviewDecision = 'APPROVE' | 'REJECT'

export interface EnterpriseProfile {
  companyId: number
  name: string
  logoUrl: string | null
  industry: string | null
  city: string | null
  address: string | null
  websiteUrl: string | null
  recruitmentUrl: string | null
  scaleCode: number | null
  description: string | null
  reviewStatus: CompanyReviewStatus
  version: number
  submittedAt: string | null
  lastReviewReason: string | null
  lastReviewedAt: string | null
  createdAt: string
  updatedAt: string
}

export interface EnterpriseProfileUpdateRequest {
  name: string
  logoUrl: string | null
  industry: string | null
  city: string | null
  address: string | null
  websiteUrl: string | null
  recruitmentUrl: string | null
  scaleCode: number | null
  description: string | null
  version: number
}

export interface AdminEnterpriseReviewSummary {
  companyId: number
  companyName: string
  logoUrl: string | null
  industry: string | null
  city: string | null
  reviewStatus: CompanyReviewStatus
  profileVersion: number
  submittedAt: string | null
  accountId: number
  username: string
  accountStatus: EnterpriseAccountStatus
  updatedAt: string
}

export interface AdminEnterpriseReviewPage {
  items: AdminEnterpriseReviewSummary[]
  page: number
  size: number
  total: number
}

export interface AdminEnterpriseReviewHistory {
  decision: EnterpriseReviewDecision
  reason: string | null
  submittedProfileVersion: number
  reviewerPrincipalId: number
  traceId: string
  reviewedAt: string
}

export interface AdminEnterpriseReviewDetail {
  companyId: number
  name: string
  logoUrl: string | null
  industry: string | null
  city: string | null
  address: string | null
  websiteUrl: string | null
  recruitmentUrl: string | null
  scaleCode: number | null
  description: string | null
  reviewStatus: CompanyReviewStatus
  profileVersion: number
  submittedAt: string | null
  createdAt: string
  updatedAt: string
  accountId: number
  username: string
  accountStatus: EnterpriseAccountStatus
  reviewHistory: AdminEnterpriseReviewHistory[]
}

export interface AdminEnterpriseReviewQuery {
  page: number
  size: number
  keyword?: string
  reviewStatus?: CompanyReviewStatus
  accountStatus?: EnterpriseAccountStatus
}

export interface AdminEnterpriseReviewDecisionRequest {
  decision: EnterpriseReviewDecision
  reason: string | null
  profileVersion: number
}
