<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import {
  employmentTypeLabels,
  jobStatusLabels,
  visibilityLabels,
  type EmploymentType,
  type EnterpriseJobSummary,
  type JobLifecycleStatus,
} from '../../types/job'
import { listEnterpriseJobs } from './enterpriseJobApi'

type PageState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'

interface JobFilters {
  keyword: string
  status: '' | JobLifecycleStatus
  employmentType: '' | EmploymentType
  city: string
}

const router = useRouter()
const filters = reactive<JobFilters>({
  keyword: '',
  status: '',
  employmentType: '',
  city: '',
})
const pageState = ref<PageState>('loading')
const items = ref<EnterpriseJobSummary[]>([])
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
    const result = await listEnterpriseJobs(
      {
        page: page.value,
        size,
        keyword: optional(filters.keyword),
        status: filters.status || undefined,
        employmentType: filters.employmentType || undefined,
        city: optional(filters.city),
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
  filters.keyword = ''
  filters.status = ''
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
  void load()
}

function formatSalary(job: EnterpriseJobSummary): string {
  if (job.salaryMin !== null && job.salaryMax !== null) {
    return `${job.salaryMin}-${job.salaryMax} 元/月`
  }
  return job.salaryDescription || '薪资面议'
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="enterprise-jobs-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Job workspace
        </p>
        <h1 id="enterprise-jobs-title">
          职位管理
        </h1>
        <p>按单一生命周期管理职位；已发布内容需要先下线，才能编辑或重新发布。</p>
      </div>
      <RouterLink
        class="button button--primary"
        to="/enterprise/jobs/new"
      >
        创建职位草稿
      </RouterLink>
    </div>

    <form
      class="panel job-filter"
      aria-label="企业职位筛选"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>关键词</span>
        <input
          v-model="filters.keyword"
          maxlength="100"
          name="keyword"
          placeholder="职位名称"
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
          maxlength="50"
          name="city"
          placeholder="例如：杭州"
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
      v-if="pageState === 'loading'"
      class="panel state-panel"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取职位列表…</strong>
    </div>

    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>职位列表加载失败</strong>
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
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>职位管理权限已经失效</strong>
      <p>正在返回企业资料页，请先确认企业审核状态。</p>
    </div>

    <div
      v-else-if="pageState === 'empty'"
      class="panel empty-panel"
    >
      <span
        class="empty-icon"
        aria-hidden="true"
      >＋</span>
      <h2>没有符合条件的职位</h2>
      <p>可以调整筛选条件，或创建第一份职位草稿。</p>
    </div>

    <template v-else>
      <div class="job-list">
        <article
          v-for="job in items"
          :key="job.jobId"
          class="panel job-list-item"
        >
          <div class="job-list-item__main">
            <div class="job-title-line">
              <h2>{{ job.title }}</h2>
              <span
                v-if="job.urgent"
                class="status-chip status-chip--warning"
              >
                急招
              </span>
              <span class="status-chip">
                {{ jobStatusLabels[job.status] }}
              </span>
              <span
                class="status-chip"
                :class="{ 'status-chip--success': job.effectiveVisibility === 'VISIBLE' }"
              >
                {{ visibilityLabels[job.effectiveVisibility] }}
              </span>
            </div>
            <p class="job-list-item__meta">
              {{ job.employmentType ? employmentTypeLabels[job.employmentType] : '类型待补充' }}
              · {{ job.city || '城市待补充' }}
              · {{ formatSalary(job) }}
            </p>
            <p
              v-if="job.status === 'REJECTED'"
              class="job-rejection"
            >
              拒绝理由：{{ job.latestRejectionReason || '历史审核未保留理由' }}
            </p>
          </div>
          <dl class="job-version-summary">
            <div>
              <dt>职位编号</dt>
              <dd>#{{ job.jobId }}</dd>
            </div>
            <div>
              <dt>公开状态</dt>
              <dd>{{ visibilityLabels[job.effectiveVisibility] }}</dd>
            </div>
            <div>
              <dt>更新时间</dt>
              <dd>{{ formatTime(job.updatedAt) }}</dd>
            </div>
          </dl>
          <RouterLink
            class="button button--secondary button--small"
            :to="`/enterprise/jobs/${job.jobId}`"
          >
            查看与操作
          </RouterLink>
        </article>
      </div>

      <nav
        v-if="totalPages > 1"
        class="pagination"
        aria-label="企业职位分页"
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
