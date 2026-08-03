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
import { ApiError, getErrorMessage } from '../../services/httpClient'
import {
  educationLevelLabels,
  employmentTypeLabels,
  experienceLevelLabels,
  jobEventLabels,
  jobStatusLabels,
  type AdminJobReviewDetail,
  type AdminJobReviewSummary,
  type EmploymentType,
  type JobLifecycleStatus,
  type JobReviewDecision,
} from '../../types/job'
import type {
  CompanyReviewStatus,
  EnterpriseAccountStatus,
} from '../../types/enterprise'
import {
  decideAdminJobReview,
  getAdminJobReview,
  listAdminJobReviews,
} from './adminJobReviewApi'

type ListState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'
type DetailState =
  | 'idle'
  | 'loading'
  | 'success'
  | 'error'
  | 'notFound'
  | 'forbidden'

interface ReviewFilters {
  keyword: string
  status: '' | JobLifecycleStatus
  employmentType: '' | EmploymentType
  city: string
}

const filters = reactive<ReviewFilters>({
  keyword: '',
  status: 'PENDING_REVIEW',
  employmentType: '',
  city: '',
})

const companyStatusLabels: Record<CompanyReviewStatus, string> = {
  DRAFT: '资料草稿',
  PENDING_REVIEW: '资料待审核',
  APPROVED: '资料已通过',
  REJECTED: '资料已拒绝',
}

const accountStatusLabels: Record<EnterpriseAccountStatus, string> = {
  PENDING_REVIEW: '账号待审核',
  ACTIVE: '账号正常',
  DISABLED: '账号已禁用',
}
const listState = ref<ListState>('loading')
const items = ref<AdminJobReviewSummary[]>([])
const page = ref(1)
const size = 20
const total = ref(0)
const listError = ref('')
const detailState = ref<DetailState>('idle')
const detail = ref<AdminJobReviewDetail | null>(null)
const selectedJobId = ref<number | null>(null)
const detailError = ref('')
const successMessage = ref('')
const actionMessage = ref('')
const dialogDecision = ref<JobReviewDecision | null>(null)
const rejectReason = ref('')
const rejectReasonError = ref('')
const decisionSubmitting = ref(false)
const confirmDecisionButton = ref<HTMLButtonElement | null>(null)
const controller = new AbortController()
let listRequestSerial = 0
let detailRequestSerial = 0

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))
const canReview = computed(
  () =>
    detail.value?.status === 'PENDING_REVIEW' &&
    detail.value.submittedContentVersion !== null,
)

function optional(value: string): string | undefined {
  return value.trim() || undefined
}

async function loadList(
  options: { preserveSelection?: boolean } = {},
): Promise<void> {
  const serial = ++listRequestSerial
  listState.value = 'loading'
  listError.value = ''
  try {
    const result = await listAdminJobReviews(
      {
        page: page.value,
        size,
        keyword: optional(filters.keyword),
        status: filters.status,
        employmentType: filters.employmentType || undefined,
        city: optional(filters.city),
      },
      controller.signal,
    )
    if (serial !== listRequestSerial) return
    items.value = result.items
    page.value = result.page
    total.value = result.total
    listState.value = result.items.length ? 'success' : 'empty'
    if (
      !options.preserveSelection &&
      selectedJobId.value !== null &&
      !result.items.some((item) => item.jobId === selectedJobId.value)
    ) {
      clearDetail()
    }
  } catch (error) {
    if (controller.signal.aborted || serial !== listRequestSerial) return
    listState.value =
      error instanceof ApiError && error.status === 403
        ? 'forbidden'
        : 'error'
    listError.value = getErrorMessage(error)
  }
}

async function loadDetail(jobId: number): Promise<void> {
  const serial = ++detailRequestSerial
  selectedJobId.value = jobId
  detailState.value = 'loading'
  detailError.value = ''
  actionMessage.value = ''
  try {
    const result = await getAdminJobReview(jobId, controller.signal)
    if (serial !== detailRequestSerial) return
    detail.value = result
    detailState.value = 'success'
  } catch (error) {
    if (controller.signal.aborted || serial !== detailRequestSerial) return
    if (error instanceof ApiError && error.status === 404) {
      detailState.value = 'notFound'
    } else if (error instanceof ApiError && error.status === 403) {
      detailState.value = 'forbidden'
    } else {
      detailState.value = 'error'
    }
    detailError.value = getErrorMessage(error)
  }
}

function clearDetail(): void {
  detailRequestSerial += 1
  selectedJobId.value = null
  detail.value = null
  detailState.value = 'idle'
  detailError.value = ''
  actionMessage.value = ''
}

function applyFilters(): void {
  page.value = 1
  clearDetail()
  void loadList()
}

function resetFilters(): void {
  filters.keyword = ''
  filters.status = 'PENDING_REVIEW'
  filters.employmentType = ''
  filters.city = ''
  applyFilters()
}

function changePage(nextPage: number): void {
  if (
    nextPage < 1 ||
    nextPage > totalPages.value ||
    nextPage === page.value
  ) {
    return
  }
  page.value = nextPage
  clearDetail()
  void loadList()
}

function openDecision(decision: JobReviewDecision): void {
  if (!canReview.value || decisionSubmitting.value) return
  dialogDecision.value = decision
  rejectReason.value = ''
  rejectReasonError.value = ''
  actionMessage.value = ''
}

function closeDecision(): void {
  if (decisionSubmitting.value) return
  dialogDecision.value = null
  rejectReason.value = ''
  rejectReasonError.value = ''
}

async function submitDecision(): Promise<void> {
  const current = detail.value
  const decision = dialogDecision.value
  if (
    !current ||
    !decision ||
    !canReview.value ||
    current.submittedContentVersion === null
  ) {
    return
  }

  const reason = rejectReason.value.trim()
  rejectReasonError.value = ''
  if (decision === 'REJECT' && (reason.length < 2 || reason.length > 500)) {
    rejectReasonError.value = '拒绝理由需填写 2 至 500 个字符。'
    return
  }

  decisionSubmitting.value = true
  actionMessage.value = ''
  successMessage.value = ''
  try {
    const result = await decideAdminJobReview(
      current.jobId,
      {
        decision,
        reason: decision === 'REJECT' ? reason : null,
        version: current.version,
        submittedContentVersion: current.submittedContentVersion,
      },
      controller.signal,
    )
    detail.value = result
    detailState.value = 'success'
    successMessage.value =
      decision === 'APPROVE' ? '职位已通过审核并发布。' : '职位已拒绝。'
    dialogDecision.value = null
    await loadList({ preserveSelection: true })
  } catch (error) {
    if (controller.signal.aborted) return
    const isConflict =
      error instanceof ApiError &&
      [
        'JOB_VERSION_CONFLICT',
        'JOB_STATE_CONFLICT',
        'JOB_REVIEW_VERSION_CONFLICT',
        'JOB_REVIEW_EXPIRATION_CONFLICT',
        'JOB_COMPANY_NOT_APPROVED',
        'JOB_ENTERPRISE_ACCOUNT_INACTIVE',
      ].includes(error.code)
    const message = getErrorMessage(error)
    dialogDecision.value = null
    if (isConflict) {
      await Promise.all([
        loadDetail(current.jobId),
        loadList({ preserveSelection: true }),
      ])
    }
    actionMessage.value = message
  } finally {
    decisionSubmitting.value = false
  }
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

function formatSalary(value: AdminJobReviewDetail): string {
  if (value.salaryMin !== null && value.salaryMax !== null) {
    return `${value.salaryMin}-${value.salaryMax} 元/月`
  }
  return value.salaryDescription || '薪资面议'
}

watch(dialogDecision, async (decision) => {
  if (!decision) return
  await nextTick()
  confirmDecisionButton.value?.focus()
})

onMounted(() => loadList())
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="admin-job-review-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Job review
        </p>
        <h1 id="admin-job-review-title">
          职位审核
        </h1>
        <p>默认按最早提交优先处理待审职位，并核对职位、Company 和企业账号三类事实。</p>
      </div>
      <span class="review-total">共 {{ total }} 条记录</span>
    </div>

    <form
      class="panel job-filter"
      aria-label="职位审核筛选"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>关键词</span>
        <input
          v-model="filters.keyword"
          name="keyword"
          maxlength="100"
          placeholder="职位、企业或账号"
        >
      </label>
      <label class="field">
        <span>职位状态</span>
        <select
          v-model="filters.status"
          name="status"
        >
          <option value="">
            全部状态
          </option>
          <option
            v-for="(label, value) in jobStatusLabels"
            :key="value"
            :value="value"
          >
            {{ label }}
          </option>
        </select>
      </label>
      <label class="field">
        <span>用工类型</span>
        <select
          v-model="filters.employmentType"
          name="employmentType"
        >
          <option value="">
            全部类型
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
          v-model="filters.city"
          name="city"
          maxlength="50"
          placeholder="例如：上海"
        >
      </label>
      <div class="job-filter__actions">
        <button
          class="button button--secondary"
          type="button"
          @click="resetFilters"
        >
          重置
        </button>
        <button
          class="button button--primary"
          type="submit"
        >
          筛选
        </button>
      </div>
    </form>

    <div
      v-if="successMessage"
      class="notice notice--success"
      role="status"
    >
      {{ successMessage }}
    </div>

    <div class="review-workbench job-review-workbench">
      <section
        class="panel review-list-panel"
        aria-label="职位审核列表"
      >
        <div
          v-if="listState === 'loading'"
          class="state-panel review-state"
        >
          <span
            class="spinner"
            aria-hidden="true"
          />
          <strong>正在读取职位审核队列…</strong>
        </div>
        <div
          v-else-if="listState === 'forbidden'"
          class="state-panel review-state"
        >
          <strong>没有职位审核权限</strong>
          <p>{{ listError }}</p>
        </div>
        <div
          v-else-if="listState === 'error'"
          class="state-panel review-state"
        >
          <strong>职位审核列表加载失败</strong>
          <p>{{ listError }}</p>
          <button
            class="button button--primary"
            type="button"
            @click="loadList()"
          >
            重新加载
          </button>
        </div>
        <div
          v-else-if="listState === 'empty'"
          class="empty-panel review-state"
        >
          <span
            class="empty-icon"
            aria-hidden="true"
          >✓</span>
          <h2>没有符合条件的职位</h2>
          <p>可以调整状态或筛选条件查看其他记录。</p>
        </div>
        <template v-else>
          <button
            v-for="job in items"
            :key="job.jobId"
            class="review-list-item job-review-list-item"
            :class="{ 'review-list-item--active': selectedJobId === job.jobId }"
            type="button"
            @click="loadDetail(job.jobId)"
          >
            <span class="review-list-item__top">
              <strong>{{ job.title }}</strong>
              <span class="status-chip">{{ jobStatusLabels[job.status] }}</span>
            </span>
            <span>{{ job.companyName }} · {{ job.city || '城市待补充' }}</span>
            <span>
              {{ job.employmentType ? employmentTypeLabels[job.employmentType] : '类型待补充' }}
              · 账号 {{ job.accountStatus }}
            </span>
            <small>
              {{ job.status === 'PENDING_REVIEW' ? '提交' : '更新' }}：
              {{ formatTime(job.status === 'PENDING_REVIEW' ? job.submittedAt : job.updatedAt) }}
            </small>
          </button>
          <nav
            v-if="totalPages > 1"
            class="pagination pagination--compact"
            aria-label="职位审核分页"
          >
            <button
              class="button button--secondary button--small"
              type="button"
              :disabled="page <= 1"
              @click="changePage(page - 1)"
            >
              上一页
            </button>
            <span>{{ page }} / {{ totalPages }}</span>
            <button
              class="button button--secondary button--small"
              type="button"
              :disabled="page >= totalPages"
              @click="changePage(page + 1)"
            >
              下一页
            </button>
          </nav>
        </template>
      </section>

      <section
        class="panel review-detail-panel job-review-detail"
        aria-label="职位审核详情"
      >
        <div
          v-if="detailState === 'idle'"
          class="state-panel review-state"
        >
          <strong>选择一条职位记录</strong>
          <p>查看企业提交的职位内容、发布资格和审核记录。</p>
        </div>
        <div
          v-else-if="detailState === 'loading'"
          class="state-panel review-state"
        >
          <span
            class="spinner"
            aria-hidden="true"
          />
          <strong>正在读取职位详情…</strong>
        </div>
        <div
          v-else-if="detailState === 'notFound'"
          class="state-panel review-state"
        >
          <strong>职位已不存在</strong>
          <p>{{ detailError }}</p>
          <button
            class="button button--secondary"
            type="button"
            @click="clearDetail"
          >
            返回列表
          </button>
        </div>
        <div
          v-else-if="detailState === 'forbidden'"
          class="state-panel review-state"
        >
          <strong>没有查看职位审核详情的权限</strong>
          <p>{{ detailError }}</p>
        </div>
        <div
          v-else-if="detailState === 'error'"
          class="state-panel review-state"
        >
          <strong>职位详情加载失败</strong>
          <p>{{ detailError }}</p>
          <button
            v-if="selectedJobId"
            class="button button--primary"
            type="button"
            @click="loadDetail(selectedJobId)"
          >
            重新加载
          </button>
        </div>

        <template v-else-if="detail">
          <div class="review-detail-heading">
            <div>
              <p class="eyebrow">
                Job #{{ detail.jobId }}
              </p>
              <h2>{{ detail.title }}</h2>
              <p>{{ detail.companyName }} · Company #{{ detail.companyId }}</p>
            </div>
            <span class="status-chip">{{ jobStatusLabels[detail.status] }}</span>
          </div>

          <div
            v-if="actionMessage"
            class="notice notice--error"
            role="alert"
          >
            {{ actionMessage }}
          </div>

          <dl class="review-facts job-review-facts">
            <div>
              <dt>Company 状态</dt>
              <dd>{{ companyStatusLabels[detail.companyReviewStatus] }}</dd>
            </div>
            <div>
              <dt>企业账号</dt>
              <dd>#{{ detail.enterpriseAccountId ?? '—' }} · {{ detail.username || '—' }}</dd>
            </div>
            <div>
              <dt>账号状态</dt>
              <dd>{{ detail.accountStatus ? accountStatusLabels[detail.accountStatus] : '—' }}</dd>
            </div>
            <div>
              <dt>职位编号</dt>
              <dd>#{{ detail.jobId }}</dd>
            </div>
            <div>
              <dt>当前状态</dt>
              <dd>{{ jobStatusLabels[detail.status] }}</dd>
            </div>
            <div>
              <dt>提交时间</dt>
              <dd>{{ formatTime(detail.submittedAt) }}</dd>
            </div>
            <div>
              <dt>工作地址</dt>
              <dd>{{ detail.address || '—' }}</dd>
            </div>
            <div>
              <dt>专业要求</dt>
              <dd>{{ detail.majorRequirement || '不限' }}</dd>
            </div>
            <div>
              <dt>职位有效期</dt>
              <dd>{{ formatTime(detail.expiresAt) }}</dd>
            </div>
            <div>
              <dt>发布时间</dt>
              <dd>{{ formatTime(detail.publishedAt) }}</dd>
            </div>
            <div>
              <dt>下线时间</dt>
              <dd>{{ formatTime(detail.offlineAt) }}</dd>
            </div>
            <div>
              <dt>急招标记</dt>
              <dd>{{ detail.urgent ? '是' : '否' }}</dd>
            </div>
          </dl>

          <div class="job-detail-summary">
            <span>{{ detail.employmentType ? employmentTypeLabels[detail.employmentType] : '类型待补充' }}</span>
            <span>{{ detail.city || '城市待补充' }}</span>
            <span>{{ detail.experienceLevel ? experienceLevelLabels[detail.experienceLevel] : '经验待补充' }}</span>
            <span>{{ detail.educationLevel ? educationLevelLabels[detail.educationLevel] : '学历待补充' }}</span>
            <strong>{{ formatSalary(detail) }}</strong>
          </div>

          <div class="job-tags">
            <span
              v-for="tag in detail.tags"
              :key="tag"
              class="job-tag"
            >
              {{ tag }}
            </span>
          </div>

          <div class="job-copy-sections">
            <section>
              <h3>职位描述</h3>
              <p>{{ detail.description || '—' }}</p>
            </section>
            <section>
              <h3>任职要求</h3>
              <p>{{ detail.requirements || '—' }}</p>
            </section>
            <section>
              <h3>岗位职责</h3>
              <p>{{ detail.responsibilities || '—' }}</p>
            </section>
          </div>

          <div
            v-if="canReview"
            class="review-actions"
          >
            <button
              class="button button--danger"
              type="button"
              :disabled="decisionSubmitting"
              @click="openDecision('REJECT')"
            >
              拒绝
            </button>
            <button
              class="button button--primary"
              type="button"
              :disabled="decisionSubmitting"
              @click="openDecision('APPROVE')"
            >
              通过
            </button>
          </div>

          <section
            class="job-timeline job-timeline--embedded"
            aria-labelledby="admin-job-events-title"
          >
            <div class="panel-heading">
              <h3 id="admin-job-events-title">
                职位事件
              </h3>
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
                    · v{{ event.jobVersionAfter }}
                  </p>
                  <p v-if="event.reason">
                    原因：{{ event.reason }}
                  </p>
                  <small>
                    {{ event.operatorPrincipalType }} #{{ event.operatorPrincipalId }}
                    · {{ formatTime(event.occurredAt) }}
                  </small>
                </div>
              </li>
            </ol>
          </section>
        </template>
      </section>
    </div>

    <div
      v-if="dialogDecision"
      class="dialog-backdrop"
      @click.self="closeDecision"
    >
      <section
        class="confirm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="job-decision-title"
      >
        <h2 id="job-decision-title">
          {{ dialogDecision === 'APPROVE' ? '确认通过职位审核' : '确认拒绝职位审核' }}
        </h2>
        <p v-if="dialogDecision === 'APPROVE'">
          通过后职位将进入已发布状态，满足公开条件后即可在职位大厅展示。
        </p>
        <label
          v-else
          class="field"
        >
          <span>拒绝理由 <b>*</b></span>
          <textarea
            v-model="rejectReason"
            name="rejectReason"
            rows="4"
            maxlength="500"
            placeholder="请填写 2 至 500 个字符"
          />
        </label>
        <div
          v-if="rejectReasonError"
          class="notice notice--error"
          role="alert"
        >
          {{ rejectReasonError }}
        </div>
        <div class="dialog-actions">
          <button
            class="button button--secondary"
            type="button"
            :disabled="decisionSubmitting"
            @click="closeDecision"
          >
            取消
          </button>
          <button
            ref="confirmDecisionButton"
            class="button"
            :class="dialogDecision === 'APPROVE' ? 'button--primary' : 'button--danger'"
            type="button"
            :disabled="decisionSubmitting"
            @click="submitDecision"
          >
            确认决定
          </button>
        </div>
      </section>
    </div>
  </section>
</template>
