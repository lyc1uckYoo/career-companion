<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import {
  educationLevelLabels,
  employmentTypeLabels,
  experienceLevelLabels,
  type PublicJobDetail,
  type PublicJobSummary,
} from '../../types/job'
import ApplicationSubmitPanel from '../applications/ApplicationSubmitPanel.vue'
import PublicJobCard from './PublicJobCard.vue'
import { getPublicJob, getRelatedPublicJobs } from './publicJobApi'
import {
  getJobCollectionStatus,
  setJobCollected,
} from '../portal/portalApi'

type PageState = 'loading' | 'success' | 'error' | 'notFound'

const route = useRoute()
const pageState = ref<PageState>('loading')
const job = ref<PublicJobDetail | null>(null)
const relatedJobs = ref<PublicJobSummary[]>([])
const errorMessage = ref('')
const collected = ref(false)
const savingCollection = ref(false)
let controller: AbortController | null = null
let loadSerial = 0
const isApplicant = computed(
  () => authStore.state.session?.principal.principalType === 'USER',
)

async function load(): Promise<void> {
  controller?.abort()
  const requestController = new AbortController()
  controller = requestController
  const serial = ++loadSerial
  const jobId = Number(route.params.jobId)
  if (!Number.isSafeInteger(jobId) || jobId <= 0) {
    pageState.value = 'notFound'
    return
  }
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const detail = await getPublicJob(jobId, requestController.signal)
    if (serial !== loadSerial) return
    job.value = detail
    try {
      relatedJobs.value = await getRelatedPublicJobs(
        jobId,
        requestController.signal,
      )
      if (serial !== loadSerial) return
    } catch {
      if (requestController.signal.aborted || serial !== loadSerial) return
      relatedJobs.value = []
    }
    if (isApplicant.value) {
      collected.value = (await getJobCollectionStatus(jobId)).active
      if (serial !== loadSerial) return
    }
    pageState.value = 'success'
  } catch (error) {
    if (requestController.signal.aborted) return
    if (error instanceof ApiError && error.status === 404) {
      pageState.value = 'notFound'
    } else {
      pageState.value = 'error'
    }
    errorMessage.value = getErrorMessage(error)
  }
}

async function toggleCollection(): Promise<void> {
  if (!job.value || savingCollection.value) return
  savingCollection.value = true
  try {
    collected.value = (
      await setJobCollected(job.value.jobId, !collected.value)
    ).active
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    savingCollection.value = false
  }
}

function formatSalary(value: PublicJobDetail): string {
  if (value.salaryMin !== null && value.salaryMax !== null) {
    return `${value.salaryMin}-${value.salaryMax} 元/月`
  }
  return value.salaryDescription || '薪资面议'
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '长期有效'
}

watch(() => route.params.jobId, load, { immediate: true })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="public-job-detail-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Public job detail
        </p>
        <h1 id="public-job-detail-title">
          {{ job?.title || '职位详情' }}
        </h1>
        <p v-if="job">
          {{ job.companyName }} · 发布于 {{ formatTime(job.publishedAt) }}
        </p>
      </div>
      <RouterLink
        class="button button--secondary"
        :to="{ name: 'public-jobs', query: route.query }"
      >
        返回搜索结果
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
      <strong>职位不存在或当前不可查看</strong>
      <p>公开页面不会区分不存在与不可见，也不会显示内部状态原因。</p>
      <RouterLink
        class="button button--primary"
        :to="{ name: 'public-jobs', query: route.query }"
      >
        返回职位大厅
      </RouterLink>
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

    <template v-else-if="job">
      <section class="panel public-job-hero">
        <div>
          <div class="job-title-line">
            <h2>{{ job.title }}</h2>
            <span
              v-if="job.urgent"
              class="status-chip status-chip--warning"
            >
              急招
            </span>
          </div>
          <p>{{ job.companyName }}</p>
          <div class="job-detail-summary">
            <span>{{ job.city }}</span>
            <span>{{ employmentTypeLabels[job.employmentType] }}</span>
            <span>{{ experienceLevelLabels[job.experienceLevel] }}</span>
            <span>{{ educationLevelLabels[job.educationLevel] }}</span>
          </div>
        </div>
        <strong class="public-job-hero__salary">{{ formatSalary(job) }}</strong>
      </section>

      <div class="public-job-detail-layout">
        <article class="panel public-job-copy">
          <div
            v-if="job.tags.length"
            class="job-tags"
          >
            <span
              v-for="tag in job.tags"
              :key="tag"
              class="job-tag"
            >
              {{ tag }}
            </span>
          </div>
          <section>
            <h2>职位描述</h2>
            <p>{{ job.description }}</p>
          </section>
          <section>
            <h2>任职要求</h2>
            <p>{{ job.requirements }}</p>
          </section>
          <section v-if="job.responsibilities">
            <h2>岗位职责</h2>
            <p>{{ job.responsibilities }}</p>
          </section>
        </article>

        <aside class="panel public-job-facts">
          <h2>职位信息</h2>
          <dl>
            <div>
              <dt>工作地点</dt>
              <dd>{{ job.city }}{{ job.address ? ` · ${job.address}` : '' }}</dd>
            </div>
            <div>
              <dt>专业要求</dt>
              <dd>{{ job.majorRequirement || '不限' }}</dd>
            </div>
            <div>
              <dt>发布时间</dt>
              <dd>{{ formatTime(job.publishedAt) }}</dd>
            </div>
            <div>
              <dt>有效期</dt>
              <dd>{{ formatTime(job.expiresAt) }}</dd>
            </div>
          </dl>
          <ApplicationSubmitPanel :job-id="job.jobId" />
          <button
            v-if="isApplicant"
            class="button button--secondary"
            type="button"
            :disabled="savingCollection"
            @click="toggleCollection"
          >
            {{ savingCollection ? '处理中…' : collected ? '取消收藏' : '收藏职位' }}
          </button>
          <RouterLink
            v-else
            class="button button--secondary"
            :to="{ name: 'login', query: { redirect: route.fullPath } }"
          >
            登录后收藏
          </RouterLink>
        </aside>
      </div>
      <section
        v-if="relatedJobs.length"
        class="page-section"
        aria-labelledby="related-jobs-title"
      >
        <div class="page-heading">
          <p class="eyebrow">
            Related jobs
          </p>
          <h2 id="related-jobs-title">
            相关职位
          </h2>
        </div>
        <div class="public-job-grid">
          <PublicJobCard
            v-for="relatedJob in relatedJobs"
            :key="relatedJob.jobId"
            :job="relatedJob"
          />
        </div>
      </section>
    </template>
  </section>
</template>
