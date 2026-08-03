<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import BaseSideDrawer from '../../components/BaseSideDrawer.vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import {
  announcementAudienceLabels,
  announcementStatusLabels,
  type AnnouncementAudienceType,
  type AnnouncementDetail,
  type AnnouncementStatus,
  type AnnouncementSummary,
} from '../../types/announcement'
import {
  codePointLength,
  formatShanghaiTime,
} from '../../utils/dateTime'
import {
  userFacingContent,
  userFacingTitle,
} from '../../utils/userFacingContent'
import {
  getAdminAnnouncement,
  listAdminAnnouncements,
} from './adminAnnouncementApi'

type PageState = 'loading' | 'success' | 'empty' | 'error' | 'forbidden'

const filters = reactive<{
  status: '' | AnnouncementStatus
  audienceType: '' | AnnouncementAudienceType
  keyword: string
}>({ status: '', audienceType: '', keyword: '' })
const items = ref<AnnouncementSummary[]>([])
const pageState = ref<PageState>('loading')
const page = ref(1)
const size = 20
const total = ref(0)
const errorMessage = ref('')
const filterMessage = ref('')
const selectedDetail = ref<AnnouncementDetail | null>(null)
const detailLoading = ref(false)
const detailError = ref('')
const controller = new AbortController()
let requestSerial = 0

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

async function load(): Promise<void> {
  const keyword = filters.keyword.trim()
  if (
    filters.keyword &&
    (!keyword || codePointLength(keyword) > 100)
  ) {
    filterMessage.value = '关键词需为 1 至 100 个非空字符。'
    return
  }
  filterMessage.value = ''
  const serial = ++requestSerial
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const result = await listAdminAnnouncements(
      {
        page: page.value,
        size,
        status: filters.status || undefined,
        audienceType: filters.audienceType || undefined,
        keyword: keyword || undefined,
      },
      controller.signal,
    )
    if (serial !== requestSerial) return
    items.value = result.items
    page.value = result.page
    total.value = result.total
    pageState.value = result.items.length ? 'success' : 'empty'
  } catch (error) {
    if (controller.signal.aborted || serial !== requestSerial) return
    pageState.value =
      error instanceof ApiError && error.status === 403 ? 'forbidden' : 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

function applyFilters(): void {
  page.value = 1
  void load()
}

function resetFilters(): void {
  filters.status = ''
  filters.audienceType = ''
  filters.keyword = ''
  applyFilters()
}

function changePage(next: number): void {
  if (next < 1 || next > totalPages.value || next === page.value) return
  page.value = next
  void load()
}

async function openDetail(id: number): Promise<void> {
  selectedDetail.value = null
  detailError.value = ''
  detailLoading.value = true
  try {
    selectedDetail.value = await getAdminAnnouncement(id, controller.signal)
  } catch (error) {
    if (!controller.signal.aborted) detailError.value = getErrorMessage(error)
  } finally {
    detailLoading.value = false
  }
}

function closeDetail(): void {
  selectedDetail.value = null
  detailError.value = ''
  detailLoading.value = false
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="announcement-list-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          System announcements
        </p>
        <h1 id="announcement-list-title">
          系统公告
        </h1>
        <p>创建并维护面向求职者和企业的系统公告，随时查看发布状态和覆盖人数。</p>
      </div>
      <RouterLink
        class="button button--primary"
        to="/admin/system-announcements/new"
      >
        创建公告
      </RouterLink>
    </div>

    <form
      class="panel application-filter"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>关键词</span>
        <input
          v-model="filters.keyword"
          placeholder="标题或正文"
        >
      </label>
      <label class="field">
        <span>状态</span>
        <select v-model="filters.status">
          <option value="">
            全部状态
          </option>
          <option
            v-for="(label, value) in announcementStatusLabels"
            :key="value"
            :value="value"
          >
            {{ label }}
          </option>
        </select>
      </label>
      <label class="field">
        <span>受众</span>
        <select v-model="filters.audienceType">
          <option value="">
            全部受众
          </option>
          <option
            v-for="(label, value) in announcementAudienceLabels"
            :key="value"
            :value="value"
          >
            {{ label }}
          </option>
        </select>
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
      <strong>正在读取公告…</strong>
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
      <strong>公告列表加载失败</strong>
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
      <h2>没有符合条件的公告</h2>
      <p>可调整筛选，或创建第一份系统公告草稿。</p>
    </div>

    <template v-else>
      <div class="announcement-list">
        <article
          v-for="announcement in items"
          :key="announcement.id"
          class="panel announcement-list-item"
        >
          <div class="panel-heading">
            <div>
              <div class="badge-row">
                <span class="status-chip">
                  {{ announcementStatusLabels[announcement.status] }}
                </span>
                <span class="badge">
                  {{ announcementAudienceLabels[announcement.audienceType] }}
                </span>
              </div>
              <h2>{{ userFacingTitle(announcement.title) }}</h2>
            </div>
            <button
              class="button button--secondary button--small"
              type="button"
              @click="openDetail(announcement.id)"
            >
              查看详情
            </button>
          </div>
          <p>{{ userFacingContent(announcement.contentExcerpt) }}</p>
          <dl class="detail-grid">
            <div>
              <dt>发布状态</dt>
              <dd>{{ announcementStatusLabels[announcement.status] }}</dd>
            </div>
            <div>
              <dt>收件数量</dt>
              <dd>{{ announcement.recipientCount }}</dd>
            </div>
            <div>
              <dt>最近更新</dt>
              <dd>{{ formatShanghaiTime(announcement.updatedAt) }}</dd>
            </div>
          </dl>
        </article>
      </div>
      <nav
        v-if="totalPages > 1"
        class="pagination"
        aria-label="公告分页"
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

    <BaseSideDrawer
      v-if="detailLoading || detailError || selectedDetail"
      title="公告详情"
      description="快速查看公告内容和发送情况。"
      @close="closeDetail"
    >
      <div
        v-if="detailLoading"
        class="drawer-state"
      >
        <span class="spinner" />
        <strong>正在读取公告…</strong>
      </div>
      <div
        v-else-if="detailError"
        class="notice notice--error"
      >
        {{ detailError }}
      </div>
      <template v-else-if="selectedDetail">
        <div class="drawer-badge-row">
          <span class="status-chip">
            {{ announcementStatusLabels[selectedDetail.status] }}
          </span>
          <span class="badge">
            {{ announcementAudienceLabels[selectedDetail.audienceType] }}
          </span>
        </div>
        <section class="drawer-copy">
          <h3>{{ userFacingTitle(selectedDetail.title) }}</h3>
          <p>{{ userFacingContent(selectedDetail.content) }}</p>
        </section>
        <dl class="drawer-facts">
          <div><dt>覆盖人数</dt><dd>{{ selectedDetail.recipientCount }}</dd></div>
          <div><dt>创建时间</dt><dd>{{ formatShanghaiTime(selectedDetail.createdAt) }}</dd></div>
          <div><dt>最近更新</dt><dd>{{ formatShanghaiTime(selectedDetail.updatedAt) }}</dd></div>
          <div><dt>发布时间</dt><dd>{{ selectedDetail.publishedAt ? formatShanghaiTime(selectedDetail.publishedAt) : '尚未发布' }}</dd></div>
        </dl>
      </template>
      <template
        v-if="selectedDetail"
        #footer
      >
        <button
          class="button button--secondary"
          type="button"
          @click="closeDetail"
        >
          关闭
        </button>
        <RouterLink
          class="button button--primary"
          :to="`/admin/system-announcements/${selectedDetail.id}`"
        >
          管理公告
        </RouterLink>
      </template>
    </BaseSideDrawer>
  </section>
</template>
