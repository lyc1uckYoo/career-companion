<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import {
  interviewMethodLabels,
  interviewResponseLabels,
  interviewStatusLabels,
  type InterviewMethod,
  type InterviewSort,
  type InterviewStatus,
  type InterviewSummary,
} from '../../types/interview'
import {
  codePointLength,
  formatShanghaiTime,
  toShanghaiOffsetDateTime,
} from '../../utils/dateTime'
import { listEnterpriseInterviews } from './interviewApi'

type PageState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'

const filters = reactive<{
  status: '' | InterviewStatus
  method: '' | InterviewMethod
  jobId: string
  keyword: string
  dateFrom: string
  dateTo: string
  sort: InterviewSort
}>({
  status: '',
  method: '',
  jobId: '',
  keyword: '',
  dateFrom: '',
  dateTo: '',
  sort: 'TIME_ASC',
})
const items = ref<InterviewSummary[]>([])
const pageState = ref<PageState>('loading')
const page = ref(1)
const size = 20
const total = ref(0)
const errorMessage = ref('')
const filterMessage = ref('')
const controller = new AbortController()
let requestSerial = 0

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

function queryValues() {
  const dateFrom = filters.dateFrom
    ? toShanghaiOffsetDateTime(filters.dateFrom)
    : undefined
  const dateTo = filters.dateTo
    ? toShanghaiOffsetDateTime(filters.dateTo)
    : undefined
  const jobText = filters.jobId.trim()
  const jobId = jobText && /^\d+$/.test(jobText) ? Number(jobText) : undefined
  const keyword = filters.keyword.trim()
  if (
    (filters.dateFrom && !dateFrom) ||
    (filters.dateTo && !dateTo) ||
    (dateFrom && dateTo && new Date(dateFrom) >= new Date(dateTo)) ||
    (
      jobText &&
      (!jobId || !Number.isSafeInteger(jobId) || jobId <= 0)
    ) ||
    codePointLength(keyword) > 100
  ) {
    filterMessage.value =
      codePointLength(keyword) > 100
        ? '关键词不能超过 100 个 Unicode 字符。'
        : '请检查职位 ID 与半开时间区间。'
    return null
  }
  filterMessage.value = ''
  return {
    status: filters.status || undefined,
    method: filters.method || undefined,
    jobId,
    keyword: keyword || undefined,
    dateFrom,
    dateTo,
    sort: filters.sort,
  }
}

async function load(): Promise<void> {
  const query = queryValues()
  if (!query) return
  const serial = ++requestSerial
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const result = await listEnterpriseInterviews(
      { page: page.value, size, ...query },
      controller.signal,
    )
    if (serial !== requestSerial) return
    items.value = result.items
    page.value = result.page
    total.value = result.total
    pageState.value = result.items.length ? 'success' : 'empty'
  } catch (error) {
    if (controller.signal.aborted || serial !== requestSerial) return
    pageState.value =
      error instanceof ApiError && error.status === 403 ? 'forbidden' : 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

function applyFilters(): void {
  page.value = 1
  void load()
}

function resetFilters(): void {
  Object.assign(filters, {
    status: '',
    method: '',
    jobId: '',
    keyword: '',
    dateFrom: '',
    dateTo: '',
    sort: 'TIME_ASC',
  })
  applyFilters()
}

function changePage(next: number): void {
  if (next < 1 || next > totalPages.value || next === page.value) return
  page.value = next
  void load()
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="enterprise-interviews-title"
  >
    <div class="page-heading">
      <p class="eyebrow">
        Interview operations
      </p>
      <h1 id="enterprise-interviews-title">
        面试管理
      </h1>
      <p>统一查看本企业的面试安排、候选人回复和后续处理进度。</p>
    </div>
    <form
      class="panel application-filter interview-filter"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>关键词</span>
        <input
          v-model="filters.keyword"
          placeholder="候选人、邮箱或职位"
        >
      </label>
      <label class="field">
        <span>职位 ID</span>
        <input
          v-model="filters.jobId"
          inputmode="numeric"
          placeholder="可选"
        >
      </label>
      <label class="field">
        <span>状态</span>
        <select v-model="filters.status">
          <option value="">
            全部状态
          </option>
          <option
            v-for="(label, value) in interviewStatusLabels"
            :key="value"
            :value="value"
          >
            {{ label }}
          </option>
        </select>
      </label>
      <label class="field">
        <span>方式</span>
        <select v-model="filters.method">
          <option value="">
            全部方式
          </option>
          <option
            v-for="(label, value) in interviewMethodLabels"
            :key="value"
            :value="value"
          >
            {{ label }}
          </option>
        </select>
      </label>
      <label class="field">
        <span>开始时间（含）</span>
        <input
          v-model="filters.dateFrom"
          type="datetime-local"
          step="1"
        >
      </label>
      <label class="field">
        <span>结束时间（不含）</span>
        <input
          v-model="filters.dateTo"
          type="datetime-local"
          step="1"
        >
      </label>
      <label class="field">
        <span>排序</span>
        <select v-model="filters.sort">
          <option value="TIME_ASC">
            时间升序
          </option>
          <option value="TIME_DESC">
            时间降序
          </option>
        </select>
      </label>
      <div class="application-filter__actions">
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
    <p
      v-if="filterMessage"
      class="notice notice--error"
      role="alert"
    >
      {{ filterMessage }}
    </p>

    <div
      v-if="pageState === 'loading'"
      class="panel state-panel"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取面试记录…</strong>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有企业面试读取权限</strong>
      <p>{{ errorMessage }}</p>
    </div>
    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>面试列表加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重新加载
      </button>
    </div>
    <div
      v-else-if="pageState === 'empty'"
      class="panel empty-panel"
    >
      <h2>没有符合条件的面试</h2>
      <p>可调整筛选，或从已进入面试阶段的候选人详情创建排期。</p>
    </div>

    <template v-else>
      <div class="application-list">
        <article
          v-for="interview in items"
          :key="interview.id"
          class="panel application-list-item"
        >
          <div>
            <div class="job-title-line">
              <h2>{{ interview.applicantName }}</h2>
              <span class="status-chip">
                {{ interviewStatusLabels[interview.status] }}
              </span>
            </div>
            <p>{{ interview.jobTitle }} · 第 {{ interview.roundNo }} 轮</p>
          </div>
          <dl class="application-list-item__facts">
            <div>
              <dt>开始时间</dt>
              <dd>{{ formatShanghaiTime(interview.scheduledStartAt) }}</dd>
            </div>
            <div>
              <dt>方式</dt>
              <dd>{{ interviewMethodLabels[interview.method] }}</dd>
            </div>
            <div>
              <dt>确认状态</dt>
              <dd>{{ interviewResponseLabels[interview.applicantResponse] }}</dd>
            </div>
          </dl>
          <RouterLink
            class="button button--secondary button--small"
            :to="`/enterprise/interviews/${interview.id}`"
          >
            查看详情
          </RouterLink>
        </article>
      </div>
      <nav
        v-if="totalPages > 1"
        class="pagination"
        aria-label="企业面试分页"
      >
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
      </nav>
    </template>
  </section>
</template>
