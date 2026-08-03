<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import type {
  InterviewDetail,
  InterviewSchedulePayload,
  InterviewStatus,
} from '../../types/interview'
import {
  codePointLength,
  toShanghaiDateTimeLocal,
} from '../../utils/dateTime'
import InterviewDetailContent from './InterviewDetailContent.vue'
import InterviewScheduleForm from './InterviewScheduleForm.vue'
import {
  getEnterpriseInterview,
  rescheduleEnterpriseInterview,
  transitionEnterpriseInterview,
} from './interviewApi'

type PageState = 'loading' | 'success' | 'error' | 'notFound' | 'forbidden'
type TerminalStatus = Extract<
  InterviewStatus,
  'COMPLETED' | 'CANCELLED' | 'NO_SHOW'
>

const route = useRoute()
const router = useRouter()
const controller = new AbortController()
const pageState = ref<PageState>('loading')
const detail = ref<InterviewDetail | null>(null)
const errorMessage = ref('')
const actionMessage = ref('')
const successMessage = ref('')
const readOnlyMessage = ref('')
const showReschedule = ref(false)
const selectedTransition = ref<TerminalStatus | null>(null)
const cancellationReason = ref('')
const submitting = ref(false)
const now = ref(Date.now())
let clockTimer: ReturnType<typeof setInterval> | null = null

const interviewId = computed(() => {
  const raw = route.params.interviewId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})
const canWrite = computed(() =>
  !readOnlyMessage.value &&
  authStore.hasPermission('ENTERPRISE_JOB_MANAGE'),
)
const isScheduled = computed(() => detail.value?.status === 'SCHEDULED')
const canComplete = computed(
  () =>
    isScheduled.value &&
    detail.value !== null &&
    now.value >= new Date(detail.value.scheduledStartAt).getTime(),
)
const canMarkNoShow = computed(
  () =>
    isScheduled.value &&
    detail.value !== null &&
    now.value >=
      new Date(detail.value.scheduledStartAt).getTime() +
        detail.value.durationMinutes * 60_000,
)
const canSubmitTransition = computed(() => {
  if (!canWrite.value || !isScheduled.value || !selectedTransition.value) {
    return false
  }
  if (selectedTransition.value === 'COMPLETED') return canComplete.value
  if (selectedTransition.value === 'NO_SHOW') return canMarkNoShow.value
  return true
})

async function load(): Promise<void> {
  pageState.value = 'loading'
  errorMessage.value = ''
  if (interviewId.value === null) {
    detail.value = null
    pageState.value = 'notFound'
    return
  }
  try {
    detail.value = await getEnterpriseInterview(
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

async function handleWriteForbidden(message: string): Promise<void> {
  readOnlyMessage.value = '当前账号不能修改面试安排，但仍可查看历史记录。'
  actionMessage.value = message
  showReschedule.value = false
  selectedTransition.value = null
  try {
    await authStore.refreshPermissions()
  } catch {
    if (!controller.signal.aborted) {
      actionMessage.value =
        `${message} 当前暂时无法修改，请稍后刷新页面重试。`
    }
    return
  }
  if (authStore.hasPermission('ENTERPRISE_PROFILE_MANAGE')) {
    return
  } else {
    detail.value = null
    await router.replace({ name: 'enterprise-profile' })
  }
}

function isConflict(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    [
      'INTERVIEW_VERSION_CONFLICT',
      'INTERVIEW_STATE_CONFLICT',
      'INTERVIEW_TIME_CONFLICT',
    ].includes(error.code)
  )
}

async function reschedule(payload: InterviewSchedulePayload): Promise<void> {
  if (
    !detail.value ||
    interviewId.value === null ||
    submitting.value ||
    !canWrite.value ||
    !isScheduled.value
  ) {
    return
  }
  submitting.value = true
  actionMessage.value = ''
  try {
    detail.value = await rescheduleEnterpriseInterview(
      interviewId.value,
      {
        ...payload,
        durationMinutes: payload.durationMinutes ?? 60,
        version: detail.value.version,
      },
      controller.signal,
    )
    showReschedule.value = false
    successMessage.value = '面试已改期，正在等待求职者重新确认。'
  } catch (error) {
    if (controller.signal.aborted) return
    const message = getErrorMessage(error)
    if (error instanceof ApiError && error.status === 403) {
      await handleWriteForbidden(message)
    } else if (isConflict(error)) {
      await load()
      actionMessage.value = message
    } else {
      actionMessage.value = message
    }
  } finally {
    submitting.value = false
  }
}

function openTransition(status: TerminalStatus): void {
  selectedTransition.value = status
  cancellationReason.value = ''
  actionMessage.value = ''
  successMessage.value = ''
}

function closeTransition(): void {
  if (submitting.value) return
  selectedTransition.value = null
  actionMessage.value = ''
}

async function submitTransition(): Promise<void> {
  if (
    !detail.value ||
    interviewId.value === null ||
    !selectedTransition.value ||
    submitting.value ||
    !canSubmitTransition.value
  ) {
    return
  }
  const target = selectedTransition.value
  const reason = cancellationReason.value.trim()
  const reasonLength = codePointLength(reason)
  if (
    target === 'CANCELLED' &&
    (reasonLength < 2 || reasonLength > 500)
  ) {
    actionMessage.value = '取消理由需填写 2 至 500 个字符。'
    return
  }
  submitting.value = true
  actionMessage.value = ''
  try {
    detail.value = await transitionEnterpriseInterview(
      interviewId.value,
      target,
      detail.value.version,
      target === 'CANCELLED' ? reason : undefined,
      controller.signal,
    )
    selectedTransition.value = null
    cancellationReason.value = ''
    successMessage.value =
      target === 'COMPLETED'
        ? '已完成本轮面试。'
        : target === 'NO_SHOW'
          ? '已标记求职者未到场。'
          : '已取消本轮面试。'
  } catch (error) {
    if (controller.signal.aborted) return
    const message = getErrorMessage(error)
    if (error instanceof ApiError && error.status === 403) {
      await handleWriteForbidden(message)
    } else if (isConflict(error)) {
      await load()
      actionMessage.value = message
    } else {
      actionMessage.value = message
    }
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  void load()
  clockTimer = setInterval(() => {
    now.value = Date.now()
  }, 1_000)
})
onBeforeUnmount(() => {
  controller.abort()
  if (clockTimer) clearInterval(clockTimer)
})
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="enterprise-interview-detail-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Interview detail
        </p>
        <h1 id="enterprise-interview-detail-title">
          企业面试详情
        </h1>
        <p>查看候选人的面试安排与回复，并完成改期或结果登记。</p>
      </div>
      <RouterLink
        class="button button--secondary"
        to="/enterprise/interviews"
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
      <strong>面试不存在或不属于当前企业</strong>
      <p>页面不会泄漏其他企业的候选人信息。</p>
      <RouterLink
        class="button button--primary"
        to="/enterprise/interviews"
      >
        返回列表
      </RouterLink>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>企业面试读取权限已经失效</strong>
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
        v-if="readOnlyMessage"
        class="notice notice--warning"
        role="status"
      >
        {{ readOnlyMessage }}
      </p>
      <p
        v-if="successMessage"
        class="notice notice--success"
        role="status"
      >
        {{ successMessage }}
      </p>
      <p
        v-if="actionMessage && !showReschedule && !selectedTransition"
        class="notice notice--error"
        role="alert"
      >
        {{ actionMessage }}
      </p>
      <section class="panel application-actions-panel">
        <div class="panel-heading">
          <div>
            <h2>排期动作</h2>
            <p>操作完成后，页面会自动显示最新面试状态。</p>
          </div>
          <span v-if="!canWrite">当前账号仅可读取历史</span>
          <span v-else-if="!isScheduled">终态面试不可再次操作</span>
        </div>
        <div
          v-if="canWrite && isScheduled"
          class="application-action-grid"
        >
          <button
            class="button button--secondary"
            type="button"
            @click="showReschedule = true"
          >
            调整排期
          </button>
          <button
            class="button button--danger"
            type="button"
            @click="openTransition('CANCELLED')"
          >
            取消面试
          </button>
          <button
            v-if="canComplete"
            class="button button--primary"
            type="button"
            @click="openTransition('COMPLETED')"
          >
            完成面试
          </button>
          <button
            v-if="canMarkNoShow"
            class="button button--danger"
            type="button"
            @click="openTransition('NO_SHOW')"
          >
            标记未到场
          </button>
        </div>
      </section>
      <InterviewDetailContent
        :detail="detail"
        show-applicant-contact
      />
    </template>

    <div
      v-if="showReschedule && detail"
      class="dialog-backdrop"
      role="presentation"
    >
      <section
        class="dialog-card dialog-card--wide"
        role="dialog"
        aria-modal="true"
        aria-labelledby="reschedule-title"
      >
        <h2 id="reschedule-title">
          调整面试排期
        </h2>
        <p>保存后将重新邀请求职者确认新的面试时间。</p>
        <InterviewScheduleForm
          :submitting="submitting"
          :disabled="!canWrite || !isScheduled"
          :initial-scheduled-start-at="
            toShanghaiDateTimeLocal(detail.scheduledStartAt)
          "
          :initial-duration-minutes="detail.durationMinutes"
          :initial-method="detail.method"
          :initial-location-details="detail.locationDetails"
          :initial-enterprise-note="detail.enterpriseNote"
          submit-label="确认改期"
          @submit="reschedule"
          @cancel="showReschedule = false"
        />
        <p
          v-if="actionMessage"
          class="notice notice--error"
          role="alert"
        >
          {{ actionMessage }}
        </p>
      </section>
    </div>

    <div
      v-if="selectedTransition"
      class="dialog-backdrop"
      role="presentation"
      @click.self="closeTransition"
    >
      <section
        class="dialog-card"
        role="dialog"
        aria-modal="true"
        aria-labelledby="transition-title"
      >
        <h2 id="transition-title">
          {{
            selectedTransition === 'COMPLETED'
              ? '确认完成面试'
              : selectedTransition === 'NO_SHOW'
                ? '确认标记未到场'
                : '确认取消面试'
          }}
        </h2>
        <p>确认后将结束本轮面试，操作不能撤销。</p>
        <label
          v-if="selectedTransition === 'CANCELLED'"
          class="field"
        >
          <span>取消理由<b>*</b></span>
          <textarea
            v-model="cancellationReason"
            rows="4"
            :disabled="submitting || !canSubmitTransition"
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
            @click="closeTransition"
          >
            返回
          </button>
          <button
            class="button button--danger"
            type="button"
            :disabled="submitting || !canSubmitTransition"
            @click="submitTransition"
          >
            {{ submitting ? '提交中…' : '确认操作' }}
          </button>
        </div>
      </section>
    </div>
  </section>
</template>
