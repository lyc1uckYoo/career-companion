<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import { employmentTypeLabels, type EmploymentType } from '../../types/job'
import type { CollectedJob, FollowedCompany } from '../../types/portal'
import {
  listCollectedJobs,
  listFollowedCompanies,
  setCompanyFollowed,
  setJobCollected,
} from './portalApi'

const pageSize = 10
const jobs = ref<CollectedJob[]>([])
const companies = ref<FollowedCompany[]>([])
const jobPage = ref(1)
const companyPage = ref(1)
const jobTotal = ref(0)
const companyTotal = ref(0)
const loading = ref(true)
const errorMessage = ref('')
const controller = new AbortController()
const jobFilters = reactive({
  city: '',
  employmentType: '' as '' | EmploymentType,
  companyScale: '',
  sort: 'COLLECTED_AT' as 'COLLECTED_AT' | 'SALARY' | 'DEADLINE',
})
const companyFilters = reactive({
  city: '',
  employmentType: '' as '' | EmploymentType,
  companyScale: '',
})
const jobPages = computed(() => Math.max(1, Math.ceil(jobTotal.value / pageSize)))
const companyPages = computed(() =>
  Math.max(1, Math.ceil(companyTotal.value / pageSize)),
)

function optionalScale(value: string): number | undefined {
  return value === '' ? undefined : Number(value)
}

async function loadJobs(): Promise<void> {
  const page = await listCollectedJobs(
    {
      page: jobPage.value,
      size: pageSize,
      city: jobFilters.city.trim() || undefined,
      employmentType: jobFilters.employmentType || undefined,
      companyScale: optionalScale(jobFilters.companyScale),
      sort: jobFilters.sort,
    },
    controller.signal,
  )
  jobs.value = page.items
  jobTotal.value = page.total
}

async function loadCompanies(): Promise<void> {
  const page = await listFollowedCompanies(
    {
      page: companyPage.value,
      size: pageSize,
      city: companyFilters.city.trim() || undefined,
      employmentType: companyFilters.employmentType || undefined,
      companyScale: optionalScale(companyFilters.companyScale),
    },
    controller.signal,
  )
  companies.value = page.items
  companyTotal.value = page.total
}

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = ''
  try {
    await Promise.all([loadJobs(), loadCompanies()])
  } catch (error) {
    if (!controller.signal.aborted) errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function applyJobFilters(): Promise<void> {
  jobPage.value = 1
  await refresh(loadJobs)
}

async function applyCompanyFilters(): Promise<void> {
  companyPage.value = 1
  await refresh(loadCompanies)
}

async function refresh(action: () => Promise<void>): Promise<void> {
  errorMessage.value = ''
  try {
    await action()
  } catch (error) {
    if (!controller.signal.aborted) errorMessage.value = getErrorMessage(error)
  }
}

async function changeJobPage(next: number): Promise<void> {
  jobPage.value = next
  await refresh(loadJobs)
}

async function changeCompanyPage(next: number): Promise<void> {
  companyPage.value = next
  await refresh(loadCompanies)
}

async function removeJob(jobId: number): Promise<void> {
  try {
    await setJobCollected(jobId, false)
    if (jobs.value.length === 1 && jobPage.value > 1) jobPage.value -= 1
    await loadJobs()
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  }
}

async function removeCompany(companyId: number): Promise<void> {
  try {
    await setCompanyFollowed(companyId, false)
    if (companies.value.length === 1 && companyPage.value > 1) companyPage.value -= 1
    await loadCompanies()
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  }
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <p class="eyebrow">
        Saved opportunities
      </p>
      <h1>我的收藏与关注</h1>
      <p>集中管理从公开职位和企业页面保存的求职目标。</p>
    </div>
    <div
      v-if="errorMessage"
      class="notice notice--error"
    >
      {{ errorMessage }}
    </div>
    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" /><strong>正在读取收藏…</strong>
    </div>
    <template v-else>
      <section class="collection-section">
        <div class="panel-heading">
          <h2>收藏职位</h2><span>共 {{ jobTotal }} 个</span>
        </div>
        <form
          class="panel collection-filter"
          @submit.prevent="applyJobFilters"
        >
          <label class="field"><span>城市</span><input
            v-model="jobFilters.city"
            maxlength="50"
          ></label>
          <label class="field"><span>职位类型</span><select v-model="jobFilters.employmentType">
            <option value="">全部</option>
            <option
              v-for="(label, value) in employmentTypeLabels"
              :key="value"
              :value="value"
            >{{ label }}</option>
          </select></label>
          <label class="field"><span>企业规模</span><select v-model="jobFilters.companyScale">
            <option value="">全部</option><option
              v-for="scale in 5"
              :key="scale"
              :value="String(scale)"
            >{{ scale }}</option>
          </select></label>
          <label class="field"><span>排序</span><select v-model="jobFilters.sort">
            <option value="COLLECTED_AT">最近收藏</option><option value="SALARY">薪资</option><option value="DEADLINE">截止时间</option>
          </select></label>
          <button
            class="button button--primary"
            type="submit"
          >
            筛选
          </button>
        </form>
        <div
          v-if="jobs.length"
          class="collection-list"
        >
          <article
            v-for="item in jobs"
            :key="item.job.jobId"
            class="panel collection-item"
          >
            <div>
              <h3>
                <RouterLink :to="`/jobs/${item.job.jobId}`">
                  {{ item.job.title }}
                </RouterLink>
              </h3>
              <p>{{ item.job.companyName }} · {{ item.job.city }}</p>
              <small>收藏于 {{ new Date(item.collectedAt).toLocaleString('zh-CN') }}</small>
            </div>
            <button
              class="button button--secondary button--small"
              type="button"
              @click="removeJob(item.job.jobId)"
            >
              取消收藏
            </button>
          </article>
        </div>
        <div
          v-else
          class="panel empty-panel"
        >
          <h3>没有符合条件的收藏职位</h3><RouterLink
            class="button button--primary"
            to="/jobs"
          >
            去看职位
          </RouterLink>
        </div>
        <div class="pagination">
          <button
            class="button button--secondary button--small"
            :disabled="jobPage <= 1"
            @click="changeJobPage(jobPage - 1)"
          >
            上一页
          </button>
          <span>第 {{ jobPage }} / {{ jobPages }} 页</span>
          <button
            class="button button--secondary button--small"
            :disabled="jobPage >= jobPages"
            @click="changeJobPage(jobPage + 1)"
          >
            下一页
          </button>
        </div>
      </section>

      <section class="collection-section">
        <div class="panel-heading">
          <h2>关注企业</h2><span>共 {{ companyTotal }} 家</span>
        </div>
        <form
          class="panel collection-filter"
          @submit.prevent="applyCompanyFilters"
        >
          <label class="field"><span>城市</span><input
            v-model="companyFilters.city"
            maxlength="50"
          ></label>
          <label class="field"><span>在招职位类型</span><select v-model="companyFilters.employmentType">
            <option value="">全部</option>
            <option
              v-for="(label, value) in employmentTypeLabels"
              :key="value"
              :value="value"
            >{{ label }}</option>
          </select></label>
          <label class="field"><span>企业规模</span><select v-model="companyFilters.companyScale">
            <option value="">全部</option><option
              v-for="scale in 5"
              :key="scale"
              :value="String(scale)"
            >{{ scale }}</option>
          </select></label>
          <button
            class="button button--primary"
            type="submit"
          >
            筛选
          </button>
        </form>
        <div
          v-if="companies.length"
          class="collection-list"
        >
          <article
            v-for="item in companies"
            :key="item.company.id"
            class="panel collection-item"
          >
            <div>
              <h3>
                <RouterLink :to="`/companies/${item.company.id}`">
                  {{ item.company.name }}
                </RouterLink>
              </h3>
              <p>{{ item.company.industry || '行业未填写' }} · {{ item.company.city || '城市未填写' }}</p>
              <span
                v-if="item.hasNewJob"
                class="status-chip status-chip--success"
              >有在招职位</span>
            </div>
            <button
              class="button button--secondary button--small"
              type="button"
              @click="removeCompany(item.company.id)"
            >
              取消关注
            </button>
          </article>
        </div>
        <div
          v-else
          class="panel empty-panel"
        >
          <h3>没有符合条件的关注企业</h3><RouterLink
            class="button button--primary"
            to="/companies"
          >
            去看企业
          </RouterLink>
        </div>
        <div class="pagination">
          <button
            class="button button--secondary button--small"
            :disabled="companyPage <= 1"
            @click="changeCompanyPage(companyPage - 1)"
          >
            上一页
          </button>
          <span>第 {{ companyPage }} / {{ companyPages }} 页</span>
          <button
            class="button button--secondary button--small"
            :disabled="companyPage >= companyPages"
            @click="changeCompanyPage(companyPage + 1)"
          >
            下一页
          </button>
        </div>
      </section>
    </template>
  </section>
</template>
