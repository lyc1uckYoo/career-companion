export type Gender = 'UNSPECIFIED' | 'FEMALE' | 'MALE'
export type EducationLevel = 'COLLEGE' | 'BACHELOR' | 'MASTER' | 'DOCTORATE'

export interface ApplicantProfile {
  principalId: number
  username: string
  displayName: string
  avatarUrl: string | null
  phone: string | null
  email: string | null
  gender: Gender
  schoolName: string | null
  majorName: string | null
  educationLevel: EducationLevel | null
  graduationYear: number | null
  version: number
  createdAt: string | null
  updatedAt: string | null
}
export interface ApplicantProfileUpdateRequest {
  displayName: string
  avatarUrl: string | null
  phone: string | null
  email: string | null
  gender: Gender
  schoolName: string | null
  majorName: string | null
  educationLevel: EducationLevel | null
  graduationYear: number | null
  version: number
}
