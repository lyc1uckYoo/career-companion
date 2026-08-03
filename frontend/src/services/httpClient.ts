import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import { readAccessToken } from './sessionStorage'
import type { ApiErrorPayload } from '../types/api'

const apiBaseUrl = import.meta.env.VITE_API_BASE_URL || '/api'

export const httpClient = axios.create({
  baseURL: apiBaseUrl,
  timeout: 10_000,
  headers: {
    Accept: 'application/json',
  },
})

export class ApiError extends Error {
  readonly status: number | null
  readonly code: string
  readonly traceId: string | null
  readonly details: Record<string, unknown>

  constructor(
    message: string,
    options: {
      status: number | null
      code: string
      traceId?: string | null
      details?: Record<string, unknown>
    },
  ) {
    super(message)
    this.name = 'ApiError'
    this.status = options.status
    this.code = options.code
    this.traceId = options.traceId ?? null
    this.details = options.details ?? {}
  }
}

let unauthorizedHandler: (() => void) | null = null

export function setUnauthorizedHandler(handler: () => void): void {
  unauthorizedHandler = handler
}

httpClient.interceptors.request.use((config) => {
  const token = readAccessToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

httpClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiErrorPayload>) => {
    if (axios.isCancel(error)) {
      return Promise.reject(error)
    }

    const status = error.response?.status ?? null
    const payload = error.response?.data
    const normalized = new ApiError(
      payload?.message || (status ? `请求失败（HTTP ${status}）` : '无法连接服务，请检查后重试'),
      {
        status,
        code: payload?.code || (status ? 'HTTP_ERROR' : 'NETWORK_ERROR'),
        traceId: payload?.traceId,
        details: payload?.details,
      },
    )

    if (status === 401) {
      unauthorizedHandler?.()
    }
    return Promise.reject(normalized)
  },
)

export function requestConfig(signal?: AbortSignal): AxiosRequestConfig {
  return signal ? { signal } : {}
}

export async function authenticatedFetch(
  path: string,
  init: RequestInit = {},
): Promise<Response> {
  const headers = new Headers(init.headers)
  const token = readAccessToken()
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }
  const response = await fetch(apiEndpoint(path), {
    ...init,
    headers,
  })
  if (response.ok) {
    return response
  }

  let payload: ApiErrorPayload | null = null
  try {
    payload = (await response.json()) as ApiErrorPayload
  } catch {
    payload = null
  }
  const error = new ApiError(
    payload?.message || `请求失败（HTTP ${response.status}）`,
    {
      status: response.status,
      code: payload?.code || 'HTTP_ERROR',
      traceId: payload?.traceId,
      details: payload?.details,
    },
  )
  if (response.status === 401) {
    unauthorizedHandler?.()
  }
  throw error
}

function apiEndpoint(path: string): string {
  return `${apiBaseUrl.replace(/\/+$/, '')}/${path.replace(/^\/+/, '')}`
}

const errorMessages: Record<string, string> = {
  AUTH_REQUIRED: '登录状态已失效，请重新登录。',
  AUTH_FORBIDDEN: '当前账号没有访问该功能的权限。',
  AUTH_INVALID_CREDENTIALS: '用户名、密码或主体类型不正确。',
  VALIDATION_FAILED: '提交内容不符合要求，请检查标记的字段。',
  PROFILE_VERSION_CONFLICT: '资料已在其他位置更新，请刷新后再试。',
  PROFILE_PHONE_CONFLICT: '该手机号已被其他账号使用。',
  PROFILE_EMAIL_CONFLICT: '该邮箱已被其他账号使用。',
  RESUME_NOT_FOUND: '简历不存在或不属于当前账号。',
  RESUME_VERSION_CONFLICT: '简历已在其他位置更新，请刷新后再试。',
  RESUME_STATUS_TRANSITION_INVALID: '当前简历状态不允许执行该操作。',
  RESUME_DEFAULT_REQUIRES_ACTIVE: '只有已启用的简历才能设为默认。',
  RESUME_DEFAULT_STATUS_CONFLICT: '默认简历不能直接停用或归档，请先切换默认简历。',
  ENTERPRISE_PROFILE_VALIDATION_FAILED: '企业资料内容不符合要求，请检查标记字段。',
  ENTERPRISE_REVIEW_PROFILE_INCOMPLETE: '企业名称、行业、城市和规模完整后才能提交审核。',
  ENTERPRISE_REVIEW_DECISION_INVALID: '审核决定无效，请刷新后重试。',
  ENTERPRISE_REVIEW_REASON_REQUIRED: '拒绝理由需填写 2 至 500 个字符。',
  ENTERPRISE_COMPANY_NOT_FOUND: '企业资料不存在或已被移除。',
  ENTERPRISE_COMPANY_LINK_MISSING: '当前企业账号缺少有效的企业归属。',
  ENTERPRISE_PROFILE_VERSION_CONFLICT: '企业资料已被其他操作更新，请重新读取后确认。',
  ENTERPRISE_REVIEW_VERSION_CONFLICT: '被审核资料版本已经变化，请刷新详情后重试。',
  ENTERPRISE_REVIEW_IN_PROGRESS: '企业资料正在审核中，当前不可编辑或重复提交。',
  ENTERPRISE_REVIEW_CHANGE_REQUIRED: '请先实际修改并保存企业资料，再重新提交审核。',
  ENTERPRISE_REVIEW_STATE_CONFLICT: '企业审核状态已经变化，请刷新后重试。',
  ENTERPRISE_ACCOUNT_DISABLED: '企业账号已被禁用，不能执行审核决定。',
  JOB_VALIDATION_FAILED: '职位内容或筛选条件不符合要求，请检查后重试。',
  JOB_REVIEW_REASON_REQUIRED: '拒绝理由需填写 2 至 500 个字符。',
  JOB_EXPIRATION_INVALID: '职位有效期必须为空或晚于当前时间。',
  JOB_NOT_FOUND: '职位不存在、不属于当前企业或当前不可查看。',
  JOB_VERSION_CONFLICT: '职位已被其他操作更新，请重新读取后确认。',
  JOB_STATE_CONFLICT: '职位状态已经变化，当前操作不再允许。',
  JOB_REVIEW_CHANGE_REQUIRED: '请先实际修改职位内容，再重新提交审核。',
  JOB_REVIEW_VERSION_CONFLICT: '被审核职位版本已经变化，请刷新详情后重试。',
  JOB_REVIEW_EXPIRATION_CONFLICT: '职位提交内容已经到期，不能通过审核。',
  JOB_APPROVED_CONTENT_REQUIRED: '职位内容已偏离批准版本，需要重新提交审核。',
  JOB_COMPANY_NOT_APPROVED: '所属企业当前未通过审核，不能执行职位操作。',
  JOB_ENTERPRISE_ACCOUNT_INACTIVE: '企业账号当前不可管理职位。',
  APPLICATION_VALIDATION_FAILED: '投递请求或筛选条件不符合要求，请检查后重试。',
  APPLICATION_IDEMPOTENCY_KEY_INVALID: '投递请求标识无效，请刷新页面后重试。',
  APPLICATION_REJECTION_REASON_REQUIRED: '拒绝理由需填写 2 至 500 个字符。',
  APPLICATION_NOT_FOUND: '投递不存在或不属于当前账号。',
  APPLICATION_RESUME_NOT_ACTIVE: '所选简历已不再启用，请重新选择。',
  APPLICATION_ALREADY_EXISTS: '你已经投递过该职位，不能重复投递。',
  APPLICATION_IDEMPOTENCY_CONFLICT: '本次投递内容已经变化，请刷新页面后重新确认。',
  APPLICATION_VERSION_CONFLICT: '投递状态已在其他位置更新，请刷新后再操作。',
  APPLICATION_STATE_CONFLICT: '投递状态已经变化，当前操作不再允许。',
  INTERVIEW_VALIDATION_FAILED: '面试请求或筛选条件不符合要求，请检查后重试。',
  INTERVIEW_CANCELLATION_REASON_REQUIRED: '取消理由需填写 2 至 500 个字符。',
  INTERVIEW_NOT_FOUND: '面试不存在或不属于当前账号。',
  INTERVIEW_APPLICATION_STATE_CONFLICT: '投递已不在面试阶段，请刷新后确认。',
  INTERVIEW_ACTIVE_SCHEDULE_EXISTS: '该投递已有有效排期，请查看最新面试记录。',
  INTERVIEW_VERSION_CONFLICT: '面试已被其他操作更新，请刷新后再操作。',
  INTERVIEW_STATE_CONFLICT: '面试状态或确认结果已经变化，当前操作不再允许。',
  INTERVIEW_TIME_CONFLICT: '面试时间尚未到达允许的操作边界。',
  NOTIFICATION_VALIDATION_FAILED: '通知筛选条件不符合要求，请检查后重试。',
  NOTIFICATION_NOT_FOUND: '通知不存在、已撤回或不属于当前账号。',
  ANNOUNCEMENT_VALIDATION_FAILED: '公告内容、受众或筛选条件不符合要求。',
  ANNOUNCEMENT_WITHDRAW_REASON_REQUIRED: '撤回理由需填写 2 至 500 个字符。',
  ANNOUNCEMENT_NOT_FOUND: '公告不存在。',
  ANNOUNCEMENT_TARGET_NOT_FOUND: '定向收件账号不存在或当前不可接收公告。',
  ANNOUNCEMENT_VERSION_CONFLICT: '公告已被其他操作更新，请刷新后再操作。',
  ANNOUNCEMENT_STATE_CONFLICT: '公告状态已经变化，当前操作不再允许。',
  CHAT_VALIDATION_FAILED: '聊天内容或请求参数不符合要求。',
  CHAT_RELATIONSHIP_REQUIRED: '只能与存在真实投递关系的求职者或企业沟通。',
  CHAT_MESSAGE_NOT_FOUND: '消息不存在或不属于当前账号。',
  COMMUNITY_VALIDATION_FAILED: '社区内容或筛选条件不符合要求。',
  COMMUNITY_POST_NOT_FOUND: '帖子不存在、未发布或已被删除。',
  COMMUNITY_POST_FORBIDDEN: '帖子不属于当前账号，不能执行该操作。',
  AI_VALIDATION_FAILED: 'AI 请求或模型配置不符合要求。',
  AI_MODEL_NOT_FOUND: 'AI 模型配置不存在。',
  AI_MODEL_NOT_CONFIGURED: '尚未配置可用的 AI 模型和 API Key。',
  AI_SERVICE_UNAVAILABLE: 'AI 服务暂时不可用，请检查模型配置后重试。',
  AI_REQUEST_BUSY: '当前使用 NaNa 的人数较多，请稍后重试。',
  AI_STREAM_TIMEOUT: 'NaNa 思考时间过长，请缩短问题后重试。',
  AI_PERSISTENCE_FAILED: 'NaNa 已生成回答，但暂时无法保存，请稍后重试。',
  KNOWLEDGE_DOCUMENT_BUSY: '该文档正在解析或构建索引，请等待当前任务结束。',
  KNOWLEDGE_DOCUMENT_TEXT_LIMIT_EXCEEDED: '文档解压后的文本过大，已停止解析。',
  KNOWLEDGE_DOCUMENT_PARSE_TIMEOUT: '文档解析超时，请检查文档内容或拆分后重试。',
  KNOWLEDGE_DOCUMENT_UNCHANGED: '文档内容没有变化，无需重复入库。',
  NETWORK_ERROR: '无法连接服务，请确认本地后端已经启动。',
}

export function getErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    const message = errorMessages[error.code] ?? error.message
    return error.traceId ? `${message}（追踪号：${error.traceId}）` : message
  }
  return '操作未完成，请稍后重试。'
}
