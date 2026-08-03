<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import {
  announcementActionLabels,
  announcementAudienceLabels,
  announcementStatusLabels,
  type AnnouncementContentPayload,
  type AnnouncementDetail,
} from '../../types/announcement'
import {
  codePointLength,
  formatShanghaiTime,
} from '../../utils/dateTime'
import {
  userFacingContent,
  userFacingTitle,
} from '../../utils/userFacingContent'
import AdminAnnouncementEditor from './AdminAnnouncementEditor.vue'
import {
  getAdminAnnouncement,
  publishAdminAnnouncement,
  updateAdminAnnouncement,
  withdrawAdminAnnouncement,
} from './adminAnnouncementApi'

type PageState = 'loading' | 'success' | 'error' | 'notFound' | 'forbidden'

const route = useRoute()
const controller = new AbortController()
const pageState = ref<PageState>('loading')
const detail = ref<AnnouncementDetail | null>(null)
const errorMessage = ref('')
const actionMessage = ref('')
const successMessage = ref('')
const editing = ref(false)
const confirmingPublish = ref(false)
const confirmingWithdraw = ref(false)
const withdrawReason = ref('')
const submitting = ref(false)

const announcementId = computed(() => {
  const raw = route.params.announcementId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})

async function load(showLoading = true): Promise<void> {
  if (showLoading) pageState.value = 'loading'
  errorMessage.value = ''
  if (announcementId.value === null) {
    detail.value = null
    pageState.value = 'notFound'
    return
  }
  try {
    detail.value = await getAdminAnnouncement(
      announcementId.value,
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

function isConflict(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    [
      'ANNOUNCEMENT_VERSION_CONFLICT',
      'ANNOUNCEMENT_STATE_CONFLICT',
    ].includes(error.code)
  )
}

async function update(payload: AnnouncementContentPayload): Promise<void> {
  if (
    !detail.value ||
    announcementId.value === null ||
    submitting.value ||
    detail.value.status !== 'DRAFT'
  ) {
    return
  }
  submitting.value = true
  actionMessage.value = ''
  successMessage.value = ''
  try {
    detail.value = await updateAdminAnnouncement(
      announcementId.value,
      { ...payload, version: detail.value.version },
      controller.signal,
    )
    editing.value = false
    successMessage.value = '公告草稿更新成功。'
  } catch (error) {
    if (controller.signal.aborted) return
    const message = getErrorMessage(error)
    if (isConflict(error)) await load(false)
    actionMessage.value = message
  } finally {
    submitting.value = false
  }
}

async function publish(): Promise<void> {
  if (
    !detail.value ||
    announcementId.value === null ||
    submitting.value ||
    detail.value.status !== 'DRAFT'
  ) {
    return
  }
  submitting.value = true
  actionMessage.value = ''
  successMessage.value = ''
  try {
    detail.value = await publishAdminAnnouncement(
      announcementId.value,
      detail.value.version,
      controller.signal,
    )
    confirmingPublish.value = false
    successMessage.value = `公告已发布，已发送给 ${detail.value.recipientCount} 名用户。`
  } catch (error) {
    if (controller.signal.aborted) return
    const message = getErrorMessage(error)
    if (isConflict(error)) await load(false)
    actionMessage.value = message
  } finally {
    submitting.value = false
  }
}

async function withdraw(): Promise<void> {
  if (
    !detail.value ||
    announcementId.value === null ||
    submitting.value ||
    detail.value.status !== 'PUBLISHED'
  ) {
    return
  }
  const reason = withdrawReason.value.trim()
  const reasonLength = codePointLength(reason)
  if (reasonLength < 2 || reasonLength > 500) {
    actionMessage.value = '撤回理由需填写 2 至 500 个字符。'
    return
  }
  submitting.value = true
  actionMessage.value = ''
  successMessage.value = ''
  try {
    detail.value = await withdrawAdminAnnouncement(
      announcementId.value,
      detail.value.version,
      reason,
      controller.signal,
    )
    confirmingWithdraw.value = false
    withdrawReason.value = ''
    successMessage.value = '公告已撤回，用户将不再看到这条公告。'
  } catch (error) {
    if (controller.signal.aborted) return
    const message = getErrorMessage(error)
    if (isConflict(error)) await load(false)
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
    aria-labelledby="announcement-detail-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Announcement detail
        </p>
        <h1 id="announcement-detail-title">
          公告详情
        </h1>
        <p>查看公告正文、发送范围、覆盖人数和操作记录。</p>
      </div>
      <RouterLink
        class="button button--secondary"
        to="/admin/system-announcements"
      >
        返回公告列表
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
      <strong>正在读取公告详情…</strong>
    </div>
    <div
      v-else-if="pageState === 'notFound'"
      class="panel state-panel"
    >
      <strong>公告不存在</strong>
      <RouterLink
        class="button button--primary"
        to="/admin/system-announcements"
      >
        返回列表
      </RouterLink>
    </div>
    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有公告管理权限</strong>
      <p>{{ errorMessage }}</p>
    </div>
    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>公告详情加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load()"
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
        v-if="actionMessage && !editing && !confirmingPublish && !confirmingWithdraw"
        class="notice notice--error"
        role="alert"
      >
        {{ actionMessage }}
      </p>
      <section class="panel application-actions-panel">
        <div class="panel-heading">
          <div>
            <h2>公告动作</h2>
            <p>当前 {{ announcementStatusLabels[detail.status] }} · v{{ detail.version }}</p>
          </div>
          <span v-if="detail.status === 'WITHDRAWN'">撤回后为只读终态</span>
        </div>
        <div class="application-action-grid">
          <button
            v-if="detail.status === 'DRAFT'"
            class="button button--secondary"
            type="button"
            @click="editing = true"
          >
            编辑草稿
          </button>
          <button
            v-if="detail.status === 'DRAFT'"
            class="button button--primary"
            type="button"
            @click="confirmingPublish = true"
          >
            发布公告
          </button>
          <button
            v-if="detail.status === 'PUBLISHED'"
            class="button button--danger"
            type="button"
            @click="confirmingWithdraw = true"
          >
            撤回公告
          </button>
        </div>
      </section>

      <article class="panel announcement-detail">
        <div class="panel-heading">
          <div>
            <div class="badge-row">
              <span class="status-chip">
                {{ announcementStatusLabels[detail.status] }}
              </span>
              <span class="badge">
                {{ announcementAudienceLabels[detail.audienceType] }}
              </span>
            </div>
            <h2>{{ userFacingTitle(detail.title) }}</h2>
          </div>
        </div>
        <p class="announcement-detail__content">
          {{ userFacingContent(detail.content) }}
        </p>
        <dl class="detail-grid">
          <div>
            <dt>接收账号</dt>
            <dd>{{ detail.targetPrincipalId ?? '—' }}</dd>
          </div>
          <div>
            <dt>覆盖人数</dt>
            <dd>{{ detail.recipientCount }}</dd>
          </div>
          <div>
            <dt>创建者</dt>
            <dd>管理员 #{{ detail.createdBy }}</dd>
          </div>
          <div>
            <dt>创建时间</dt>
            <dd>{{ formatShanghaiTime(detail.createdAt) }}</dd>
          </div>
          <div>
            <dt>发布时间</dt>
            <dd>{{ formatShanghaiTime(detail.publishedAt) }}</dd>
          </div>
          <div>
            <dt>撤回时间</dt>
            <dd>{{ formatShanghaiTime(detail.withdrawnAt) }}</dd>
          </div>
        </dl>
      </article>

      <section class="panel application-timeline">
        <div class="panel-heading">
          <div>
            <h2>公告操作记录</h2>
            <p>按时间查看公告的创建、修改、发布和撤回记录。</p>
          </div>
          <span>{{ detail.events.length }} 条</span>
        </div>
        <div class="timeline-list">
          <article
            v-for="event in detail.events"
            :key="event.id"
            class="timeline-item"
          >
            <span
              class="timeline-dot"
              aria-hidden="true"
            />
            <strong>{{ announcementActionLabels[event.action] }}</strong>
            <span>管理员 #{{ event.actorId }}</span>
            <time>{{ formatShanghaiTime(event.occurredAt) }}</time>
            <p>
              {{ announcementStatusLabels[event.afterStatus] }} ·
              {{ announcementAudienceLabels[event.audienceType] }}
              <template v-if="event.targetPrincipalId">
                · #{{ event.targetPrincipalId }}
              </template>
            </p>
            <p v-if="event.reason">
              理由：{{ event.reason }}
            </p>
          </article>
        </div>
      </section>
    </template>

    <div
      v-if="editing && detail"
      class="dialog-backdrop"
      role="presentation"
    >
      <section
        class="dialog-card dialog-card--wide"
        role="dialog"
        aria-modal="true"
        aria-labelledby="announcement-edit-title"
      >
        <h2 id="announcement-edit-title">
          编辑公告草稿
        </h2>
        <p>保存后将立即更新公告草稿。</p>
        <AdminAnnouncementEditor
          :initial-title="detail.title"
          :initial-content="detail.content"
          :initial-audience-type="detail.audienceType"
          :initial-target-principal-id="detail.targetPrincipalId"
          :submitting="submitting"
          :disabled="detail.status !== 'DRAFT'"
          submit-label="保存修改"
          @submit="update"
          @cancel="editing = false"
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
      v-if="confirmingPublish"
      class="dialog-backdrop"
      role="presentation"
    >
      <section
        class="dialog-card"
        role="dialog"
        aria-modal="true"
        aria-labelledby="announcement-publish-title"
      >
        <h2 id="announcement-publish-title">
          确认发布公告
        </h2>
        <p>发布后正文和发送范围不能修改，请在发布前仔细确认。</p>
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
            @click="confirmingPublish = false"
          >
            返回
          </button>
          <button
            class="button button--primary"
            type="button"
            :disabled="submitting || detail?.status !== 'DRAFT'"
            @click="publish"
          >
            {{ submitting ? '发布中…' : '确认发布' }}
          </button>
        </div>
      </section>
    </div>

    <div
      v-if="confirmingWithdraw"
      class="dialog-backdrop"
      role="presentation"
    >
      <section
        class="dialog-card"
        role="dialog"
        aria-modal="true"
        aria-labelledby="announcement-withdraw-title"
      >
        <h2 id="announcement-withdraw-title">
          确认撤回公告
        </h2>
        <p>撤回后求职者和企业将不再看到这条公告，且不能再次发布。</p>
        <label class="field">
          <span>撤回理由<b>*</b></span>
          <textarea
            v-model="withdrawReason"
            rows="4"
            :disabled="submitting || detail?.status !== 'PUBLISHED'"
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
            @click="confirmingWithdraw = false"
          >
            返回
          </button>
          <button
            class="button button--danger"
            type="button"
            :disabled="submitting || detail?.status !== 'PUBLISHED'"
            @click="withdraw"
          >
            {{ submitting ? '撤回中…' : '确认撤回' }}
          </button>
        </div>
      </section>
    </div>
  </section>
</template>
