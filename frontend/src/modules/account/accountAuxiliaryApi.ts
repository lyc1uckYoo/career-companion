import { httpClient, requestConfig } from '../../services/httpClient'
import type {
  AdminAccountItem,
  AdminDashboard,
  AdminUserItem,
  AdminUserStatistics,
  ApplicantDashboard,
  ApplicationTrendPoint,
  ApplicationWorkspace,
  ContactType,
  EnterpriseDashboard,
  OperationLogItem,
  Page,
  RecapOutcome,
  RecapPage,
  RecapSummary,
  RegisteredApplicant,
  RegisteredEnterprise,
  VerificationDelivery,
  VerificationPurpose,
  WorkspaceNote,
} from '../../types/accountAuxiliary'
import type { ApiSuccessPayload } from '../../types/api'

async function unwrap<T>(request: Promise<{ data: ApiSuccessPayload<T> }>): Promise<T> {
  return (await request).data.data
}

export function sendVerificationCode(
  purpose: VerificationPurpose,
  contactType: ContactType,
  target: string,
): Promise<VerificationDelivery> {
  return unwrap(httpClient.post('/auth/verification-codes', {
    purpose,
    contactType,
    target,
  }))
}

export function registerApplicant(payload: {
  username: string
  password: string
  confirmPassword: string
  nickname: string
  contactType: ContactType
  target: string
  code: string
}): Promise<RegisteredApplicant> {
  return unwrap(httpClient.post('/auth/register/applicants', payload))
}

export function registerEnterprise(payload: {
  username: string
  password: string
  confirmPassword: string
  companyName: string
}): Promise<RegisteredEnterprise> {
  return unwrap(httpClient.post('/auth/register/enterprises', payload))
}

export async function verifyPasswordReset(payload: {
  contactType: ContactType
  target: string
  code: string
}): Promise<{ resetTicket: string; expiresInSeconds: number }> {
  return unwrap(httpClient.post('/auth/password-reset-verifications', payload))
}

export async function resetPassword(payload: {
  resetTicket: string
  newPassword: string
  confirmPassword: string
}): Promise<void> {
  await httpClient.post('/auth/password-resets', payload)
}

export function applicantDashboard(signal?: AbortSignal): Promise<ApplicantDashboard> {
  return unwrap(httpClient.get(
    '/applicant/application-workspace/dashboard',
    requestConfig(signal),
  ))
}

export function applicationTrend(
  begin: string,
  end: string,
  signal?: AbortSignal,
): Promise<ApplicationTrendPoint[]> {
  return unwrap(httpClient.get('/applicant/application-workspace/trend', {
    ...requestConfig(signal),
    params: { begin, end },
  }))
}

export function applicationWorkspace(
  applicationId: number,
  signal?: AbortSignal,
): Promise<ApplicationWorkspace> {
  return unwrap(httpClient.get(
    `/applicant/applications/${applicationId}/workspace`,
    requestConfig(signal),
  ))
}

export function updateWorkspace(
  applicationId: number,
  payload: { remark: string | null; reminderAt: string | null; version: number },
): Promise<ApplicationWorkspace> {
  return unwrap(httpClient.put(
    `/applicant/applications/${applicationId}/workspace`,
    payload,
  ))
}

export function completeRecap(
  applicationId: number,
  payload: { outcome: RecapOutcome; version: number },
): Promise<ApplicationWorkspace> {
  return unwrap(httpClient.put(
    `/applicant/applications/${applicationId}/recap`,
    payload,
  ))
}

export function createNote(
  applicationId: number,
  content: string,
): Promise<WorkspaceNote> {
  return unwrap(httpClient.post(
    `/applicant/applications/${applicationId}/notes`,
    { content },
  ))
}

export function updateNote(
  applicationId: number,
  noteId: number,
  content: string,
  version: number,
): Promise<WorkspaceNote> {
  return unwrap(httpClient.put(
    `/applicant/applications/${applicationId}/notes/${noteId}`,
    { content, version },
  ))
}

export async function deleteNote(
  applicationId: number,
  noteId: number,
  version: number,
): Promise<void> {
  await httpClient.delete(
    `/applicant/applications/${applicationId}/notes/${noteId}`,
    { params: { version } },
  )
}

export function recapPage(
  page = 1,
  size = 20,
  outcome?: RecapOutcome,
  keyword?: string,
): Promise<RecapPage> {
  return unwrap(httpClient.get('/applicant/application-workspace/recaps', {
    params: { page, size, outcome, keyword },
  }))
}

export function recapSummary(): Promise<RecapSummary> {
  return unwrap(httpClient.get('/applicant/application-workspace/recap-summary'))
}

export function sendPasswordChangeCode(): Promise<VerificationDelivery> {
  return unwrap(httpClient.post('/applicant/security/password-code'))
}

export async function changePassword(payload: {
  oldPassword: string
  newPassword: string
  confirmPassword: string
  code: string
}): Promise<void> {
  await httpClient.put('/applicant/security/password', payload)
}

export function enterpriseDashboard(): Promise<EnterpriseDashboard> {
  return unwrap(httpClient.get('/enterprise/dashboard'))
}

export function adminDashboard(range: string): Promise<AdminDashboard> {
  return unwrap(httpClient.get('/admin/dashboard', { params: { range } }))
}

export function adminUsers(params: Record<string, unknown>): Promise<Page<AdminUserItem>> {
  return unwrap(httpClient.get('/admin/users', { params }))
}

export function adminUserStatistics(): Promise<AdminUserStatistics> {
  return unwrap(httpClient.get('/admin/users/statistics'))
}

export function adminUser(id: number): Promise<AdminUserItem> {
  return unwrap(httpClient.get(`/admin/users/${id}`))
}

export function updateAdminUserStatus(
  id: number,
  status: 'ACTIVE' | 'DISABLED',
  version: number,
): Promise<AdminUserItem> {
  return unwrap(httpClient.put(`/admin/users/${id}/status`, { status, version }))
}

export function adminAccounts(
  params: Record<string, unknown>,
): Promise<Page<AdminAccountItem>> {
  return unwrap(httpClient.get('/admin/accounts', { params }))
}

export function createAdminAccount(payload: Record<string, unknown>): Promise<AdminAccountItem> {
  return unwrap(httpClient.post('/admin/accounts', payload))
}

export function updateAdminAccount(
  id: number,
  payload: Record<string, unknown>,
): Promise<AdminAccountItem> {
  return unwrap(httpClient.put(`/admin/accounts/${id}`, payload))
}

export function updateAdminAccountStatus(
  id: number,
  status: 'ACTIVE' | 'DISABLED',
  version: number,
): Promise<AdminAccountItem> {
  return unwrap(httpClient.put(`/admin/accounts/${id}/status`, { status, version }))
}

export function operationLogs(
  params: Record<string, unknown>,
): Promise<Page<OperationLogItem>> {
  return unwrap(httpClient.get('/admin/operation-logs', { params }))
}
