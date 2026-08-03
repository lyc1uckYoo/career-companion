<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type { ResumeStatus, ResumeSummary } from '../../types/resume'
import {
  changeResumeStatus,
  deleteResume,
  listResumes,
  setDefaultResume,
} from './resumeApi'

type PageState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'

const pageState = ref<PageState>('loading')
const items = ref<ResumeSummary[]>([])
const page = ref(1)
const size = 6
const total = ref(0)
const errorMessage = ref('')
const actionMessage = ref('')
const pendingId = ref<number | null>(null)
const deleteTarget = ref<ResumeSummary | null>(null)
const confirmDeleteButton = ref<HTMLButtonElement | null>(null)
const controller = new AbortController()
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

const statusLabels: Record<ResumeStatus, string> = {
  DRAFT: '草稿',
  ACTIVE: '已启用',
  ARCHIVED: '已归档',
}

const templateLabels = {
  BASIC_01: '基础模板',
  CREATIVE_01: '创意模板',
  BUSINESS_01: '商务模板',
}

function nextStatuses(item: ResumeSummary): Array<{ value: ResumeStatus; label: string }> {
  if (item.status === 'DRAFT') {
    return [
      { value: 'ACTIVE', label: '启用' },
      { value: 'ARCHIVED', label: '归档' },
    ]
  }
  if (item.status === 'ACTIVE' && !item.defaultResume) {
    return [
      { value: 'DRAFT', label: '转为草稿' },
      { value: 'ARCHIVED', label: '归档' },
    ]
  }
  if (item.status === 'ARCHIVED') {
    return [{ value: 'DRAFT', label: '恢复为草稿' }]
  }
  return []
}

async function load(targetPage = page.value, clearAction = true): Promise<boolean> {
  pageState.value = 'loading'
  errorMessage.value = ''
  if (clearAction) actionMessage.value = ''
  try {
    const result = await listResumes(targetPage, size, controller.signal)
    items.value = result.items
    page.value = result.page
    total.value = result.total
    pageState.value = result.items.length ? 'success' : 'empty'
    return true
  } catch (error) {
    if (controller.signal.aborted) return false
    pageState.value = error instanceof ApiError && error.status === 403 ? 'forbidden' : 'error'
    errorMessage.value = getErrorMessage(error)
    return false
  }
}

async function runAction(
  item: ResumeSummary,
  action: () => Promise<unknown>,
  success: string,
): Promise<void> {
  pendingId.value = item.id
  actionMessage.value = ''
  errorMessage.value = ''
  try {
    await action()
    if (await load(page.value, false)) {
      actionMessage.value = success
    }
  } catch (error) {
    if (controller.signal.aborted) return
    errorMessage.value = getErrorMessage(error)
  } finally {
    pendingId.value = null
  }
}

async function updateStatus(item: ResumeSummary, status: ResumeStatus): Promise<void> {
  await runAction(
    item,
    () => changeResumeStatus(item.id, status, item.version, controller.signal),
    `“${item.title}”的状态已更新。`,
  )
}

async function makeDefault(item: ResumeSummary): Promise<void> {
  await runAction(
    item,
    () => setDefaultResume(item.id, item.version, controller.signal),
    `“${item.title}”已设为默认简历。`,
  )
}

function requestDelete(item: ResumeSummary): void {
  deleteTarget.value = item
}

async function confirmDelete(): Promise<void> {
  const item = deleteTarget.value
  if (!item) return
  deleteTarget.value = null
  await runAction(
    item,
    () => deleteResume(item.id, item.version, controller.signal),
    `“${item.title}”已删除。`,
  )
}

watch(deleteTarget, async (target) => {
  if (!target) return
  await nextTick()
  confirmDeleteButton.value?.focus()
})

onMounted(() => load())
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="resume-list-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Resume portfolio
        </p>
        <h1 id="resume-list-title">
          我的简历
        </h1>
        <p>集中管理你的简历，可随时编辑、预览或选择用于职位投递。</p>
      </div>
      <RouterLink
        class="button button--primary"
        to="/app/resumes/new"
      >
        新建简历
      </RouterLink>
    </div>

    <div
      v-if="actionMessage"
      class="notice notice--success"
      role="status"
    >
      {{ actionMessage }}
    </div>
    <div
      v-if="errorMessage && pageState !== 'error'"
      class="notice notice--error"
      role="alert"
    >
      {{ errorMessage }}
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
      <strong>正在读取简历列表…</strong>
    </div>

    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有简历管理权限</strong>
      <p>{{ errorMessage }}</p>
    </div>

    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>简历列表加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load()"
      >
        重新加载
      </button>
    </div>

    <div
      v-else-if="pageState === 'empty'"
      class="panel empty-panel"
    >
      <span class="empty-icon">＋</span>
      <h2>还没有简历</h2>
      <p>从一份草稿开始，完善后再启用并设为默认。</p>
      <RouterLink
        class="button button--primary"
        to="/app/resumes/new"
      >
        创建第一份简历
      </RouterLink>
    </div>

    <template v-else>
      <div class="resume-grid">
        <article
          v-for="item in items"
          :key="item.id"
          class="panel resume-card"
        >
          <div class="resume-card__top">
            <div>
              <div class="badge-row">
                <span :class="['badge', `badge--${item.status.toLowerCase()}`]">
                  {{ statusLabels[item.status] }}
                </span>
                <span
                  v-if="item.defaultResume"
                  class="badge badge--default"
                >默认</span>
              </div>
              <h2>{{ item.title }}</h2>
              <p>{{ item.targetPosition || '未设置目标岗位' }}</p>
            </div>
            <div
              class="completeness"
              :aria-label="`完整度 ${item.completeness}%`"
            >
              <strong>{{ item.completeness }}</strong>
              <span>%</span>
            </div>
          </div>

          <dl class="resume-meta">
            <div>
              <dt>模板</dt>
              <dd>{{ templateLabels[item.templateCode] }}</dd>
            </div>
            <div>
              <dt>默认投递</dt>
              <dd>{{ item.defaultResume ? '是' : '否' }}</dd>
            </div>
            <div>
              <dt>更新时间</dt>
              <dd>{{ new Date(item.updatedAt).toLocaleString('zh-CN') }}</dd>
            </div>
          </dl>

          <div class="card-actions">
            <RouterLink
              class="button button--secondary button--small"
              :to="`/app/resumes/${item.id}/preview`"
            >
              预览
            </RouterLink>
            <RouterLink
              class="button button--secondary button--small"
              :to="`/app/resumes/${item.id}/edit`"
            >
              编辑
            </RouterLink>
            <button
              v-if="item.status === 'ACTIVE' && !item.defaultResume"
              class="button button--ghost button--small"
              type="button"
              :disabled="pendingId === item.id"
              @click="makeDefault(item)"
            >
              设为默认
            </button>
            <button
              v-for="transition in nextStatuses(item)"
              :key="transition.value"
              class="button button--ghost button--small"
              type="button"
              :disabled="pendingId === item.id"
              @click="updateStatus(item, transition.value)"
            >
              {{ transition.label }}
            </button>
            <button
              class="button button--danger button--small"
              type="button"
              :disabled="pendingId === item.id"
              @click="requestDelete(item)"
            >
              删除
            </button>
          </div>
        </article>
      </div>

      <nav
        v-if="totalPages > 1"
        class="pagination"
        aria-label="简历分页"
      >
        <button
          class="button button--secondary button--small"
          type="button"
          :disabled="page <= 1"
          @click="load(page - 1)"
        >
          上一页
        </button>
        <span>第 {{ page }} / {{ totalPages }} 页，共 {{ total }} 份</span>
        <button
          class="button button--secondary button--small"
          type="button"
          :disabled="page >= totalPages"
          @click="load(page + 1)"
        >
          下一页
        </button>
      </nav>
    </template>

    <div
      v-if="deleteTarget"
      class="dialog-backdrop"
      @keydown.esc="deleteTarget = null"
      @click.self="deleteTarget = null"
    >
      <section
        class="confirm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="delete-dialog-title"
      >
        <p class="eyebrow">
          Destructive action
        </p>
        <h2 id="delete-dialog-title">
          确认删除简历
        </h2>
        <p>
          确定删除“{{ deleteTarget.title }}”吗？简历及其教育、经历和技能将一并删除，此操作不可恢复。
        </p>
        <div class="dialog-actions">
          <button
            class="button button--secondary"
            type="button"
            @click="deleteTarget = null"
          >
            取消
          </button>
          <button
            ref="confirmDeleteButton"
            class="button button--danger"
            type="button"
            @click="confirmDelete"
          >
            确认删除
          </button>
        </div>
      </section>
    </div>
  </section>
</template>
