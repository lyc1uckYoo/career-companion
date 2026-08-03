import type {
  ApplicantApplicationSummary,
  ApplicationDetail,
  EnterpriseApplicationSummary,
} from '../../types/application'

export const applicationDetail: ApplicationDetail = {
  id: 49001,
  jobId: 39001,
  jobTitle: 'Java 后端工程师',
  companyId: 2901,
  companyName: '星海智能',
  status: 'SUBMITTED',
  version: 0,
  submittedAt: '2026-07-28T10:00:00Z',
  updatedAt: '2026-07-28T10:00:00Z',
  terminalAt: null,
  resumeSnapshot: {
    schemaVersion: 1,
    title: 'Java 后端求职简历',
    description: '专注 Java 与 Agent 工程。',
    templateCode: 'BASIC_01',
    name: '候选人甲',
    phone: '+8613800000000',
    email: 'candidate@example.test',
    targetPosition: 'Java 后端工程师',
    avatarUrl: null,
    completeness: 100,
    education: [
      {
        id: 1,
        schoolName: '示例大学',
        majorName: '计算机科学',
        degree: '本科',
        startMonth: '2022-09',
        endMonth: '2026-06',
        current: false,
        description: null,
        sortOrder: 0,
      },
    ],
    experiences: [
      {
        id: 2,
        companyName: '示例科技',
        position: '后端实习生',
        employmentType: 'INTERNSHIP',
        startMonth: '2025-07',
        endMonth: '2025-12',
        current: false,
        description: '参与招聘系统开发。',
        sortOrder: 0,
      },
    ],
    skills: [
      { id: 3, name: 'Java', sortOrder: 0 },
      { id: 4, name: 'MySQL', sortOrder: 1 },
    ],
    contentHash:
      '0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef',
    createdAt: '2026-07-28T10:00:00Z',
  },
  timeline: [
    {
      id: 1,
      action: 'SUBMIT',
      beforeStatus: null,
      afterStatus: 'SUBMITTED',
      beforeVersion: null,
      afterVersion: 0,
      actorType: 'USER',
      reason: null,
      occurredAt: '2026-07-28T10:00:00Z',
    },
  ],
}

export const applicantApplicationSummary: ApplicantApplicationSummary = {
  id: applicationDetail.id,
  jobId: applicationDetail.jobId,
  jobTitle: applicationDetail.jobTitle,
  companyId: applicationDetail.companyId,
  companyName: applicationDetail.companyName,
  status: applicationDetail.status,
  version: applicationDetail.version,
  submittedAt: applicationDetail.submittedAt,
  updatedAt: applicationDetail.updatedAt,
  terminalAt: applicationDetail.terminalAt,
}

export const enterpriseApplicationSummary: EnterpriseApplicationSummary = {
  ...applicantApplicationSummary,
  applicantName: applicationDetail.resumeSnapshot.name,
  email: applicationDetail.resumeSnapshot.email,
  targetPosition: applicationDetail.resumeSnapshot.targetPosition,
  completeness: applicationDetail.resumeSnapshot.completeness,
}
