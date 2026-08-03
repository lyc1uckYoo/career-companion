import type { PublicJobSummary } from './job'

export interface PortalPage<T> {
  items: T[]
  page: number
  size: number
  total: number
}

export interface CompanySummary {
  id: number
  name: string
  logoUrl: string | null
  industry: string | null
  city: string | null
  scaleCode: number | null
  description: string | null
  openJobCount: number
  followCount: number
}

export interface CompanyDetail extends CompanySummary {
  address: string | null
  websiteUrl: string | null
  recruitmentUrl: string | null
}

export interface PortalStats {
  jobCount: number
  companyCount: number
  applicantCount: number
  successCaseCount: number
}

export interface Testimonial {
  id: number
  avatar: string | null
  name: string
  title: string
  text: string
}

export interface PublicSchool {
  id: number
  name: string
  type: string
  location: string
}

export interface PublicMajor {
  id: number
  name: string
}

export interface PublicMajorGroup {
  label: string
  options: PublicMajor[]
}

export interface RelationStatus {
  targetId: number
  active: boolean
  updatedAt: string | null
}

export interface CollectedJob {
  job: PublicJobSummary
  collectedAt: string
}

export interface FollowedCompany {
  company: CompanySummary
  followedAt: string
  hasNewJob: boolean
}

export interface HomeContent {
  jobs: PublicJobSummary[]
  companies: CompanySummary[]
  stats: PortalStats
  testimonials: Testimonial[]
  schools: PublicSchool[]
  majors: PublicMajorGroup[]
  blessings: string[]
}
