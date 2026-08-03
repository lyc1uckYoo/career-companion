<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type {
  InterviewDetail,
  InterviewResponse,
} from '../../types/interview'
import { codePointLength } from '../../utils/dateTime'
import InterviewDetailContent from './InterviewDetailContent.vue'
import {
  getApplicantInterview,
  respondToApplicantInterview,
} from './interviewApi'

type PageState = 'loading' | 'success' | 'error' | 'notFound' | 'forbidden'

const route = useRoute()
const controller = new AbortController()
const pageState = ref<PageState>('loading')
const detail = ref<InterviewDetail | null>(null)
const errorMessage = ref('')
const actionMessage = ref('')
const successMessage = ref('')
const declineReason = ref('')
const selectedResponse = ref<Exclude<InterviewResponse, 'PENDING'> | null>(
  null,
)
const submitting = ref(false)

const interviewId = computed(() => {
  const raw = route.params.interviewId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})
const canConfirm = computed(
  () =>
    detail.value?.status === 'SCHEDULED' &&
    detail.value.applicantResponse === 'PENDING',
)
const canDecline = computed(
  () =>
    detail.value?.status === 'SCHEDULED' &&
    ['PENDING', 'CONFIRMED'].includes(detail.value.applicantResponse),
)

async function load(): Promise<void> {
  pageState.value = 'loading'
  errorMessage.value = ''
  if (interviewId.value === null) {
    pageState.value = 'notFound'
    detail.value = null
    return
  }
  try {
    detail.value = await getApplicantInterview(
      interviewId.value,
      controller.signal,
    )
    pageState.value = 'success'
  } catch (error) {
    if (controller.signal.aborted) return
    detail.value = null
    if (error instanceof ApiError && error.status === 404) {
      pageState.value = 'notFound'
    } else if (error instanceof ApiError && error.status === 403) {
      pageState.value = 'forbidden'
    } else {
      pageState.value = 'error'
    }
    errorMessage.value = getErrorMessage(error)
  }
}

function openResponse(
  responseValue: Exclude<InterviewResponse, 'PENDING'>,
): void {
  selectedResponse.value = responseValue
  actionMessage.value = ''
  successMessage.value = ''
}

function closeResponse(): void {
  if (submitting.value) return
  selectedResponse.value = null
  actionMessage.value = ''
}

async function submitResponse(): Promise<void> {
  if (
    !detail.value ||
    interviewId.value === null ||
    !selectedResponse.value ||
    submitting.value ||
    (selectedResponse.value === 'CONFIRMED' && !canConfirm.value) ||
    (selectedResponse.value === 'DECLINED' && !canDecline.value)
  ) {
    return
  }
  const responseValue = selectedResponse.value
  const reason = declineReason.value.trim()
  if (
    responseValue === 'DECLINED' &&
    codePointLength(reason) > 500
  ) {
    actionMessage.value = '拒绝理由不能超过 500 个字符。'
    return
  }
  submitting.value = true
  actionMessage.value = ''
  try {
    detail.value = await respondToApplicantInterview(
      interviewId.value,
      responseValue,
      detail.value.version,
      responseValue === 'DECLINED' && reason ? reason : undefined,
      controller.signal,
    )
    selectedResponse.value = null
    declineReason.value = ''
    successMessage.value =
      responseValue === 'CONFIRMED'
        ? '已确认本轮面试，最新事实已同步。'
        : '已拒绝本轮面试，最新事实已同步。'
  } catch (error) {
    if (controller.signal.aborted) return
    const message = getErrorMessage(error)
    if (
      error instanceof ApiError &&
      [
        'INTERVIEW_VERSION_CONFLICT',
        'INTERVIEW_STATE_CONFLICT',
        'INTERVIEW_TIME_CONFLICT',
      ].includes(error.code)
    ) {
      await load()
    }
    actionMessage.value = message
  } finally {
    submitting.value = false
  }
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="applicant-interview-detail-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Interview detail
        </p>
        <h1 id="applicant-interview-detail-title">
          面试详情
        </h1>
        <p>核对面试时间与参与方式，并及时向企业确认是否参加。</p>
      </div>
      <RouterLink
        class="button button--secondary"
        to="/app/interviews"
      >
        返回面试列表
      </RouterLink>
    </div>

    <div
      v-if="pageState === 'loading'"
      class="panel state-panel"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取面试详情…</strong>
    </div>
    <div
      v-else-if="pageState === 'notFound'"
      class="panel state-panel"
    >
      <strong>面试不存在或不属于当前账号</strong>
      <p>页面不会泄漏其他求职者的排期信息。</p>
      <RouterLink
        class="button button--primary"
        to="/app/interviews"
      >
        返回列表
      </RouterLink>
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
      <strong>面试详情加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重新加载
      </button>
    </div>

    <template v-else-if="detail">
      <p
        v-if="successMessage"
        class="notice notice--success"
        role="status"
      >
        {{ successMessage }}
      </p>
      <section class="panel application-actions-panel">
        <div class="panel-heading">
          <div>
            <h2>本轮响应</h2>
            <p>提交后，最新面试安排会立即显示在当前页面。</p>
          </div>
          <span v-if="!canConfirm && !canDecline">当前没有可执行响应</span>
        </div>
        <div class="application-action-grid">
          <button
            v-if="canConfirm"
            class="button button--primary"
            type="button"
            @click="openResponse('CONFIRMED')"
          >
            确认参加
          </button>
          <button
            v-if="canDecline"
            class="button button--danger"
            type="button"
            @click="openResponse('DECLINED')"
          >
            拒绝本轮
          </button>
        </div>
      </section>
      <InterviewDetailContent :detail="detail" />
    </template>

    <div
      v-if="selectedResponse"
      class="dialog-backdrop"
      role="presentation"
      @click.self="closeResponse"
    >
      <section
        class="dialog-card"
        role="dialog"
        aria-modal="true"
        aria-labelledby="response-dialog-title"
      >
        <h2 id="response-dialog-title">
          {{ selectedResponse === 'CONFIRMED' ? '确认参加面试' : '拒绝本轮面试' }}
        </h2>
        <p>
          提交后企业会立即看到你的回复，请确认选择无误。
        </p>
        <label
          v-if="selectedResponse === 'DECLINED'"
          class="field"
        >
          <span>拒绝理由（可选）</span>
          <textarea
            v-model="declineReason"
            rows="4"
            :disabled="submitting"
          />
        </label>
        <p
          v-if="actionMessage"
          class="notice notice--error"
          role="alert"
        >
          {{ actionMessage }}
        </p>
        <div class="dialog-actions">
          <button
            class="button button--secondary"
            type="button"
            :disabled="submitting"
            @click="closeResponse"
          >
            返回
          </button>
          <button
            :class="[
              'button',
              selectedResponse === 'DECLINED'
                ? 'button--danger'
                : 'button--primary',
            ]"
            type="button"
            :disabled="
              submitting ||
                (selectedResponse === 'CONFIRMED' && !canConfirm) ||
                (selectedResponse === 'DECLINED' && !canDecline)
            "
            @click="submitResponse"
          >
            {{ submitting ? '提交中…' : '确认提交' }}
          </button>
        </div>
      </section>
    </div>
  </section>
</template>
