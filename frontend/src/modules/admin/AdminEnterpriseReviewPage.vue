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
import type {
  AdminEnterpriseReviewDetail,
  AdminEnterpriseReviewSummary,
  CompanyReviewStatus,
  EnterpriseAccountStatus,
  EnterpriseReviewDecision,
} from '../../types/enterprise'
import {
  decideAdminEnterpriseReview,
  getAdminEnterpriseReview,
  listAdminEnterpriseReviews,
} from './adminEnterpriseReviewApi'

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
  reviewStatus: '' | CompanyReviewStatus
  accountStatus: '' | EnterpriseAccountStatus
}

const companyStatusLabels: Record<CompanyReviewStatus, string> = {
  DRAFT: '资料草稿',
  PENDING_REVIEW: '待审核',
  APPROVED: '已通过',
  REJECTED: '已拒绝',
}

const accountStatusLabels: Record<EnterpriseAccountStatus, string> = {
  PENDING_REVIEW: '账号待审核',
  ACTIVE: '账号正常',
  DISABLED: '账号已禁用',
}

const scaleLabels: Record<number, string> = {
  1: '1-49 人',
  2: '50-99 人',
  3: '100-499 人',
  4: '500-999 人',
  5: '1000 人以上',
}

const filters = reactive<ReviewFilters>({
  keyword: '',
  reviewStatus: 'PENDING_REVIEW',
  accountStatus: '',
})
const listState = ref<ListState>('loading')
const items = ref<AdminEnterpriseReviewSummary[]>([])
const page = ref(1)
const size = 20
const total = ref(0)
const listError = ref('')
const detailState = ref<DetailState>('idle')
const detail = ref<AdminEnterpriseReviewDetail | null>(null)
const selectedCompanyId = ref<number | null>(null)
const detailError = ref('')
const successMessage = ref('')
const actionMessage = ref('')
const dialogDecision = ref<EnterpriseReviewDecision | null>(null)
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
    detail.value?.reviewStatus === 'PENDING_REVIEW' &&
    detail.value.accountStatus !== 'DISABLED',
)

function normalizedKeyword(): string | undefined {
  return filters.keyword.trim() || undefined
}

async function loadList(options: { preserveSelection?: boolean } = {}): Promise<void> {
  const serial = ++listRequestSerial
  listState.value = 'loading'
  listError.value = ''
  try {
    const result = await listAdminEnterpriseReviews(
      {
        page: page.value,
        size,
        keyword: normalizedKeyword(),
        reviewStatus: filters.reviewStatus || undefined,
        accountStatus: filters.accountStatus || undefined,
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
      selectedCompanyId.value !== null &&
      !result.items.some((item) => item.companyId === selectedCompanyId.value)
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

async function loadDetail(companyId: number): Promise<void> {
  const serial = ++detailRequestSerial
  selectedCompanyId.value = companyId
  detailState.value = 'loading'
  detailError.value = ''
  actionMessage.value = ''
  try {
    const result = await getAdminEnterpriseReview(
      companyId,
      controller.signal,
    )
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
  selectedCompanyId.value = null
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
  filters.reviewStatus = 'PENDING_REVIEW'
  filters.accountStatus = ''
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

function openDecision(decision: EnterpriseReviewDecision): void {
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
  if (!current || !decision || !canReview.value) return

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
    const result = await decideAdminEnterpriseReview(
      current.companyId,
      {
        decision,
        reason: decision === 'REJECT' ? reason : null,
        profileVersion: current.profileVersion,
      },
      controller.signal,
    )
    detail.value = result
    detailState.value = 'success'
    successMessage.value =
      decision === 'APPROVE' ? '企业资料已通过审核。' : '企业资料已拒绝。'
    dialogDecision.value = null
    await loadList({ preserveSelection: true })
  } catch (error) {
    if (controller.signal.aborted) return
    const isConflict =
      error instanceof ApiError &&
      [
        'ENTERPRISE_REVIEW_VERSION_CONFLICT',
        'ENTERPRISE_REVIEW_STATE_CONFLICT',
        'ENTERPRISE_ACCOUNT_DISABLED',
      ].includes(error.code)
    const currentErrorMessage = getErrorMessage(error)
    dialogDecision.value = null
    if (isConflict) {
      await Promise.all([
        loadDetail(current.companyId),
        loadList({ preserveSelection: true }),
      ])
    }
    actionMessage.value = currentErrorMessage
  } finally {
    decisionSubmitting.value = false
  }
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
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
    aria-labelledby="admin-review-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Enterprise review
        </p>
        <h1 id="admin-review-title">
          企业审核
        </h1>
        <p>筛选已提交的企业资料，核对账号与 Company 状态后作出审核决定。</p>
      </div>
      <span class="review-total">共 {{ total }} 条记录</span>
    </div>

    <form
      class="panel review-filter"
      aria-label="企业审核筛选"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>关键词</span>
        <input
          v-model="filters.keyword"
          name="keyword"
          maxlength="100"
          placeholder="企业名称或账号"
        >
      </label>
      <label class="field">
        <span>Company 状态</span>
        <select
          v-model="filters.reviewStatus"
          name="reviewStatus"
        >
          <option value="">
            全部状态
          </option>
          <option value="DRAFT">
            资料草稿
          </option>
          <option value="PENDING_REVIEW">
            待审核
          </option>
          <option value="APPROVED">
            已通过
          </option>
          <option value="REJECTED">
            已拒绝
          </option>
        </select>
      </label>
      <label class="field">
        <span>账号状态</span>
        <select
          v-model="filters.accountStatus"
          name="accountStatus"
        >
          <option value="">
            全部状态
          </option>
          <option value="PENDING_REVIEW">
            账号待审核
          </option>
          <option value="ACTIVE">
            账号正常
          </option>
          <option value="DISABLED">
            账号已禁用
          </option>
        </select>
      </label>
      <div class="review-filter__actions">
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

    <div class="review-workbench">
      <section
        class="panel review-list-panel"
        aria-label="企业审核列表"
      >
        <div
          v-if="listState === 'loading'"
          class="state-panel review-state"
          aria-live="polite"
        >
          <span
            class="spinner"
            aria-hidden="true"
          />
          <strong>正在读取审核列表…</strong>
        </div>
        <div
          v-else-if="listState === 'forbidden'"
          class="state-panel review-state"
        >
          <strong>没有企业审核权限</strong>
          <p>{{ listError }}</p>
        </div>
        <div
          v-else-if="listState === 'error'"
          class="state-panel review-state"
        >
          <strong>审核列表加载失败</strong>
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
          <h2>没有符合条件的企业</h2>
          <p>可以调整筛选条件查看其他审核记录。</p>
          <button
            class="button button--secondary"
            type="button"
            @click="resetFilters"
          >
            恢复待审核列表
          </button>
        </div>
        <template v-else>
          <button
            v-for="item in items"
            :key="item.companyId"
            :class="[
              'review-list-item',
              { 'review-list-item--active': selectedCompanyId === item.companyId },
            ]"
            type="button"
            @click="loadDetail(item.companyId)"
          >
            <span
              v-if="item.logoUrl"
              class="review-list-logo"
            >
              <img
                :src="item.logoUrl"
                :alt="`${item.companyName} Logo`"
              >
            </span>
            <span
              v-else
              class="review-list-logo review-list-logo--placeholder"
              aria-hidden="true"
            >
              {{ item.companyName.slice(0, 1) }}
            </span>
            <span class="review-list-copy">
              <strong>{{ item.companyName }}</strong>
              <small>{{ item.username }} · 企业编号 #{{ item.companyId }}</small>
              <span class="badge-row">
                <span :class="['badge', `badge--company-${item.reviewStatus.toLowerCase()}`]">
                  {{ companyStatusLabels[item.reviewStatus] }}
                </span>
                <span :class="['badge', `badge--account-${item.accountStatus.toLowerCase()}`]">
                  {{ accountStatusLabels[item.accountStatus] }}
                </span>
              </span>
              <time>{{ formatTime(item.submittedAt || item.updatedAt) }}</time>
            </span>
          </button>

          <div class="pagination review-pagination">
            <button
              class="button button--secondary button--small"
              type="button"
              :disabled="page <= 1"
              @click="changePage(page - 1)"
            >
              上一页
            </button>
            <span>第 {{ page }} / {{ totalPages }} 页</span>
            <button
              class="button button--secondary button--small"
              type="button"
              :disabled="page >= totalPages"
              @click="changePage(page + 1)"
            >
              下一页
            </button>
          </div>
        </template>
      </section>

      <section
        class="panel review-detail-panel"
        aria-label="企业审核详情"
      >
        <div
          v-if="detailState === 'idle'"
          class="empty-panel review-state"
        >
          <span
            class="empty-icon"
            aria-hidden="true"
          >→</span>
          <h2>选择一家企业</h2>
          <p>查看企业资料、账号状态和提交的审核信息。</p>
        </div>
        <div
          v-else-if="detailState === 'loading'"
          class="state-panel review-state"
          aria-live="polite"
        >
          <span
            class="spinner"
            aria-hidden="true"
          />
          <strong>正在读取企业详情…</strong>
        </div>
        <div
          v-else-if="detailState === 'notFound'"
          class="state-panel review-state"
        >
          <strong>企业详情不存在</strong>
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
          <strong>没有查看审核详情的权限</strong>
          <p>{{ detailError }}</p>
        </div>
        <div
          v-else-if="detailState === 'error'"
          class="state-panel review-state"
        >
          <strong>企业详情加载失败</strong>
          <p>{{ detailError }}</p>
          <button
            v-if="selectedCompanyId"
            class="button button--primary"
            type="button"
            @click="loadDetail(selectedCompanyId)"
          >
            重新加载
          </button>
        </div>

        <template v-else-if="detail">
          <div class="review-detail-heading">
            <div>
              <p class="eyebrow">
                Company detail
              </p>
              <h2>{{ detail.name }}</h2>
              <p>{{ detail.username }}</p>
            </div>
            <div class="badge-row">
              <span :class="['badge', `badge--company-${detail.reviewStatus.toLowerCase()}`]">
                Company：{{ companyStatusLabels[detail.reviewStatus] }}
              </span>
              <span :class="['badge', `badge--account-${detail.accountStatus.toLowerCase()}`]">
                账号：{{ accountStatusLabels[detail.accountStatus] }}
              </span>
            </div>
          </div>

          <dl class="review-id-grid">
            <div>
              <dt>企业编号</dt>
              <dd>{{ detail.companyId }}</dd>
            </div>
            <div>
              <dt>企业账号 ID</dt>
              <dd>{{ detail.accountId }}</dd>
            </div>
            <div>
              <dt>账号状态</dt>
              <dd>{{ accountStatusLabels[detail.accountStatus] }}</dd>
            </div>
            <div>
              <dt>提交时间</dt>
              <dd>{{ formatTime(detail.submittedAt) }}</dd>
            </div>
          </dl>

          <div
            v-if="detail.accountStatus === 'DISABLED'"
            class="notice notice--error"
          >
            企业账号已禁用，只能查看资料，当前页面不提供账号启用或禁用入口。
          </div>
          <div
            v-if="actionMessage"
            class="notice notice--error"
            role="alert"
          >
            {{ actionMessage }}
          </div>

          <section class="review-detail-section">
            <h3>企业资料</h3>
            <dl class="company-data-grid">
              <div>
                <dt>所属行业</dt>
                <dd>{{ detail.industry || '—' }}</dd>
              </div>
              <div>
                <dt>所在城市</dt>
                <dd>{{ detail.city || '—' }}</dd>
              </div>
              <div>
                <dt>企业规模</dt>
                <dd>{{ detail.scaleCode ? scaleLabels[detail.scaleCode] : '—' }}</dd>
              </div>
              <div>
                <dt>更新时间</dt>
                <dd>{{ formatTime(detail.updatedAt) }}</dd>
              </div>
              <div class="company-data-grid__wide">
                <dt>详细地址</dt>
                <dd>{{ detail.address || '—' }}</dd>
              </div>
              <div class="company-data-grid__wide">
                <dt>企业官网</dt>
                <dd>
                  <a
                    v-if="detail.websiteUrl"
                    :href="detail.websiteUrl"
                    target="_blank"
                    rel="noreferrer"
                  >
                    {{ detail.websiteUrl }}
                  </a>
                  <template v-else>
                    —
                  </template>
                </dd>
              </div>
              <div class="company-data-grid__wide">
                <dt>招聘主页</dt>
                <dd>
                  <a
                    v-if="detail.recruitmentUrl"
                    :href="detail.recruitmentUrl"
                    target="_blank"
                    rel="noreferrer"
                  >
                    {{ detail.recruitmentUrl }}
                  </a>
                  <template v-else>
                    —
                  </template>
                </dd>
              </div>
              <div class="company-data-grid__wide">
                <dt>企业简介</dt>
                <dd class="preserve-lines">
                  {{ detail.description || '—' }}
                </dd>
              </div>
            </dl>
          </section>

          <section class="review-detail-section">
            <div class="review-section-heading">
              <h3>审核历史</h3>
              <span>{{ detail.reviewHistory.length }} 条</span>
            </div>
            <div
              v-if="!detail.reviewHistory.length"
              class="inline-empty review-history-empty"
            >
              暂无审核决定记录。
            </div>
            <ol
              v-else
              class="review-history"
            >
              <li
                v-for="entry in detail.reviewHistory"
                :key="`${entry.traceId}-${entry.reviewedAt}`"
              >
                <span
                  :class="[
                    'review-history-mark',
                    `review-history-mark--${entry.decision.toLowerCase()}`,
                  ]"
                />
                <div>
                  <strong>{{ entry.decision === 'APPROVE' ? '通过审核' : '拒绝审核' }}</strong>
                  <p>{{ entry.reason || '无补充说明' }}</p>
                  <small>
                    审核人 #{{ entry.reviewerPrincipalId }}
                    · {{ formatTime(entry.reviewedAt) }}
                  </small>
                </div>
              </li>
            </ol>
          </section>

          <div
            v-if="canReview"
            class="review-actions"
          >
            <span>请核对企业资料后作出审核决定。</span>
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
        </template>
      </section>
    </div>

    <div
      v-if="dialogDecision"
      class="dialog-backdrop"
      @keydown.esc="closeDecision"
      @click.self="closeDecision"
    >
      <section
        class="confirm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="admin-decision-dialog-title"
      >
        <p class="eyebrow">
          Review decision
        </p>
        <h2 id="admin-decision-dialog-title">
          {{ dialogDecision === 'APPROVE' ? '确认通过企业审核' : '填写拒绝理由' }}
        </h2>
        <p v-if="dialogDecision === 'APPROVE'">
          通过后企业即可使用职位发布和招聘管理功能，请确认资料真实完整。
        </p>
        <label
          v-else
          class="field decision-reason"
        >
          <span>拒绝理由 <b>*</b></span>
          <textarea
            v-model="rejectReason"
            name="rejectReason"
            rows="5"
            maxlength="500"
            placeholder="请说明需要修改的资料，至少 2 个字符"
          />
          <small>{{ rejectReason.trim().length }} / 500</small>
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
            :class="[
              'button',
              dialogDecision === 'REJECT' ? 'button--danger' : 'button--primary',
            ]"
            type="button"
            :disabled="decisionSubmitting"
            @click="submitDecision"
          >
            {{ decisionSubmitting ? '正在提交…' : '确认决定' }}
          </button>
        </div>
      </section>
    </div>
  </section>
</template>
