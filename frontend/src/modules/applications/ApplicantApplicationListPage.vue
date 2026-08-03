<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import {
  applicationStatusLabels,
  type ApplicantApplicationSummary,
  type ApplicationStatus,
} from '../../types/application'
import { listApplicantApplications } from './applicationApi'

type PageState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'

const filters = reactive<{
  status: '' | ApplicationStatus
  keyword: string
}>({
  status: '',
  keyword: '',
})
const pageState = ref<PageState>('loading')
const items = ref<ApplicantApplicationSummary[]>([])
const page = ref(1)
const size = 20
const total = ref(0)
const errorMessage = ref('')
const controller = new AbortController()
let requestSerial = 0

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

function optional(value: string): string | undefined {
  return value.trim() || undefined
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

async function load(): Promise<void> {
  const serial = ++requestSerial
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const response = await listApplicantApplications(
      {
        page: page.value,
        size,
        status: filters.status || undefined,
        keyword: optional(filters.keyword),
      },
      controller.signal,
    )
    if (serial !== requestSerial) return
    items.value = response.items
    page.value = response.page
    total.value = response.total
    pageState.value = response.items.length ? 'success' : 'empty'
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
  filters.keyword = ''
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
  void load()
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="applicant-applications-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Application progress
        </p>
        <h1 id="applicant-applications-title">
          我的投递
        </h1>
        <p>跟踪每份申请的最新进度，查看投递内容，并在允许时撤回申请。</p>
      </div>
      <RouterLink
        class="button button--primary"
        to="/jobs"
      >
        浏览职位
      </RouterLink>
    </div>

    <form
      class="panel application-filter"
      aria-label="本人投递筛选"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>关键词</span>
        <input
          v-model="filters.keyword"
          maxlength="100"
          name="keyword"
          placeholder="职位或企业名称"
        >
      </label>
      <label class="field">
        <span>投递状态</span>
        <select
          v-model="filters.status"
          name="status"
        >
          <option value="">
            全部状态
          </option>
          <option
            v-for="(label, value) in applicationStatusLabels"
            :key="value"
            :value="value"
          >
            {{ label }}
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

    <div
      v-if="pageState === 'loading'"
      class="panel state-panel"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取投递记录…</strong>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有本人投递访问权限</strong>
      <p>{{ errorMessage }}</p>
    </div>
    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>投递列表加载失败</strong>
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
      <span
        class="empty-icon"
        aria-hidden="true"
      >↗</span>
      <h2>没有符合条件的投递</h2>
      <p>可以调整筛选条件，或前往职位大厅完成第一份真实投递。</p>
    </div>

    <template v-else>
      <div class="application-list">
        <article
          v-for="application in items"
          :key="application.id"
          class="panel application-list-item"
        >
          <div>
            <div class="job-title-line">
              <h2>{{ application.jobTitle }}</h2>
              <span :class="['status-chip', `application-status--${application.status.toLowerCase()}`]">
                {{ applicationStatusLabels[application.status] }}
              </span>
            </div>
            <p>{{ application.companyName }}</p>
          </div>
          <dl class="application-list-item__facts">
            <div>
              <dt>投递编号</dt>
              <dd>#{{ application.id }}</dd>
            </div>
            <div>
              <dt>提交时间</dt>
              <dd>{{ formatTime(application.submittedAt) }}</dd>
            </div>
            <div>
              <dt>最近更新</dt>
              <dd>{{ formatTime(application.updatedAt) }}</dd>
            </div>
          </dl>
          <RouterLink
            class="button button--secondary button--small"
            :to="`/app/applications/${application.id}`"
          >
            查看进度
          </RouterLink>
        </article>
      </div>

      <nav
        v-if="totalPages > 1"
        class="pagination"
        aria-label="本人投递分页"
      >
        <button
          class="button button--secondary button--small"
          type="button"
          :disabled="page <= 1"
          @click="changePage(page - 1)"
        >
          上一页
        </button>
        <span>第 {{ page }} / {{ totalPages }} 页，共 {{ total }} 条</span>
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
