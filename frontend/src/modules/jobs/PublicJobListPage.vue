<script setup lang="ts">
import {
  computed,
  onBeforeUnmount,
  onMounted,
  reactive,
  ref,
  watch,
} from 'vue'
import { useRoute, useRouter, type LocationQueryRaw } from 'vue-router'
import { getErrorMessage } from '../../services/httpClient'
import {
  educationLevelLabels,
  employmentTypeLabels,
  experienceLevelLabels,
  type EducationLevel,
  type EmploymentType,
  type ExperienceLevel,
  type PublicJobQuery,
  type PublicJobSort,
  type PublicJobSummary,
} from '../../types/job'
import PublicJobCard from './PublicJobCard.vue'
import { listPublicJobs } from './publicJobApi'

type PageState = 'initial' | 'loading' | 'success' | 'empty' | 'error'

interface PublicJobFilters {
  keywords: string
  city: string
  skills: string
  salaryMin: string | number
  salaryMax: string | number
  education: '' | EducationLevel
  company: string
  employmentType: EmploymentType[]
  experience: '' | ExperienceLevel
  sort: PublicJobSort
}

const route = useRoute()
const router = useRouter()
const filters = reactive<PublicJobFilters>({
  keywords: '',
  city: '',
  skills: '',
  salaryMin: '',
  salaryMax: '',
  education: '',
  company: '',
  employmentType: [],
  experience: '',
  sort: 'NEWEST',
})
const pageState = ref<PageState>('initial')
const items = ref<PublicJobSummary[]>([])
const page = ref(1)
const size = 12
const total = ref(0)
const errorMessage = ref('')
const validationMessage = ref('')
let activeController: AbortController | null = null
let requestSerial = 0
let applyingRoute = false

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

function queryStrings(value: unknown): string[] {
  if (Array.isArray(value)) {
    return value.filter((item): item is string => typeof item === 'string')
  }
  return typeof value === 'string' ? [value] : []
}

function commaList(value: string): string[] {
  const unique = new Map<string, string>()
  value
    .split(/[,，\n]/u)
    .map((item) => item.normalize('NFKC').trim())
    .filter(Boolean)
    .forEach((item) => unique.set(item.toLocaleLowerCase(), item))
  return [...unique.values()]
}

function optionalNumber(value: string | number): number | undefined {
  const normalized = String(value).trim()
  return normalized ? Number(normalized) : undefined
}

function firstString(value: unknown): string {
  return queryStrings(value)[0] ?? ''
}

function enumValue<T extends string>(
  value: unknown,
  allowed: readonly T[],
  fallback: T | '',
): T | '' {
  const candidate = firstString(value) as T
  return allowed.includes(candidate) ? candidate : fallback
}

function readRoute(): void {
  applyingRoute = true
  filters.keywords = firstString(route.query.keywords)
  filters.city = queryStrings(route.query.city).join('，')
  filters.skills = queryStrings(route.query.skills).join('，')
  filters.salaryMin = firstString(route.query.salaryMin)
  filters.salaryMax = firstString(route.query.salaryMax)
  filters.education = enumValue(
    route.query.education,
    Object.keys(educationLevelLabels) as EducationLevel[],
    '',
  )
  filters.company = firstString(route.query.company)
  filters.employmentType = queryStrings(route.query.employmentType).filter(
    (value): value is EmploymentType =>
      value in employmentTypeLabels,
  )
  filters.experience = enumValue(
    route.query.experience,
    Object.keys(experienceLevelLabels) as ExperienceLevel[],
    '',
  )
  filters.sort = enumValue(
    route.query.sort,
    ['NEWEST', 'SALARY_DESC'] as const,
    'NEWEST',
  ) as PublicJobSort
  const routePage = Number(firstString(route.query.page) || '1')
  page.value =
    Number.isSafeInteger(routePage) && routePage > 0 ? routePage : 1
  applyingRoute = false
}

function buildQuery(): PublicJobQuery {
  return {
    page: page.value,
    size,
    keywords: filters.keywords.trim() || undefined,
    city: commaList(filters.city),
    skills: commaList(filters.skills),
    salaryMin: optionalNumber(filters.salaryMin),
    salaryMax: optionalNumber(filters.salaryMax),
    education: filters.education || undefined,
    company: filters.company.trim() || undefined,
    employmentType: [...filters.employmentType],
    experience: filters.experience || undefined,
    sort: filters.sort,
  }
}

function validate(query: PublicJobQuery): boolean {
  validationMessage.value = ''
  if (query.city.length > 10 || query.skills.length > 10) {
    validationMessage.value = '城市和技能条件各最多填写 10 项。'
    return false
  }
  if (
    query.salaryMin !== undefined &&
    (!Number.isInteger(query.salaryMin) ||
      query.salaryMin < 0 ||
      query.salaryMin > 1_000_000)
  ) {
    validationMessage.value = '最低薪资需填写 0 至 1000000 的整数。'
    return false
  }
  if (
    query.salaryMax !== undefined &&
    (!Number.isInteger(query.salaryMax) ||
      query.salaryMax < 0 ||
      query.salaryMax > 1_000_000)
  ) {
    validationMessage.value = '最高薪资需填写 0 至 1000000 的整数。'
    return false
  }
  if (
    query.salaryMin !== undefined &&
    query.salaryMax !== undefined &&
    query.salaryMin > query.salaryMax
  ) {
    validationMessage.value = '最低薪资不能高于最高薪资。'
    return false
  }
  return true
}

function toRouteQuery(query: PublicJobQuery): LocationQueryRaw {
  const result: LocationQueryRaw = {}
  if (query.page > 1) result.page = String(query.page)
  if (query.keywords) result.keywords = query.keywords
  if (query.city.length) result.city = query.city
  if (query.skills.length) result.skills = query.skills
  if (query.salaryMin !== undefined) result.salaryMin = String(query.salaryMin)
  if (query.salaryMax !== undefined) result.salaryMax = String(query.salaryMax)
  if (query.education) result.education = query.education
  if (query.company) result.company = query.company
  if (query.employmentType.length) {
    result.employmentType = query.employmentType
  }
  if (query.experience) result.experience = query.experience
  if (query.sort !== 'NEWEST') result.sort = query.sort
  return result
}

function normalizedQueryString(value: LocationQueryRaw): string {
  const params = new URLSearchParams()
  Object.entries(value)
    .sort(([left], [right]) => left.localeCompare(right))
    .forEach(([key, raw]) => {
      const values = Array.isArray(raw) ? raw : [raw]
      values
        .filter((item): item is string => typeof item === 'string')
        .forEach((item) => params.append(key, item))
    })
  return params.toString()
}

async function load(): Promise<void> {
  const query = buildQuery()
  if (!validate(query)) {
    pageState.value = 'error'
    errorMessage.value = validationMessage.value
    return
  }

  activeController?.abort()
  const requestController = new AbortController()
  activeController = requestController
  const serial = ++requestSerial
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const result = await listPublicJobs(query, requestController.signal)
    if (serial !== requestSerial) return
    items.value = result.items
    page.value = result.page
    total.value = result.total
    pageState.value = result.items.length ? 'success' : 'empty'
  } catch (error) {
    if (requestController.signal.aborted || serial !== requestSerial) return
    pageState.value = 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

async function applyFilters(): Promise<void> {
  page.value = 1
  const query = buildQuery()
  if (!validate(query)) {
    pageState.value = 'error'
    errorMessage.value = validationMessage.value
    return
  }
  const next = toRouteQuery(query)
  if (
    normalizedQueryString(next) ===
    normalizedQueryString(route.query as LocationQueryRaw)
  ) {
    await load()
    return
  }
  await router.push({ name: 'public-jobs', query: next })
}

async function resetFilters(): Promise<void> {
  filters.keywords = ''
  filters.city = ''
  filters.skills = ''
  filters.salaryMin = ''
  filters.salaryMax = ''
  filters.education = ''
  filters.company = ''
  filters.employmentType = []
  filters.experience = ''
  filters.sort = 'NEWEST'
  page.value = 1
  if (Object.keys(route.query).length === 0) {
    await load()
    return
  }
  await router.push({ name: 'public-jobs' })
}

async function changePage(nextPage: number): Promise<void> {
  if (
    nextPage < 1 ||
    nextPage > totalPages.value ||
    nextPage === page.value
  ) {
    return
  }
  page.value = nextPage
  const query = buildQuery()
  await router.push({
    name: 'public-jobs',
    query: toRouteQuery(query),
  })
}

watch(
  () => route.query,
  () => {
    if (applyingRoute) return
    readRoute()
    void load()
  },
  { deep: true },
)

onMounted(() => {
  readRoute()
  void load()
})
onBeforeUnmount(() => activeController?.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="public-jobs-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Public jobs
        </p>
        <h1 id="public-jobs-title">
          职位大厅
        </h1>
        <p>仅展示当前已发布、未到期且企业资格有效的职位；筛选条件会保存在当前网址。</p>
      </div>
      <span class="review-total">共 {{ total }} 个可见职位</span>
    </div>

    <div class="public-job-browser">
      <aside class="public-job-browser__filters">
        <form
          class="panel public-job-filter"
          aria-label="公开职位筛选"
          @submit.prevent="applyFilters"
        >
          <label class="field field--wide">
            <span>关键词</span>
            <input
              v-model="filters.keywords"
              name="keywords"
              maxlength="100"
              placeholder="职位、企业、专业、技能或描述"
            >
          </label>
          <label class="field">
            <span>城市</span>
            <input
              v-model="filters.city"
              name="city"
              placeholder="多个城市用逗号分隔"
            >
          </label>
          <label class="field">
            <span>技能标签</span>
            <input
              v-model="filters.skills"
              name="skills"
              placeholder="多个技能用逗号分隔，需全部命中"
            >
          </label>
          <label class="field">
            <span>企业名称</span>
            <input
              v-model="filters.company"
              name="company"
              maxlength="100"
            >
          </label>
          <label class="field">
            <span>学历</span>
            <select
              v-model="filters.education"
              name="education"
            >
              <option value="">
                全部学历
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
          <label class="field">
            <span>经验</span>
            <select
              v-model="filters.experience"
              name="experience"
            >
              <option value="">
                全部经验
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
            <span>排序</span>
            <select
              v-model="filters.sort"
              name="sort"
            >
              <option value="NEWEST">
                最新发布
              </option>
              <option value="SALARY_DESC">
                薪资从高到低
              </option>
            </select>
          </label>
          <label class="field">
            <span>最低薪资</span>
            <input
              v-model="filters.salaryMin"
              name="salaryMin"
              type="number"
              min="0"
              max="1000000"
            >
          </label>
          <label class="field">
            <span>最高薪资</span>
            <input
              v-model="filters.salaryMax"
              name="salaryMax"
              type="number"
              min="0"
              max="1000000"
            >
          </label>
          <fieldset class="employment-filter field--wide">
            <legend>用工类型（可多选）</legend>
            <label
              v-for="(label, value) in employmentTypeLabels"
              :key="value"
              class="checkbox-field"
            >
              <input
                v-model="filters.employmentType"
                type="checkbox"
                name="employmentType"
                :value="value"
              >
              <span>{{ label }}</span>
            </label>
          </fieldset>
          <div
            v-if="validationMessage"
            class="notice notice--error field--wide"
            role="alert"
          >
            {{ validationMessage }}
          </div>
          <div class="public-job-filter__actions field--wide">
            <button
              class="button button--secondary"
              type="button"
              @click="resetFilters"
            >
              清空条件
            </button>
            <button
              class="button button--primary"
              type="submit"
            >
              搜索职位
            </button>
          </div>
        </form>
      </aside>

      <div class="public-job-browser__results">
        <div
          v-if="pageState === 'initial' || pageState === 'loading'"
          class="panel state-panel"
          aria-live="polite"
        >
          <span
            class="spinner"
            aria-hidden="true"
          />
          <strong>正在搜索公开职位…</strong>
        </div>
        <div
          v-else-if="pageState === 'error'"
          class="panel state-panel"
        >
          <strong>职位搜索失败</strong>
          <p>{{ errorMessage }}</p>
          <button
            class="button button--primary"
            type="button"
            @click="load"
          >
            重新搜索
          </button>
        </div>
        <div
          v-else-if="pageState === 'empty'"
          class="panel empty-panel"
        >
          <span
            class="empty-icon"
            aria-hidden="true"
          >⌕</span>
          <h2>没有符合条件的公开职位</h2>
          <p>可以减少筛选条件，或稍后再来查看新发布职位。</p>
        </div>
        <template v-else>
          <div class="public-job-grid">
            <PublicJobCard
              v-for="job in items"
              :key="job.jobId"
              :job="job"
            />
          </div>
          <nav
            v-if="totalPages > 1"
            class="pagination"
            aria-label="公开职位分页"
          >
            <button
              class="button button--secondary"
              type="button"
              :disabled="page <= 1"
              @click="changePage(page - 1)"
            >
              上一页
            </button>
            <span>第 {{ page }} / {{ totalPages }} 页，共 {{ total }} 条</span>
            <button
              class="button button--secondary"
              type="button"
              :disabled="page >= totalPages"
              @click="changePage(page + 1)"
            >
              下一页
            </button>
          </nav>
        </template>
      </div>
    </div>
  </section>
</template>
