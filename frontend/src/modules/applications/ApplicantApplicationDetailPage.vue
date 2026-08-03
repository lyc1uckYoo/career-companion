<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type { ApplicationDetail } from '../../types/application'
import ApplicationWorkspacePanel from '../account/ApplicationWorkspacePanel.vue'
import ApplicationDetailContent from './ApplicationDetailContent.vue'
import {
  getApplicantApplication,
  withdrawApplicantApplication,
} from './applicationApi'

type PageState = 'loading' | 'success' | 'error' | 'notFound' | 'forbidden'

const route = useRoute()
const controller = new AbortController()
const pageState = ref<PageState>('loading')
const detail = ref<ApplicationDetail | null>(null)
const errorMessage = ref('')
const actionMessage = ref('')
const successMessage = ref('')
const withdrawOpen = ref(false)
const withdrawReason = ref('')
const submitting = ref(false)

const applicationId = computed(() => {
  const raw = route.params.applicationId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})
const canWithdraw = computed(
  () =>
    detail.value !== null &&
    ['SUBMITTED', 'SCREENING', 'INTERVIEW', 'OFFER'].includes(
      detail.value.status,
    ),
)

async function load(): Promise<void> {
  pageState.value = 'loading'
  errorMessage.value = ''
  if (applicationId.value === null) {
    pageState.value = 'notFound'
    return
  }
  try {
    detail.value = await getApplicantApplication(
      applicationId.value,
      controller.signal,
    )
    pageState.value = 'success'
  } catch (error) {
    if (controller.signal.aborted) return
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

function openWithdraw(): void {
  withdrawOpen.value = true
  actionMessage.value = ''
  successMessage.value = ''
}

function closeWithdraw(): void {
  if (submitting.value) return
  withdrawOpen.value = false
}

async function withdraw(): Promise<void> {
  if (!detail.value || !applicationId.value || submitting.value) return
  const normalizedReason = withdrawReason.value.trim()
  if (normalizedReason.length > 500) {
    actionMessage.value = '撤回理由最多填写 500 个字符。'
    return
  }
  submitting.value = true
  actionMessage.value = ''
  try {
    detail.value = await withdrawApplicantApplication(
      applicationId.value,
      detail.value.version,
      normalizedReason || null,
      controller.signal,
    )
    withdrawOpen.value = false
    withdrawReason.value = ''
    successMessage.value = '投递已撤回，最新状态和时间线已同步。'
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
    aria-labelledby="applicant-application-detail-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Application detail
        </p>
        <h1 id="applicant-application-detail-title">
          投递详情
        </h1>
        <p>查看本次申请提交的简历内容、处理进度和完整时间线。</p>
      </div>
      <div class="heading-actions">
        <RouterLink
          class="button button--secondary"
          to="/app/applications"
        >
          返回我的投递
        </RouterLink>
        <button
          v-if="pageState === 'success' && canWithdraw"
          class="button button--danger"
          type="button"
          @click="openWithdraw"
        >
          撤回投递
        </button>
      </div>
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
      <strong>正在读取投递详情…</strong>
    </div>
    <div
      v-else-if="pageState === 'notFound'"
      class="panel state-panel"
    >
      <strong>投递不存在或不属于当前账号</strong>
      <p>为保护隐私，页面不会区分不存在与非本人资源。</p>
      <RouterLink
        class="button button--primary"
        to="/app/applications"
      >
        返回投递列表
      </RouterLink>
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
      <strong>投递详情加载失败</strong>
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
      <ApplicationDetailContent :detail="detail" />
      <ApplicationWorkspacePanel :application-id="detail.id" />
    </template>

    <div
      v-if="withdrawOpen && detail"
      class="dialog-backdrop"
      role="presentation"
      @click.self="closeWithdraw"
    >
      <form
        class="confirm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="withdraw-dialog-title"
        @submit.prevent="withdraw"
      >
        <h2 id="withdraw-dialog-title">
          确认撤回投递
        </h2>
        <p>撤回后不能再次申请该职位，过往投递内容和进度记录仍会保留。</p>
        <label class="field">
          <span>撤回理由（可选）</span>
          <textarea
            v-model="withdrawReason"
            maxlength="500"
            name="withdrawReason"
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
            @click="closeWithdraw"
          >
            取消
          </button>
          <button
            class="button button--danger"
            type="submit"
            :disabled="submitting"
          >
            {{ submitting ? '正在撤回…' : '确认撤回' }}
          </button>
        </div>
      </form>
    </div>
  </section>
</template>
