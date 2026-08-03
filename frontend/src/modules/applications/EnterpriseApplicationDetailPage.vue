<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import type {
  ApplicationDetail,
  EnterpriseApplicationTargetStatus,
} from '../../types/application'
import {
  interviewStatusLabels,
  type InterviewSchedulePayload,
  type InterviewSummary,
} from '../../types/interview'
import InterviewScheduleForm from '../interviews/InterviewScheduleForm.vue'
import {
  listEnterpriseInterviews,
  scheduleEnterpriseInterview,
} from '../interviews/interviewApi'
import ApplicationDetailContent from './ApplicationDetailContent.vue'
import {
  getEnterpriseApplication,
  transitionEnterpriseApplication,
} from './applicationApi'

type PageState = 'loading' | 'success' | 'error' | 'notFound' | 'forbidden'

interface TransitionOption {
  targetStatus: EnterpriseApplicationTargetStatus
  label: string
  description: string
  danger?: boolean
}

const route = useRoute()
const router = useRouter()
const controller = new AbortController()
const pageState = ref<PageState>('loading')
const detail = ref<ApplicationDetail | null>(null)
const errorMessage = ref('')
const actionMessage = ref('')
const successMessage = ref('')
const selectedTransition = ref<TransitionOption | null>(null)
const rejectionReason = ref('')
const submitting = ref(false)
const showSchedule = ref(false)
const scheduleMessage = ref('')
const scheduleSubmitting = ref(false)
const recoveredInterview = ref<InterviewSummary | null>(null)
const scheduleRecoveryMessage = ref('')

const applicationId = computed(() => {
  const raw = route.params.applicationId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})

const transitionOptions = computed<TransitionOption[]>(() => {
  if (!detail.value) return []
  const options: TransitionOption[] = []
  if (detail.value.status === 'SUBMITTED') {
    options.push({
      targetStatus: 'SCREENING',
      label: '进入筛选',
      description: '开始处理候选人资料。',
    })
  }
  if (detail.value.status === 'SCREENING') {
    options.push({
      targetStatus: 'INTERVIEW',
      label: '进入面试阶段',
      description: '只更新投递阶段，不创建面试排期。',
    })
  }
  if (detail.value.status === 'INTERVIEW') {
    options.push({
      targetStatus: 'OFFER',
      label: '发放 Offer',
      description: '记录企业已给出 Offer。',
    })
  }
  if (['SUBMITTED', 'SCREENING', 'INTERVIEW'].includes(detail.value.status)) {
    options.push({
      targetStatus: 'REJECTED',
      label: '拒绝候选人',
      description: '终止本次申请，必须填写理由。',
      danger: true,
    })
  }
  return options
})

async function handleForbidden(): Promise<void> {
  pageState.value = 'forbidden'
  try {
    await authStore.refreshPermissions()
  } catch {
    // The private snapshot must still be cleared when permission refresh fails.
  } finally {
    detail.value = null
    showSchedule.value = false
    selectedTransition.value = null
    await router.replace({ name: 'enterprise-profile' })
  }
}

async function load(): Promise<boolean> {
  pageState.value = 'loading'
  errorMessage.value = ''
  if (applicationId.value === null) {
    detail.value = null
    pageState.value = 'notFound'
    return false
  }
  try {
    detail.value = await getEnterpriseApplication(
      applicationId.value,
      controller.signal,
    )
    pageState.value = 'success'
    return true
  } catch (error) {
    if (controller.signal.aborted) return false
    detail.value = null
    if (error instanceof ApiError && error.status === 404) {
      pageState.value = 'notFound'
    } else if (error instanceof ApiError && error.status === 403) {
      await handleForbidden()
    } else {
      pageState.value = 'error'
    }
    errorMessage.value = getErrorMessage(error)
    return false
  }
}

function openTransition(option: TransitionOption): void {
  selectedTransition.value = option
  actionMessage.value = ''
  successMessage.value = ''
}

function closeTransition(): void {
  if (submitting.value) return
  selectedTransition.value = null
  actionMessage.value = ''
}

function openSchedule(): void {
  scheduleMessage.value = ''
  scheduleRecoveryMessage.value = ''
  recoveredInterview.value = null
  showSchedule.value = true
}

function closeSchedule(): void {
  if (scheduleSubmitting.value) return
  showSchedule.value = false
  scheduleMessage.value = ''
  scheduleRecoveryMessage.value = ''
  recoveredInterview.value = null
}

async function transition(): Promise<void> {
  if (
    !detail.value ||
    !applicationId.value ||
    !selectedTransition.value ||
    submitting.value
  ) {
    return
  }
  const reason = rejectionReason.value.trim()
  if (
    selectedTransition.value.targetStatus === 'REJECTED' &&
    (reason.length < 2 || reason.length > 500)
  ) {
    actionMessage.value = '拒绝理由需填写 2 至 500 个字符。'
    return
  }

  const option = selectedTransition.value
  submitting.value = true
  actionMessage.value = ''
  try {
    detail.value = await transitionEnterpriseApplication(
      applicationId.value,
      option.targetStatus,
      detail.value.version,
      option.targetStatus === 'REJECTED' ? reason : null,
      controller.signal,
    )
    selectedTransition.value = null
    rejectionReason.value = ''
    successMessage.value = `${option.label}已完成，最新状态和时间线已同步。`
  } catch (error) {
    if (controller.signal.aborted) return
    const message = getErrorMessage(error)
    if (
      error instanceof ApiError &&
      ['APPLICATION_VERSION_CONFLICT', 'APPLICATION_STATE_CONFLICT'].includes(
        error.code,
      )
    ) {
      await load()
    } else if (error instanceof ApiError && error.status === 403) {
      await handleForbidden()
    }
    actionMessage.value = message
  } finally {
    submitting.value = false
  }
}

async function schedule(payload: InterviewSchedulePayload): Promise<void> {
  if (
    !detail.value ||
    !applicationId.value ||
    scheduleSubmitting.value ||
    detail.value.status !== 'INTERVIEW' ||
    !authStore.hasPermission('ENTERPRISE_JOB_MANAGE')
  ) {
    return
  }
  scheduleSubmitting.value = true
  scheduleMessage.value = ''
  scheduleRecoveryMessage.value = ''
  recoveredInterview.value = null
  successMessage.value = ''
  try {
    const interview = await scheduleEnterpriseInterview(
      applicationId.value,
      payload,
      controller.signal,
    )
    await router.push(`/enterprise/interviews/${interview.id}`)
  } catch (error) {
    if (controller.signal.aborted) return
    const message = getErrorMessage(error)
    if (error instanceof ApiError && error.status === 403) {
      await handleForbidden()
      return
    }
    if (
      error instanceof ApiError &&
      [
        'INTERVIEW_ACTIVE_SCHEDULE_EXISTS',
        'INTERVIEW_APPLICATION_STATE_CONFLICT',
      ].includes(error.code)
    ) {
      const applicationSnapshot = detail.value
      const interviewFacts = listEnterpriseInterviews(
        {
          page: 1,
          size: 100,
          jobId: applicationSnapshot.jobId,
          keyword: applicationSnapshot.resumeSnapshot.email,
          sort: 'TIME_DESC',
        },
        controller.signal,
      )
      const [applicationResult, interviewResult] = await Promise.allSettled([
        load(),
        interviewFacts,
      ])
      const applicationReloaded =
        applicationResult.status === 'fulfilled' &&
        applicationResult.value
      if (applicationReloaded && interviewResult.status === 'fulfilled') {
        recoveredInterview.value =
          interviewResult.value.items
            .filter(
              (interview) =>
                interview.applicationId === applicationSnapshot.id,
            )
            .sort((left, right) => right.roundNo - left.roundNo)[0] ?? null
        scheduleRecoveryMessage.value = recoveredInterview.value
          ? '已同步投递与当前企业面试事实，可查看最新排期后再决定下一步。'
          : '已同步投递与企业面试列表，当前未找到该投递的排期事实。'
      } else if (
        applicationReloaded &&
        interviewResult.status === 'rejected' &&
        !controller.signal.aborted
      ) {
        scheduleRecoveryMessage.value =
          '投递事实已重新读取；面试列表同步失败，请前往面试管理重试。'
      } else if (!controller.signal.aborted && pageState.value === 'error') {
        errorMessage.value = `${message} ${errorMessage.value}`
      }
    }
    scheduleMessage.value = message
  } finally {
    scheduleSubmitting.value = false
  }
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="enterprise-application-detail-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Candidate detail
        </p>
        <h1 id="enterprise-application-detail-title">
          候选人详情
        </h1>
        <p>查看候选人投递时提交的简历，并推进筛选、面试或录用流程。</p>
      </div>
      <RouterLink
        class="button button--secondary"
        to="/enterprise/applications"
      >
        返回候选人列表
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
      <strong>正在读取候选人详情…</strong>
    </div>
    <div
      v-else-if="pageState === 'notFound'"
      class="panel state-panel"
    >
      <strong>投递不存在或不属于当前企业</strong>
      <p>为保护候选人隐私，页面不会区分不存在与其他企业资源。</p>
      <RouterLink
        class="button button--primary"
        to="/enterprise/applications"
      >
        返回候选人列表
      </RouterLink>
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
      <strong>候选人详情加载失败</strong>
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
            <h2>处理候选人</h2>
            <p>请选择下一步处理结果，保存后候选人进度将同步更新。</p>
          </div>
          <span v-if="!transitionOptions.length">当前状态没有企业可执行动作</span>
        </div>
        <div
          v-if="transitionOptions.length || detail.status === 'INTERVIEW'"
          class="application-action-grid"
        >
          <button
            v-for="option in transitionOptions"
            :key="option.targetStatus"
            :class="[
              'button',
              option.danger ? 'button--danger' : 'button--primary',
            ]"
            type="button"
            @click="openTransition(option)"
          >
            {{ option.label }}
          </button>
          <button
            v-if="
              detail.status === 'INTERVIEW' &&
                authStore.hasPermission('ENTERPRISE_JOB_MANAGE')
            "
            class="button button--secondary"
            type="button"
            @click="openSchedule"
          >
            安排真实面试
          </button>
        </div>
      </section>

      <ApplicationDetailContent :detail="detail" />
    </template>

    <div
      v-if="selectedTransition && detail"
      class="dialog-backdrop"
      role="presentation"
      @click.self="closeTransition"
    >
      <form
        class="confirm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="transition-dialog-title"
        @submit.prevent="transition"
      >
        <h2 id="transition-dialog-title">
          确认{{ selectedTransition.label }}
        </h2>
        <p>{{ selectedTransition.description }}</p>
        <label
          v-if="selectedTransition.targetStatus === 'REJECTED'"
          class="field"
        >
          <span>拒绝理由</span>
          <textarea
            v-model="rejectionReason"
            maxlength="500"
            minlength="2"
            name="rejectionReason"
            required
            rows="4"
            :disabled="submitting"
          />
        </label>
        <p
          v-if="actionMessage"
          class="form-error"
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
            取消
          </button>
          <button
            :class="[
              'button',
              selectedTransition.danger ? 'button--danger' : 'button--primary',
            ]"
            type="submit"
            :disabled="submitting"
          >
            {{ submitting ? '正在提交…' : `确认${selectedTransition.label}` }}
          </button>
        </div>
      </form>
    </div>

    <div
      v-if="showSchedule && detail"
      class="dialog-backdrop"
      role="presentation"
    >
      <section
        class="dialog-card dialog-card--wide"
        role="dialog"
        aria-modal="true"
        aria-labelledby="schedule-dialog-title"
      >
        <h2 id="schedule-dialog-title">
          创建面试排期
        </h2>
        <p>填写本轮面试安排，创建后求职者将收到确认邀请。</p>
        <InterviewScheduleForm
          :submitting="scheduleSubmitting"
          :disabled="
            detail.status !== 'INTERVIEW' ||
              !authStore.hasPermission('ENTERPRISE_JOB_MANAGE')
          "
          submit-label="创建排期"
          @submit="schedule"
          @cancel="closeSchedule"
        />
        <p
          v-if="scheduleMessage"
          class="notice notice--error"
          role="alert"
        >
          {{ scheduleMessage }}
        </p>
        <p
          v-if="scheduleRecoveryMessage"
          class="notice notice--warning"
          role="status"
        >
          {{ scheduleRecoveryMessage }}
          <template v-if="recoveredInterview">
            当前为第 {{ recoveredInterview.roundNo }} 轮、
            {{ interviewStatusLabels[recoveredInterview.status] }}、
            已恢复。
            <RouterLink
              :to="`/enterprise/interviews/${recoveredInterview.id}`"
            >
              查看最新面试
            </RouterLink>
          </template>
          <RouterLink
            v-else
            to="/enterprise/interviews"
          >
            前往面试管理
          </RouterLink>
        </p>
      </section>
    </div>
  </section>
</template>
