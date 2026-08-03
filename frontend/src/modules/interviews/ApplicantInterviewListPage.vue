<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import {
  interviewMethodLabels,
  interviewResponseLabels,
  interviewStatusLabels,
  type InterviewStatus,
  type InterviewSummary,
} from '../../types/interview'
import {
  formatShanghaiTime,
  toShanghaiOffsetDateTime,
} from '../../utils/dateTime'
import { listApplicantInterviews } from './interviewApi'

type PageState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'

const filters = reactive<{
  status: '' | InterviewStatus
  dateFrom: string
  dateTo: string
}>({ status: '', dateFrom: '', dateTo: '' })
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

function parsedRange(): { dateFrom?: string; dateTo?: string } | null {
  const dateFrom = filters.dateFrom
    ? toShanghaiOffsetDateTime(filters.dateFrom)
    : undefined
  const dateTo = filters.dateTo
    ? toShanghaiOffsetDateTime(filters.dateTo)
    : undefined
  if (
    (filters.dateFrom && !dateFrom) ||
    (filters.dateTo && !dateTo) ||
    (dateFrom && dateTo && new Date(dateFrom) >= new Date(dateTo))
  ) {
    filterMessage.value = '时间范围必须有效，且结束时间严格晚于开始时间。'
    return null
  }
  filterMessage.value = ''
  return { dateFrom, dateTo }
}

async function load(): Promise<void> {
  const range = parsedRange()
  if (!range) return
  const serial = ++requestSerial
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const result = await listApplicantInterviews(
      {
        page: page.value,
        size,
        status: filters.status || undefined,
        ...range,
      },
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
  filters.status = ''
  filters.dateFrom = ''
  filters.dateTo = ''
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
    aria-labelledby="applicant-interviews-title"
  >
    <div class="page-heading">
      <p class="eyebrow">
        Interview schedule
      </p>
      <h1 id="applicant-interviews-title">
        我的面试
      </h1>
      <p>查看每轮面试时间、参与方式和确认结果，及时安排求职日程。</p>
    </div>

    <form
      class="panel application-filter interview-filter"
      @submit.prevent="applyFilters"
    >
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
      <strong>正在读取面试安排…</strong>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有本人面试访问权限</strong>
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
      <p>面试阶段不代表已经排期；企业创建排期后会在此显示。</p>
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
              <h2>{{ interview.jobTitle }}</h2>
              <span class="status-chip">
                {{ interviewStatusLabels[interview.status] }}
              </span>
            </div>
            <p>{{ interview.companyName }} · 第 {{ interview.roundNo }} 轮</p>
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
            :to="`/app/interviews/${interview.id}`"
          >
            查看详情
          </RouterLink>
        </article>
      </div>
      <nav
        v-if="totalPages > 1"
        class="pagination"
        aria-label="本人面试分页"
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
