<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import {
  notificationCategoryLabels,
  notificationTypeLabels,
  type NotificationCategory,
  type NotificationReadStatus,
  type NotificationSummary,
  type NotificationSurface,
} from '../../types/notification'
import {
  formatShanghaiTime,
  toShanghaiOffsetDateTime,
} from '../../utils/dateTime'
import {
  userFacingContent,
  userFacingTitle,
} from '../../utils/userFacingContent'
import {
  getUnreadCount,
  listNotifications,
  readAllNotifications,
} from './notificationApi'

type PageState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'

const props = defineProps<{ surface: NotificationSurface }>()
const route = useRoute()
const filters = reactive<{
  readStatus: '' | NotificationReadStatus
  category: '' | NotificationCategory
  dateFrom: string
  dateTo: string
}>({ readStatus: '', category: '', dateFrom: '', dateTo: '' })
const items = ref<NotificationSummary[]>([])
const pageState = ref<PageState>('loading')
const page = ref(1)
const size = 20
const total = ref(0)
const unreadCount = ref(0)
const errorMessage = ref('')
const filterMessage = ref('')
const actionMessage = ref(
  route.query.notice === 'unavailable'
    ? '该通知不存在、已撤回或当前不可访问，正文未保留在页面中。'
    : '',
)
const successMessage = ref('')
const submitting = ref(false)
const controller = new AbortController()
let requestSerial = 0

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))
const heading = computed(() =>
  props.surface === 'applicant' ? '我的通知' : '企业通知',
)
const detailPrefix = computed(() =>
  props.surface === 'applicant'
    ? '/app/notifications'
    : '/enterprise/notifications',
)

function parsedRange(): { dateFrom?: string; dateTo?: string } | null {
  const dateFrom = filters.dateFrom
    ? toShanghaiOffsetDateTime(filters.dateFrom)
    : undefined
  const dateTo = filters.dateTo
    ? toShanghaiOffsetDateTime(filters.dateTo)
    : undefined
  if (
    (filters.dateFrom && !dateFrom) ||
    (filters.dateTo && !dateTo) ||
    (dateFrom && dateTo && new Date(dateFrom) >= new Date(dateTo))
  ) {
    filterMessage.value = '时间范围必须有效，且结束时间严格晚于开始时间。'
    return null
  }
  filterMessage.value = ''
  return { dateFrom, dateTo }
}

async function loadUnread(): Promise<void> {
  try {
    const result = await getUnreadCount(props.surface, controller.signal)
    unreadCount.value = result.unreadCount
  } catch (error) {
    if (!controller.signal.aborted) actionMessage.value = getErrorMessage(error)
  }
}

async function load(): Promise<void> {
  const range = parsedRange()
  if (!range) return
  const serial = ++requestSerial
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const result = await listNotifications(
      props.surface,
      {
        page: page.value,
        size,
        readStatus: filters.readStatus || undefined,
        category: filters.category || undefined,
        ...range,
      },
      controller.signal,
    )
    if (serial !== requestSerial) return
    items.value = result.items
    page.value = result.page
    total.value = result.total
    pageState.value = result.items.length ? 'success' : 'empty'
    await loadUnread()
  } catch (error) {
    if (controller.signal.aborted || serial !== requestSerial) return
    pageState.value =
      error instanceof ApiError && error.status === 403 ? 'forbidden' : 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

async function readAll(): Promise<void> {
  if (submitting.value) return
  submitting.value = true
  actionMessage.value = ''
  successMessage.value = ''
  try {
    const result = await readAllNotifications(
      props.surface,
      controller.signal,
    )
    successMessage.value =
      result.updatedCount > 0
        ? `已将 ${result.updatedCount} 条通知标记为已读。`
        : '当前没有需要标记的未读通知。'
    await load()
  } catch (error) {
    if (!controller.signal.aborted) actionMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

function applyFilters(): void {
  page.value = 1
  void load()
}

function resetFilters(): void {
  filters.readStatus = ''
  filters.category = ''
  filters.dateFrom = ''
  filters.dateTo = ''
  applyFilters()
}

function changePage(next: number): void {
  if (next < 1 || next > totalPages.value || next === page.value) return
  page.value = next
  void load()
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    :aria-labelledby="`${surface}-notifications-title`"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Durable inbox
        </p>
        <h1 :id="`${surface}-notifications-title`">
          {{ heading }}
        </h1>
        <p>在这里查看面试、投递和平台消息，重要通知不会错过。</p>
      </div>
      <div class="notification-heading-actions">
        <span class="unread-pill">未读 {{ unreadCount }}</span>
        <button
          class="button button--secondary"
          type="button"
          :disabled="submitting"
          @click="readAll"
        >
          {{ submitting ? '处理中…' : '全部标记已读' }}
        </button>
      </div>
    </div>

    <p
      v-if="actionMessage"
      class="notice notice--warning"
      role="status"
    >
      {{ actionMessage }}
    </p>
    <p
      v-if="successMessage"
      class="notice notice--success"
      role="status"
    >
      {{ successMessage }}
    </p>

    <form
      class="panel application-filter interview-filter"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>已读状态</span>
        <select v-model="filters.readStatus">
          <option value="">
            全部
          </option>
          <option value="UNREAD">
            未读
          </option>
          <option value="READ">
            已读
          </option>
        </select>
      </label>
      <label class="field">
        <span>分类</span>
        <select v-model="filters.category">
          <option value="">
            全部分类
          </option>
          <option
            v-for="(label, value) in notificationCategoryLabels"
            :key="value"
            :value="value"
          >
            {{ label }}
          </option>
        </select>
      </label>
      <label class="field">
        <span>开始时间（含）</span>
        <input
          v-model="filters.dateFrom"
          type="datetime-local"
          step="1"
        >
      </label>
      <label class="field">
        <span>结束时间（不含）</span>
        <input
          v-model="filters.dateTo"
          type="datetime-local"
          step="1"
        >
      </label>
      <div class="application-filter__actions">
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
    <p
      v-if="filterMessage"
      class="notice notice--error"
      role="alert"
    >
      {{ filterMessage }}
    </p>

    <div
      v-if="pageState === 'loading'"
      class="panel state-panel"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取通知…</strong>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有当前通知中心访问权限</strong>
      <p>{{ errorMessage }}</p>
    </div>
    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>通知列表加载失败</strong>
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
      v-else-if="pageState === 'empty'"
      class="panel empty-panel"
    >
      <h2>没有符合条件的通知</h2>
      <p>归档与已撤回公告不会出现在默认列表中。</p>
    </div>

    <template v-else>
      <div class="notification-list">
        <RouterLink
          v-for="notification in items"
          :key="notification.id"
          :class="[
            'panel',
            'notification-item',
            { 'notification-item--unread': !notification.readAt },
          ]"
          :to="`${detailPrefix}/${notification.id}`"
        >
          <div class="notification-item__heading">
            <div>
              <span class="badge">
                {{ notificationCategoryLabels[notification.category] }}
              </span>
              <span
                v-if="!notification.readAt"
                class="unread-dot"
              >未读</span>
            </div>
            <time>{{ formatShanghaiTime(notification.createdAt) }}</time>
          </div>
          <h2>{{ userFacingTitle(notification.title) }}</h2>
          <p>{{ userFacingContent(notification.contentExcerpt) }}</p>
          <small>{{ notificationTypeLabels[notification.type] }}</small>
        </RouterLink>
      </div>
      <nav
        v-if="totalPages > 1"
        class="pagination"
        :aria-label="`${heading}分页`"
      >
        <button
          class="button button--secondary button--small"
          type="button"
          :disabled="page <= 1"
          @click="changePage(page - 1)"
        >
          上一页
        </button>
        <span>第 {{ page }} / {{ totalPages }} 页</span>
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
