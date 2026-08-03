export type ResumeStatus = 'DRAFT' | 'ACTIVE' | 'ARCHIVED'
export type ResumeTemplateCode = 'BASIC_01' | 'CREATIVE_01' | 'BUSINESS_01'
export type EmploymentType = 'FULL_TIME' | 'INTERNSHIP' | 'PART_TIME' | 'PROJECT'

export interface ResumeEducationRequest {
  schoolName: string
  majorName: string
  degree: string | null
  startMonth: string
  endMonth: string | null
  current: boolean
  description: string | null
}
export interface ResumeExperienceRequest {
  companyName: string
  position: string
  employmentType: EmploymentType
  startMonth: string
  endMonth: string | null
  current: boolean
  description: string | null
}

export interface ResumeSkillRequest {
  name: string
}

export interface ResumeContentRequest {
  title: string
  description: string | null
  templateCode: ResumeTemplateCode
  name: string
  phone: string
  email: string
  targetPosition: string | null
  avatarUrl: string | null
  education: ResumeEducationRequest[]
  experience: ResumeExperienceRequest[]
  skills: ResumeSkillRequest[]
}

export interface ResumeReplaceRequest extends ResumeContentRequest {
  version: number
}

export interface ResumeSummary {
  id: number
  title: string
  description: string | null
  status: ResumeStatus
  defaultResume: boolean
  templateCode: ResumeTemplateCode
  name: string
  phone: string
  email: string
  targetPosition: string | null
  avatarUrl: string | null
  completeness: number
  version: number
  createdAt: string
  updatedAt: string
}

export interface ResumeEducation extends ResumeEducationRequest {
  id: number
  sortOrder: number
}

export interface ResumeExperience extends ResumeExperienceRequest {
  id: number
  sortOrder: number
}

export interface ResumeSkill extends ResumeSkillRequest {
  id: number
  sortOrder: number
}

export interface ResumeDetail extends ResumeSummary {
  education: ResumeEducation[]
  experience: ResumeExperience[]
  skills: ResumeSkill[]
}

export interface ResumePage {
  items: ResumeSummary[]
  page: number
  size: number
  total: number
}
