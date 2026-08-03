<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import type { ApplicationDetail } from '../../types/application'
import { applicationStatusLabels } from '../../types/application'
import type { ResumeSummary } from '../../types/resume'
import { listResumes } from '../resume/resumeApi'
import {
  createApplicationIdempotencyKey,
  submitApplicantApplication,
} from './applicationApi'

const props = defineProps<{
  jobId: number
}>()

type ResumeState = 'idle' | 'loading' | 'ready' | 'empty' | 'error'
type SubmitState = 'idle' | 'submitting' | 'success' | 'error'

const route = useRoute()
const controller = new AbortController()
const resumes = ref<ResumeSummary[]>([])
const selectedResumeId = ref<number | null>(null)
const resumeState = ref<ResumeState>('idle')
const submitState = ref<SubmitState>('idle')
const errorMessage = ref('')
const result = ref<ApplicationDetail | null>(null)
const idempotencyKey = ref(createApplicationIdempotencyKey())
const idempotencyResumeId = ref<number | null>(null)

const principal = computed(() => authStore.state.session?.principal ?? null)
const isApplicant = computed(
  () =>
    principal.value?.principalType === 'USER' &&
    authStore.hasPermission('APPLICANT_SELF_MANAGE'),
)
const loginTarget = computed(() => ({
  name: 'login',
  query: { redirect: route.fullPath },
}))

async function loadActiveResumes(): Promise<void> {
  if (!isApplicant.value) return
  resumeState.value = 'loading'
  errorMessage.value = ''
  try {
    const collected: ResumeSummary[] = []
    let page = 1
    let total = 0
    do {
      const response = await listResumes(page, 20, controller.signal)
      collected.push(...response.items)
      total = response.total
      page += 1
    } while (collected.length < total)

    resumes.value = collected.filter((resume) => resume.status === 'ACTIVE')
    selectedResumeId.value =
      resumes.value.find((resume) => resume.defaultResume)?.id ??
      resumes.value[0]?.id ??
      null
    resumeState.value = resumes.value.length ? 'ready' : 'empty'
  } catch (error) {
    if (controller.signal.aborted) return
    resumeState.value = 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

async function submit(): Promise<void> {
  if (selectedResumeId.value === null || submitState.value === 'submitting') {
    return
  }
  if (idempotencyResumeId.value === null) {
    idempotencyResumeId.value = selectedResumeId.value
  } else if (idempotencyResumeId.value !== selectedResumeId.value) {
    idempotencyKey.value = createApplicationIdempotencyKey()
    idempotencyResumeId.value = selectedResumeId.value
  }
  submitState.value = 'submitting'
  errorMessage.value = ''
  try {
    result.value = await submitApplicantApplication(
      props.jobId,
      selectedResumeId.value,
      idempotencyKey.value,
      controller.signal,
    )
    submitState.value = 'success'
  } catch (error) {
    if (controller.signal.aborted) return
    submitState.value = 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

onMounted(loadActiveResumes)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="application-submit"
    aria-labelledby="application-submit-title"
  >
    <h2 id="application-submit-title">
      投递职位
    </h2>

    <div
      v-if="!principal"
      class="notice notice--review"
    >
      <strong>登录求职者账号后投递</strong>
      <small>请选择一份已启用的简历，企业将看到你本次提交时的简历内容。</small>
      <RouterLink
        class="button button--primary button--small"
        :to="loginTarget"
      >
        登录后投递
      </RouterLink>
    </div>

    <div
      v-else-if="!isApplicant"
      class="notice notice--review"
    >
      <strong>只有求职者可以投递</strong>
      <small>企业和管理员账号可以继续查看公开职位，但不能代替求职者提交简历。</small>
    </div>

    <div
      v-else-if="resumeState === 'loading'"
      class="application-submit__state"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <span>正在读取已启用简历…</span>
    </div>

    <div
      v-else-if="resumeState === 'error'"
      class="notice notice--error"
    >
      <strong>简历读取失败</strong>
      <small>{{ errorMessage }}</small>
      <button
        class="button button--secondary button--small"
        type="button"
        @click="loadActiveResumes"
      >
        重新加载
      </button>
    </div>

    <div
      v-else-if="resumeState === 'empty'"
      class="notice notice--review"
    >
      <strong>还没有已启用简历</strong>
      <small>请先创建或启用一份简历，再返回当前职位完成投递。</small>
      <RouterLink
        class="button button--secondary button--small"
        to="/app/resumes"
      >
        前往我的简历
      </RouterLink>
    </div>

    <div
      v-else-if="submitState === 'success' && result"
      class="notice notice--success"
      aria-live="polite"
    >
      <strong>投递成功：{{ applicationStatusLabels[result.status] }}</strong>
      <small>投递已完成，之后修改原简历不会改变企业已经收到的内容。</small>
      <RouterLink
        class="button button--primary button--small"
        :to="`/app/applications/${result.id}`"
      >
        查看投递详情
      </RouterLink>
    </div>

    <form
      v-else-if="resumeState === 'ready'"
      class="application-submit__form"
      @submit.prevent="submit"
    >
      <label class="field">
        <span>选择已启用简历</span>
        <select
          v-model.number="selectedResumeId"
          name="resumeId"
          required
          :disabled="submitState === 'submitting'"
        >
          <option
            v-for="resume in resumes"
            :key="resume.id"
            :value="resume.id"
          >
            {{ resume.title }}{{ resume.defaultResume ? '（默认）' : '' }}
            · {{ resume.targetPosition || '未填写目标职位' }}
            · 完整度 {{ resume.completeness }}%
          </option>
        </select>
      </label>
      <p class="muted-text">
        点击确认后会提交职位与所选简历；失败重试会复用同一幂等请求，不会制造重复投递。
      </p>
      <p
        v-if="submitState === 'error'"
        class="form-error"
        role="alert"
      >
        {{ errorMessage }}
      </p>
      <button
        class="button button--primary"
        type="submit"
        :disabled="submitState === 'submitting' || selectedResumeId === null"
      >
        {{ submitState === 'submitting' ? '正在投递…' : '确认投递' }}
      </button>
    </form>
  </section>
</template>
