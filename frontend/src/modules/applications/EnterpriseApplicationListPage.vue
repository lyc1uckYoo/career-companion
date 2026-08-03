<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import {
  applicationStatusLabels,
  type ApplicationStatus,
  type EnterpriseApplicationSummary,
} from '../../types/application'
import { listEnterpriseApplications } from './applicationApi'

type PageState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'

const router = useRouter()
const filters = reactive<{
  status: '' | ApplicationStatus
  jobId: number | null
  keyword: string
}>({
  status: '',
  jobId: null,
  keyword: '',
})
const pageState = ref<PageState>('loading')
const items = ref<EnterpriseApplicationSummary[]>([])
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

function optionalJobId(): number | undefined {
  return typeof filters.jobId === 'number' &&
    Number.isInteger(filters.jobId) &&
    filters.jobId > 0
    ? filters.jobId
    : undefined
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

async function handleForbidden(): Promise<void> {
  pageState.value = 'forbidden'
  try {
    await authStore.refreshPermissions()
  } finally {
    await router.replace({ name: 'enterprise-profile' })
  }
}

async function load(): Promise<void> {
  const serial = ++requestSerial
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const response = await listEnterpriseApplications(
      {
        page: page.value,
        size,
        status: filters.status || undefined,
        jobId: optionalJobId(),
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
    if (error instanceof ApiError && error.status === 403) {
      await handleForbidden()
      return
    }
    pageState.value = 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

function applyFilters(): void {
  page.value = 1
  void load()
}

function resetFilters(): void {
  filters.status = ''
  filters.jobId = null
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
    aria-labelledby="enterprise-applications-title"
  >
    <div class="page-heading">
      <div>
        <p class="eyebrow">
          Candidate pipeline
        </p>
        <h1 id="enterprise-applications-title">
          候选人管理
        </h1>
        <p>查看投递到本企业的候选人，并根据其投递时提交的简历推进招聘流程。</p>
      </div>
    </div>

    <form
      class="panel application-filter application-filter--enterprise"
      aria-label="企业候选人筛选"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>关键词</span>
        <input
          v-model="filters.keyword"
          maxlength="100"
          name="keyword"
          placeholder="姓名、邮箱或职位"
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
      <label class="field">
        <span>职位 ID</span>
        <input
          v-model.number="filters.jobId"
          min="1"
          name="jobId"
          placeholder="例如：31003"
          step="1"
          type="number"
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

    <div
      v-if="pageState === 'loading'"
      class="panel state-panel"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取候选人列表…</strong>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>候选人管理权限已经失效</strong>
      <p>正在返回企业资料页，请先确认企业审核状态。</p>
    </div>
    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>候选人列表加载失败</strong>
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
      >◎</span>
      <h2>没有符合条件的候选人</h2>
      <p>可以调整筛选条件；只有求职者真实提交后才会出现在这里。</p>
    </div>

    <template v-else>
      <div class="application-list">
        <article
          v-for="application in items"
          :key="application.id"
          class="panel application-list-item application-list-item--candidate"
        >
          <div>
            <div class="job-title-line">
              <h2>{{ application.applicantName }}</h2>
              <span :class="['status-chip', `application-status--${application.status.toLowerCase()}`]">
                {{ applicationStatusLabels[application.status] }}
              </span>
            </div>
            <p>{{ application.email }}</p>
            <p class="muted-text">
              {{ application.jobTitle }} · {{ application.targetPosition || '未填写目标职位' }}
            </p>
          </div>
          <dl class="application-list-item__facts">
            <div>
              <dt>完整度</dt>
              <dd>{{ application.completeness }}%</dd>
            </div>
            <div>
              <dt>应聘编号</dt>
              <dd>#{{ application.id }}</dd>
            </div>
            <div>
              <dt>提交时间</dt>
              <dd>{{ formatTime(application.submittedAt) }}</dd>
            </div>
          </dl>
          <RouterLink
            class="button button--secondary button--small"
            :to="`/enterprise/applications/${application.id}`"
          >
            查看候选人
          </RouterLink>
        </article>
      </div>

      <nav
        v-if="totalPages > 1"
        class="pagination"
        aria-label="企业候选人分页"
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
