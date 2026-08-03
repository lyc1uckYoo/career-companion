<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter, type RouteLocationRaw } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import {
  notificationCategoryLabels,
  notificationTypeLabels,
  type NotificationDetail,
  type NotificationSurface,
} from '../../types/notification'
import { formatShanghaiTime } from '../../utils/dateTime'
import {
  userFacingContent,
  userFacingTitle,
} from '../../utils/userFacingContent'
import {
  archiveNotification,
  getNotification,
  getUnreadCount,
  readNotification,
} from './notificationApi'

type PageState = 'loading' | 'success' | 'error' | 'forbidden'

const props = defineProps<{ surface: NotificationSurface }>()
const route = useRoute()
const router = useRouter()
const controller = new AbortController()
const pageState = ref<PageState>('loading')
const detail = ref<NotificationDetail | null>(null)
const errorMessage = ref('')
const actionMessage = ref('')
const successMessage = ref('')
const unreadCount = ref(0)
const submitting = ref(false)

const notificationId = computed(() => {
  const raw = route.params.notificationId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})
const listPath = computed(() =>
  props.surface === 'applicant'
    ? '/app/notifications'
    : '/enterprise/notifications',
)
const actionTarget = computed<RouteLocationRaw | null>(() => {
  const current = detail.value
  if (!current?.actionResourceId || current.actionKind === 'NONE') return null
  if (props.surface === 'applicant') {
    if (current.actionKind === 'APPLICATION_DETAIL') {
      return `/app/applications/${current.actionResourceId}`
    }
    if (current.actionKind === 'INTERVIEW_DETAIL') {
      return `/app/interviews/${current.actionResourceId}`
    }
    return `/community/posts/${current.actionResourceId}`
  }
  if (current.actionKind === 'INTERVIEW_DETAIL') {
    return `/enterprise/interviews/${current.actionResourceId}`
  }
  return authStore.hasPermission('ENTERPRISE_JOB_MANAGE')
    ? `/enterprise/applications/${current.actionResourceId}`
    : null
})
const actionUnavailable = computed(
  () =>
    props.surface === 'enterprise' &&
    detail.value?.actionKind === 'APPLICATION_DETAIL' &&
    !authStore.hasPermission('ENTERPRISE_JOB_MANAGE'),
)

async function returnUnavailable(): Promise<void> {
  detail.value = null
  await router.replace({
    path: listPath.value,
    query: { notice: 'unavailable' },
  })
}

async function refreshUnread(): Promise<void> {
  const result = await getUnreadCount(props.surface, controller.signal)
  unreadCount.value = result.unreadCount
}

async function load(): Promise<void> {
  pageState.value = 'loading'
  errorMessage.value = ''
  if (notificationId.value === null) {
    await returnUnavailable()
    return
  }
  try {
    detail.value = await getNotification(
      props.surface,
      notificationId.value,
      controller.signal,
    )
    pageState.value = 'success'
    await refreshUnread()
  } catch (error) {
    if (controller.signal.aborted) return
    if (error instanceof ApiError && error.status === 404) {
      await returnUnavailable()
      return
    }
    detail.value = null
    pageState.value =
      error instanceof ApiError && error.status === 403 ? 'forbidden' : 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

async function markRead(): Promise<void> {
  if (!detail.value || notificationId.value === null || submitting.value) return
  submitting.value = true
  actionMessage.value = ''
  try {
    detail.value = await readNotification(
      props.surface,
      notificationId.value,
      controller.signal,
    )
    await refreshUnread()
    successMessage.value = '通知已标记为已读。'
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      await returnUnavailable()
    } else if (!controller.signal.aborted) {
      actionMessage.value = getErrorMessage(error)
    }
  } finally {
    submitting.value = false
  }
}

async function archive(): Promise<void> {
  if (!detail.value || notificationId.value === null || submitting.value) return
  submitting.value = true
  actionMessage.value = ''
  try {
    detail.value = await archiveNotification(
      props.surface,
      notificationId.value,
      controller.signal,
    )
    await refreshUnread()
    successMessage.value = '通知已归档，默认列表将不再显示。'
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      await returnUnavailable()
    } else if (!controller.signal.aborted) {
      actionMessage.value = getErrorMessage(error)
    }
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
    aria-labelledby="notification-detail-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Notification detail
        </p>
        <h1 id="notification-detail-title">
          通知详情
        </h1>
        <p>查看完整消息内容，当前还有 {{ unreadCount }} 条未读通知。</p>
      </div>
      <RouterLink
        class="button button--secondary"
        :to="listPath"
      >
        返回通知列表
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
      <strong>正在读取通知详情…</strong>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有当前通知访问权限</strong>
      <p>{{ errorMessage }}</p>
    </div>
    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>通知详情加载失败</strong>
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
      <p
        v-if="actionMessage"
        class="notice notice--error"
        role="alert"
      >
        {{ actionMessage }}
      </p>
      <article class="panel notification-detail">
        <div class="notification-item__heading">
          <div class="badge-row">
            <span class="badge">
              {{ notificationCategoryLabels[detail.category] }}
            </span>
            <span class="badge">
              {{ notificationTypeLabels[detail.type] }}
            </span>
            <span
              v-if="!detail.readAt"
              class="unread-dot"
            >未读</span>
          </div>
          <time>{{ formatShanghaiTime(detail.createdAt) }}</time>
        </div>
        <h2>{{ userFacingTitle(detail.title) }}</h2>
        <p class="notification-detail__content">
          {{ userFacingContent(detail.content) }}
        </p>
        <dl class="detail-grid">
          <div>
            <dt>已读时间</dt>
            <dd>{{ formatShanghaiTime(detail.readAt) }}</dd>
          </div>
          <div>
            <dt>归档时间</dt>
            <dd>{{ formatShanghaiTime(detail.archivedAt) }}</dd>
          </div>
        </dl>
        <div class="application-action-grid">
          <button
            v-if="!detail.readAt"
            class="button button--primary"
            type="button"
            :disabled="submitting"
            @click="markRead"
          >
            标记已读
          </button>
          <button
            class="button button--secondary"
            type="button"
            :disabled="submitting"
            @click="archive"
          >
            {{ detail.archivedAt ? '已归档（再次确认）' : '归档通知' }}
          </button>
          <RouterLink
            v-if="actionTarget"
            class="button button--ghost"
            :to="actionTarget"
          >
            查看关联业务
          </RouterLink>
        </div>
        <p
          v-if="actionUnavailable"
          class="notice notice--warning"
        >
          当前企业账号没有候选人管理权限，关联投递暂不可访问。
        </p>
      </article>
    </template>
  </section>
</template>
