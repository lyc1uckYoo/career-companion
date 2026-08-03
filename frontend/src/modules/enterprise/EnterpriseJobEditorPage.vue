<script setup lang="ts">
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  reactive,
  ref,
  watch,
} from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import {
  educationLevelLabels,
  employmentTypeLabels,
  experienceLevelLabels,
  jobEventLabels,
  jobStatusLabels,
  visibilityLabels,
  type EducationLevel,
  type EmploymentType,
  type EnterpriseJobCreateRequest,
  type EnterpriseJobDetail,
  type EnterpriseJobUpdateRequest,
  type ExperienceLevel,
  type JobContent,
} from '../../types/job'
import {
  createEnterpriseJob,
  getEnterpriseJob,
  republishEnterpriseJob,
  submitEnterpriseJobReview,
  takeEnterpriseJobOffline,
  updateEnterpriseJob,
} from './enterpriseJobApi'

type PageState =
  | 'loading'
  | 'success'
  | 'error'
  | 'notFound'
  | 'forbidden'
type ActionType = 'OFFLINE' | 'REPUBLISH' | 'RENEW'

interface JobForm {
  title: string
  employmentType: '' | EmploymentType
  city: string
  address: string
  salaryMin: string | number
  salaryMax: string | number
  salaryDescription: string
  experienceLevel: '' | ExperienceLevel
  educationLevel: '' | EducationLevel
  majorRequirement: string
  description: string
  requirements: string
  responsibilities: string
  urgent: boolean
  expiresAt: string
  tags: string
}

const route = useRoute()
const router = useRouter()
const pageState = ref<PageState>('loading')
const detail = ref<EnterpriseJobDetail | null>(null)
const errorMessage = ref('')
const successMessage = ref('')
const fieldError = ref('')
const versionConflict = ref(false)
const submitting = ref(false)
const actionType = ref<ActionType | null>(null)
const actionReason = ref('')
const actionExpiresAt = ref('')
const actionError = ref('')
const confirmActionButton = ref<HTMLButtonElement | null>(null)
const controller = new AbortController()
const formSnapshot = ref('')

const form = reactive<JobForm>({
  title: '',
  employmentType: '',
  city: '',
  address: '',
  salaryMin: '',
  salaryMax: '',
  salaryDescription: '',
  experienceLevel: '',
  educationLevel: '',
  majorRequirement: '',
  description: '',
  requirements: '',
  responsibilities: '',
  urgent: false,
  expiresAt: '',
  tags: '',
})

const isCreate = computed(() => route.name === 'enterprise-job-create')
const canEdit = computed(
  () =>
    isCreate.value ||
    ['DRAFT', 'REJECTED', 'OFFLINE'].includes(detail.value?.status ?? ''),
)
const isDirty = computed(() => {
  if (isCreate.value) return Boolean(form.title.trim())
  return serializeContent(buildContent()) !== formSnapshot.value
})
const canRepublish = computed(
  () =>
    detail.value?.status === 'OFFLINE' &&
    detail.value.approvedContentVersion === detail.value.contentVersion &&
    !isDirty.value,
)
const canRenew = computed(
  () =>
    detail.value?.status === 'PUBLISHED' &&
    detail.value.effectiveVisibility === 'EXPIRED',
)
const formComplete = computed(
  () =>
    Boolean(form.employmentType) &&
    Boolean(form.city.trim()) &&
    Boolean(form.experienceLevel) &&
    Boolean(form.educationLevel) &&
    form.description.trim().length >= 10 &&
    form.requirements.trim().length >= 10 &&
    ((String(form.salaryMin).trim() !== '' &&
      String(form.salaryMax).trim() !== '') ||
      Boolean(form.salaryDescription.trim())),
)

function nullable(value: string): string | null {
  const normalized = value.trim()
  return normalized || null
}

function optionalNumber(value: string | number): number | null {
  const normalized = String(value).trim()
  return normalized ? Number(normalized) : null
}

function parseTags(value: string): string[] {
  const unique = new Map<string, string>()
  value
    .split(/[,，\n]/u)
    .map((tag) => tag.normalize('NFKC').trim())
    .filter(Boolean)
    .forEach((tag) => unique.set(tag.toLocaleLowerCase(), tag))
  return [...unique.values()]
}

function toInstant(value: string): string | null {
  return value ? new Date(value).toISOString() : null
}

function toLocalInput(value: string | null): string {
  if (!value) return ''
  const date = new Date(value)
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000)
  return local.toISOString().slice(0, 16)
}

function buildContent(): JobContent {
  return {
    title: form.title.trim(),
    employmentType: form.employmentType || null,
    city: nullable(form.city),
    address: nullable(form.address),
    salaryMin: optionalNumber(form.salaryMin),
    salaryMax: optionalNumber(form.salaryMax),
    salaryDescription: nullable(form.salaryDescription),
    experienceLevel: form.experienceLevel || null,
    educationLevel: form.educationLevel || null,
    majorRequirement: nullable(form.majorRequirement),
    description: nullable(form.description),
    requirements: nullable(form.requirements),
    responsibilities: nullable(form.responsibilities),
    urgent: form.urgent,
    expiresAt: toInstant(form.expiresAt),
    tags: parseTags(form.tags),
  }
}

function serializeContent(content: JobContent): string {
  return JSON.stringify(content)
}

function hydrate(value: EnterpriseJobDetail): void {
  form.title = value.title
  form.employmentType = value.employmentType ?? ''
  form.city = value.city ?? ''
  form.address = value.address ?? ''
  form.salaryMin = value.salaryMin?.toString() ?? ''
  form.salaryMax = value.salaryMax?.toString() ?? ''
  form.salaryDescription = value.salaryDescription ?? ''
  form.experienceLevel = value.experienceLevel ?? ''
  form.educationLevel = value.educationLevel ?? ''
  form.majorRequirement = value.majorRequirement ?? ''
  form.description = value.description ?? ''
  form.requirements = value.requirements ?? ''
  form.responsibilities = value.responsibilities ?? ''
  form.urgent = value.urgent
  form.expiresAt = toLocalInput(value.expiresAt)
  form.tags = value.tags.join('，')
  formSnapshot.value = serializeContent(buildContent())
}

function validate(requireComplete = false): boolean {
  fieldError.value = ''
  const content = buildContent()
  if (content.title.length < 2 || content.title.length > 100) {
    fieldError.value = '职位名称需填写 2 至 100 个字符。'
    return false
  }
  const lengthChecks: Array<[string, string | null, number]> = [
    ['城市', content.city, 50],
    ['详细地址', content.address, 255],
    ['薪资说明', content.salaryDescription, 100],
    ['专业要求', content.majorRequirement, 255],
    ['职位描述', content.description, 5000],
    ['任职要求', content.requirements, 5000],
    ['岗位职责', content.responsibilities, 5000],
  ]
  const invalidLength = lengthChecks.find(
    ([, value, max]) => value !== null && value.length > max,
  )
  if (invalidLength) {
    fieldError.value = `${invalidLength[0]}最多填写 ${invalidLength[2]} 个字符。`
    return false
  }
  if (
    (content.salaryMin === null) !== (content.salaryMax === null) ||
    (content.salaryMin !== null &&
      (content.salaryMin < 0 ||
        content.salaryMin > 1_000_000 ||
        content.salaryMax === null ||
        content.salaryMax < content.salaryMin ||
        content.salaryMax > 1_000_000))
  ) {
    fieldError.value = '薪资上下限需同时填写，且为 0 至 1000000 的有效区间。'
    return false
  }
  if (content.tags.length > 10 || content.tags.some((tag) => tag.length > 64)) {
    fieldError.value = '技能标签最多 10 个，每个最多 64 个字符。'
    return false
  }
  if (
    content.expiresAt &&
    new Date(content.expiresAt).getTime() <= Date.now()
  ) {
    fieldError.value = '职位有效期必须晚于当前时间。'
    return false
  }
  if (requireComplete && !formComplete.value) {
    fieldError.value =
      '提交审核前请补全类型、城市、经验、学历、薪资和至少 10 字的职位描述/任职要求。'
    return false
  }
  return true
}

async function redirectAfterPermissionLoss(): Promise<void> {
  pageState.value = 'forbidden'
  try {
    await authStore.refreshPermissions()
  } finally {
    await router.replace({ name: 'enterprise-profile' })
  }
}

async function load(): Promise<void> {
  if (isCreate.value) {
    detail.value = null
    pageState.value = 'success'
    return
  }
  const jobId = Number(route.params.jobId)
  if (!Number.isSafeInteger(jobId) || jobId <= 0) {
    pageState.value = 'notFound'
    return
  }

  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const result = await getEnterpriseJob(jobId, controller.signal)
    detail.value = result
    hydrate(result)
    pageState.value = 'success'
  } catch (error) {
    if (controller.signal.aborted) return
    if (error instanceof ApiError && error.status === 403) {
      await redirectAfterPermissionLoss()
      return
    }
    if (error instanceof ApiError && error.status === 404) {
      pageState.value = 'notFound'
    } else {
      pageState.value = 'error'
    }
    errorMessage.value = getErrorMessage(error)
  }
}

function applyResult(value: EnterpriseJobDetail, message: string): void {
  detail.value = value
  hydrate(value)
  successMessage.value = message
  errorMessage.value = ''
  fieldError.value = ''
  versionConflict.value = false
}

async function save(): Promise<void> {
  errorMessage.value = ''
  successMessage.value = ''
  versionConflict.value = false
  if (!validate()) return
  if (!isCreate.value && !isDirty.value) {
    successMessage.value = '职位内容没有变化，无需重复保存。'
    return
  }

  submitting.value = true
  try {
    const content = buildContent()
    if (isCreate.value) {
      const result = await createEnterpriseJob(
        content as EnterpriseJobCreateRequest,
        controller.signal,
      )
      applyResult(result, '职位草稿已创建。')
      await router.replace({
        name: 'enterprise-job-detail',
        params: { jobId: result.jobId },
      })
    } else if (detail.value) {
      const payload: EnterpriseJobUpdateRequest = {
        ...content,
        version: detail.value.version,
      }
      const result = await updateEnterpriseJob(
        detail.value.jobId,
        payload,
        controller.signal,
      )
      applyResult(result, '职位内容已保存。')
    }
  } catch (error) {
    if (controller.signal.aborted) return
    if (error instanceof ApiError && error.status === 403) {
      await redirectAfterPermissionLoss()
      return
    }
    versionConflict.value =
      error instanceof ApiError && error.code === 'JOB_VERSION_CONFLICT'
    errorMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

async function submitReview(): Promise<void> {
  const current = detail.value
  errorMessage.value = ''
  successMessage.value = ''
  if (!current || current.status !== 'DRAFT') return
  if (!validate(true)) return
  if (isDirty.value) {
    fieldError.value = '当前内容还有未保存修改，请先保存再提交审核。'
    return
  }

  submitting.value = true
  try {
    const result = await submitEnterpriseJobReview(
      current.jobId,
      current.version,
      controller.signal,
    )
    applyResult(result, '职位已提交审核。')
  } catch (error) {
    await handleActionError(error)
  } finally {
    submitting.value = false
  }
}

function openAction(type: ActionType): void {
  if (!detail.value || submitting.value) return
  actionType.value = type
  actionReason.value = ''
  actionError.value = ''
  const currentExpiry = detail.value.expiresAt
  actionExpiresAt.value =
    currentExpiry && new Date(currentExpiry).getTime() > Date.now()
      ? toLocalInput(currentExpiry)
      : ''
}

function closeAction(): void {
  if (submitting.value) return
  actionType.value = null
  actionError.value = ''
}

async function confirmAction(): Promise<void> {
  const current = detail.value
  const type = actionType.value
  if (!current || !type) return

  actionError.value = ''
  let expiresAt: string | null = null
  if (type !== 'OFFLINE' && actionExpiresAt.value) {
    expiresAt = toInstant(actionExpiresAt.value)
    if (!expiresAt || new Date(expiresAt).getTime() <= Date.now()) {
      actionError.value = '新的有效期必须晚于当前时间，留空表示长期有效。'
      return
    }
  }

  submitting.value = true
  try {
    const result =
      type === 'OFFLINE'
        ? await takeEnterpriseJobOffline(
            current.jobId,
            current.version,
            nullable(actionReason.value),
            controller.signal,
          )
        : await republishEnterpriseJob(
            current.jobId,
            current.version,
            expiresAt,
            controller.signal,
          )
    actionType.value = null
    applyResult(
      result,
      type === 'OFFLINE'
        ? '职位已下线。'
        : type === 'RENEW'
          ? '职位已续期并恢复公开。'
          : '职位已重新发布。',
    )
  } catch (error) {
    actionType.value = null
    await handleActionError(error)
  } finally {
    submitting.value = false
  }
}

async function handleActionError(error: unknown): Promise<void> {
  if (controller.signal.aborted) return
  if (error instanceof ApiError && error.status === 403) {
    await redirectAfterPermissionLoss()
    return
  }
  const message = getErrorMessage(error)
  const shouldRefresh =
    error instanceof ApiError &&
    [
      'JOB_VERSION_CONFLICT',
      'JOB_STATE_CONFLICT',
      'JOB_REVIEW_CHANGE_REQUIRED',
      'JOB_REVIEW_VERSION_CONFLICT',
      'JOB_REVIEW_EXPIRATION_CONFLICT',
      'JOB_APPROVED_CONTENT_REQUIRED',
      'JOB_COMPANY_NOT_APPROVED',
      'JOB_ENTERPRISE_ACCOUNT_INACTIVE',
    ].includes(error.code)
  if (shouldRefresh && detail.value) {
    try {
      const latest = await getEnterpriseJob(
        detail.value.jobId,
        controller.signal,
      )
      detail.value = latest
      hydrate(latest)
    } catch {
      // 保留原始领域错误；刷新失败可由用户使用页面重载入口处理。
    }
  }
  errorMessage.value = message
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

watch(actionType, async (type) => {
  if (!type) return
  await nextTick()
  confirmActionButton.value?.focus()
})

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="enterprise-job-editor-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          {{ isCreate ? 'Create job draft' : 'Job detail' }}
        </p>
        <h1 id="enterprise-job-editor-title">
          {{ isCreate ? '创建职位草稿' : detail?.title || '职位详情' }}
        </h1>
        <p>完善职位信息后保存草稿，确认无误即可提交平台审核。</p>
      </div>
      <RouterLink
        class="button button--secondary"
        to="/enterprise/jobs"
      >
        返回职位列表
      </RouterLink>
    </div>

    <div
      v-if="pageState === 'loading'"
      class="panel state-panel"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取职位详情…</strong>
    </div>
    <div
      v-else-if="pageState === 'notFound'"
      class="panel state-panel"
    >
      <strong>职位不存在或不属于当前企业</strong>
      <p>{{ errorMessage }}</p>
      <RouterLink
        class="button button--primary"
        to="/enterprise/jobs"
      >
        返回列表
      </RouterLink>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>职位管理权限已经失效</strong>
      <p>正在返回企业资料页。</p>
    </div>
    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>职位详情加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重新加载
      </button>
    </div>

    <template v-else>
      <div
        v-if="successMessage"
        class="notice notice--success"
        role="status"
      >
        {{ successMessage }}
      </div>
      <div
        v-if="errorMessage"
        class="notice notice--error"
        role="alert"
      >
        {{ errorMessage }}
        <button
          v-if="versionConflict"
          class="button button--secondary button--small notice-action"
          type="button"
          @click="load"
        >
          放弃本地输入并重新读取
        </button>
      </div>

      <section
        v-if="detail"
        class="panel job-status-overview"
        aria-label="职位状态概览"
      >
        <div>
          <span class="status-chip">{{ jobStatusLabels[detail.status] }}</span>
          <span
            class="status-chip"
            :class="{ 'status-chip--success': detail.effectiveVisibility === 'VISIBLE' }"
          >
            {{ visibilityLabels[detail.effectiveVisibility] }}
          </span>
        </div>
        <dl class="job-version-summary">
          <div>
            <dt>Job ID</dt>
            <dd>{{ detail.jobId }}</dd>
          </div>
          <div>
            <dt>职位编号</dt>
            <dd>#{{ detail.jobId }}</dd>
          </div>
          <div>
            <dt>职位状态</dt>
            <dd>{{ jobStatusLabels[detail.status] }}</dd>
          </div>
          <div>
            <dt>提交时间</dt>
            <dd>{{ detail.submittedAt ? formatTime(detail.submittedAt) : '尚未提交' }}</dd>
          </div>
          <div>
            <dt>公开状态</dt>
            <dd>{{ visibilityLabels[detail.effectiveVisibility] }}</dd>
          </div>
        </dl>
        <div
          v-if="detail.status === 'REJECTED'"
          class="notice notice--warning"
        >
          <strong>审核反馈</strong>
          <p>{{ detail.latestRejectionReason || '历史审核未保留理由' }}</p>
          <small>{{ formatTime(detail.latestRejectionAt) }}</small>
        </div>
        <div
          v-if="detail.status === 'PENDING_REVIEW'"
          class="notice notice--review"
        >
          <strong>审核中的内容只读</strong>
          <small>提交时间：{{ formatTime(detail.submittedAt) }}</small>
        </div>
      </section>

      <form
        class="panel form-panel"
        aria-label="职位内容表单"
        @submit.prevent="save"
      >
        <div class="form-grid">
          <label class="field">
            <span>职位名称 <b>*</b></span>
            <input
              v-model="form.title"
              name="title"
              maxlength="100"
              :disabled="!canEdit || submitting"
            >
          </label>
          <label class="field">
            <span>用工类型</span>
            <select
              v-model="form.employmentType"
              name="employmentType"
              :disabled="!canEdit || submitting"
            >
              <option value="">
                待补充
              </option>
              <option
                v-for="(label, value) in employmentTypeLabels"
                :key="value"
                :value="value"
              >
                {{ label }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>城市</span>
            <input
              v-model="form.city"
              name="city"
              maxlength="50"
              :disabled="!canEdit || submitting"
            >
          </label>
          <label class="field">
            <span>详细地址</span>
            <input
              v-model="form.address"
              name="address"
              maxlength="255"
              :disabled="!canEdit || submitting"
            >
          </label>
          <label class="field">
            <span>最低月薪</span>
            <input
              v-model="form.salaryMin"
              name="salaryMin"
              type="number"
              min="0"
              max="1000000"
              :disabled="!canEdit || submitting"
            >
          </label>
          <label class="field">
            <span>最高月薪</span>
            <input
              v-model="form.salaryMax"
              name="salaryMax"
              type="number"
              min="0"
              max="1000000"
              :disabled="!canEdit || submitting"
            >
          </label>
          <label class="field field--wide">
            <span>薪资说明</span>
            <input
              v-model="form.salaryDescription"
              name="salaryDescription"
              maxlength="100"
              placeholder="没有结构化薪资时，提交审核前必须填写"
              :disabled="!canEdit || submitting"
            >
          </label>
          <label class="field">
            <span>经验要求</span>
            <select
              v-model="form.experienceLevel"
              name="experienceLevel"
              :disabled="!canEdit || submitting"
            >
              <option value="">
                待补充
              </option>
              <option
                v-for="(label, value) in experienceLevelLabels"
                :key="value"
                :value="value"
              >
                {{ label }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>学历要求</span>
            <select
              v-model="form.educationLevel"
              name="educationLevel"
              :disabled="!canEdit || submitting"
            >
              <option value="">
                待补充
              </option>
              <option
                v-for="(label, value) in educationLevelLabels"
                :key="value"
                :value="value"
              >
                {{ label }}
              </option>
            </select>
          </label>
          <label class="field field--wide">
            <span>专业要求</span>
            <input
              v-model="form.majorRequirement"
              name="majorRequirement"
              maxlength="255"
              :disabled="!canEdit || submitting"
            >
          </label>
          <label class="field field--wide">
            <span>技能标签</span>
            <input
              v-model="form.tags"
              name="tags"
              placeholder="最多 10 个，用逗号分隔"
              :disabled="!canEdit || submitting"
            >
          </label>
          <label class="field field--wide">
            <span>职位描述</span>
            <textarea
              v-model="form.description"
              name="description"
              rows="6"
              maxlength="5000"
              :disabled="!canEdit || submitting"
            />
          </label>
          <label class="field field--wide">
            <span>任职要求</span>
            <textarea
              v-model="form.requirements"
              name="requirements"
              rows="6"
              maxlength="5000"
              :disabled="!canEdit || submitting"
            />
          </label>
          <label class="field field--wide">
            <span>岗位职责</span>
            <textarea
              v-model="form.responsibilities"
              name="responsibilities"
              rows="5"
              maxlength="5000"
              :disabled="!canEdit || submitting"
            />
          </label>
          <label class="field">
            <span>内容有效期</span>
            <input
              v-model="form.expiresAt"
              name="expiresAt"
              type="datetime-local"
              :disabled="!canEdit || submitting"
            >
            <small>留空表示长期；OFFLINE 重发使用独立有效期，不修改批准内容。</small>
          </label>
          <label class="checkbox-field">
            <input
              v-model="form.urgent"
              name="urgent"
              type="checkbox"
              :disabled="!canEdit || submitting"
            >
            <span>标记为急招（不绕过审核或排序）</span>
          </label>
        </div>

        <div
          v-if="fieldError"
          class="notice notice--error"
          role="alert"
        >
          {{ fieldError }}
        </div>

        <div class="form-actions">
          <span
            v-if="detail"
            class="version-note"
          >
            最近更新：{{ formatTime(detail.updatedAt) }}
          </span>
          <button
            v-if="canEdit"
            class="button button--secondary"
            type="submit"
            :disabled="submitting"
          >
            {{ isCreate ? '创建草稿' : '保存内容' }}
          </button>
          <button
            v-if="detail?.status === 'DRAFT'"
            class="button button--primary"
            type="button"
            :disabled="submitting || isDirty || !formComplete"
            @click="submitReview"
          >
            提交审核
          </button>
          <button
            v-if="detail?.status === 'PUBLISHED'"
            class="button button--danger"
            type="button"
            :disabled="submitting"
            @click="openAction('OFFLINE')"
          >
            下线职位
          </button>
          <button
            v-if="canRepublish"
            class="button button--primary"
            type="button"
            :disabled="submitting"
            @click="openAction('REPUBLISH')"
          >
            原内容重发
          </button>
          <button
            v-if="canRenew"
            class="button button--primary"
            type="button"
            :disabled="submitting"
            @click="openAction('RENEW')"
          >
            续期并恢复公开
          </button>
        </div>
      </form>

      <section
        v-if="detail"
        class="panel job-timeline"
        aria-labelledby="enterprise-job-events-title"
      >
        <div class="panel-heading">
          <div>
            <p class="eyebrow">
              Immutable events
            </p>
            <h2 id="enterprise-job-events-title">
              职位事件
            </h2>
          </div>
          <span>最近 {{ detail.events.length }} 条</span>
        </div>
        <ol v-if="detail.events.length">
          <li
            v-for="event in detail.events"
            :key="event.eventId"
          >
            <span class="timeline-dot" />
            <div>
              <strong>{{ jobEventLabels[event.eventType] }}</strong>
              <p>
                {{ event.beforeStatus ? jobStatusLabels[event.beforeStatus] : '无' }}
                → {{ jobStatusLabels[event.afterStatus] }}
              </p>
              <p v-if="event.reason">
                原因：{{ event.reason }}
              </p>
              <small>{{ formatTime(event.occurredAt) }}</small>
            </div>
          </li>
        </ol>
        <p
          v-else
          class="muted-text"
        >
          暂无事件记录。
        </p>
      </section>
    </template>

    <div
      v-if="actionType"
      class="dialog-backdrop"
      @click.self="closeAction"
    >
      <section
        class="confirm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="enterprise-job-action-title"
      >
        <h2 id="enterprise-job-action-title">
          {{
            actionType === 'OFFLINE'
              ? '确认下线职位'
              : actionType === 'RENEW'
                ? '确认续期职位'
                : '确认重新发布职位'
          }}
        </h2>
        <p v-if="actionType === 'OFFLINE'">
          下线后职位会立即从公开列表和详情隐藏，但不会删除内容或事件。
        </p>
        <p v-else>
          延长有效期不会修改职位内容，也不需要重新提交审核。
        </p>
        <label
          v-if="actionType === 'OFFLINE'"
          class="field"
        >
          <span>下线原因（可选）</span>
          <textarea
            v-model="actionReason"
            name="offlineReason"
            rows="3"
            maxlength="500"
          />
        </label>
        <label
          v-else
          class="field"
        >
          <span>新的有效期（留空表示长期）</span>
          <input
            v-model="actionExpiresAt"
            name="actionExpiresAt"
            type="datetime-local"
          >
        </label>
        <div
          v-if="actionError"
          class="notice notice--error"
          role="alert"
        >
          {{ actionError }}
        </div>
        <div class="dialog-actions">
          <button
            class="button button--secondary"
            type="button"
            :disabled="submitting"
            @click="closeAction"
          >
            取消
          </button>
          <button
            ref="confirmActionButton"
            class="button"
            :class="actionType === 'OFFLINE' ? 'button--danger' : 'button--primary'"
            type="button"
            :disabled="submitting"
            @click="confirmAction"
          >
            确认操作
          </button>
        </div>
      </section>
    </div>
  </section>
</template>
