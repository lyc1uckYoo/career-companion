<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { authStore } from '../../stores/authStore'
import { getErrorMessage } from '../../services/httpClient'
import type {
  CommunityCategoryCount,
  CommunityPostSummary,
  CommunitySort,
  CommunityStats,
  CommunityTagCount,
} from '../../types/community'
import {
  getCommunityCategories,
  getCommunityHotTags,
  getCommunityStats,
  listCommunityPosts,
} from './communityApi'

const categoryLabels: Record<number, string> = {
  1: '求职经验',
  2: '面试交流',
  3: '简历优化',
  4: '职场成长',
  5: '行业讨论',
  6: '校园生活',
}

const controller = new AbortController()
const loading = ref(true)
const errorMessage = ref('')
const posts = ref<CommunityPostSummary[]>([])
const total = ref(0)
const stats = ref<CommunityStats | null>(null)
const categories = ref<CommunityCategoryCount[]>([])
const hotTags = ref<CommunityTagCount[]>([])
const filters = reactive<{
  keyword: string
  categoryId: string
  sort: CommunitySort
  tag: string
  page: number
}>({
  keyword: '',
  categoryId: '',
  sort: 'RELEVANCE',
  tag: '',
  page: 1,
})

const canPublish = computed(
  () =>
    authStore.state.session?.principal.principalType === 'USER' &&
    authStore.hasPermission('COMMUNITY_USE'),
)
const pageCount = computed(() => Math.max(1, Math.ceil(total.value / 12)))

function categoryName(categoryId: number): string {
  return categoryLabels[categoryId] ?? `分类 ${categoryId}`
}

function tags(value: string | null): string[] {
  return value?.split(',').map((item) => item.trim()).filter(Boolean) ?? []
}

async function loadPosts(): Promise<void> {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await listCommunityPosts(
      {
        page: filters.page,
        size: 12,
        categoryId: filters.categoryId
          ? Number(filters.categoryId)
          : undefined,
        keyword: filters.keyword.trim() || undefined,
        tag: filters.tag || undefined,
        sort: filters.sort,
      },
      controller.signal,
    )
    posts.value = result.items
    total.value = result.total
  } catch (error) {
    if (!controller.signal.aborted) {
      errorMessage.value = getErrorMessage(error)
    }
  } finally {
    loading.value = false
  }
}

async function initialize(): Promise<void> {
  try {
    const [communityStats, categoryResult, tagResult] = await Promise.all([
      getCommunityStats(controller.signal),
      getCommunityCategories(controller.signal),
      getCommunityHotTags(controller.signal),
    ])
    stats.value = communityStats
    categories.value = categoryResult
    hotTags.value = tagResult
  } catch {
    // The post list remains usable when auxiliary summaries are unavailable.
  }
  await loadPosts()
}

function applyFilters(): void {
  filters.page = 1
  void loadPosts()
}

function selectTag(tag: string): void {
  filters.tag = filters.tag === tag ? '' : tag
  applyFilters()
}

function changePage(delta: number): void {
  const next = filters.page + delta
  if (next < 1 || next > pageCount.value) return
  filters.page = next
  void loadPosts()
}

onMounted(initialize)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section class="community-page">
    <header class="community-hero">
      <div>
        <p class="eyebrow">
          Community
        </p>
        <h1>社区交流中心</h1>
        <p>分享求职经验、面试复盘与职场成长记录。</p>
      </div>
      <div class="community-hero__actions">
        <RouterLink
          v-if="canPublish"
          class="button button--primary"
          to="/app/community/new"
        >
          发布帖子
        </RouterLink>
        <RouterLink
          v-if="canPublish"
          class="button button--secondary"
          to="/app/community"
        >
          我的社区
        </RouterLink>
        <RouterLink
          v-else
          class="button button--primary"
          :to="{ path: '/login', query: { redirect: '/community' } }"
        >
          登录后参与
        </RouterLink>
      </div>
    </header>

    <div
      v-if="stats"
      class="community-stats"
    >
      <div><strong>{{ stats.postCount }}</strong><span>公开帖子</span></div>
      <div><strong>{{ stats.interactionCount }}</strong><span>社区互动</span></div>
      <div><strong>{{ stats.activeUserCount }}</strong><span>近 30 天创作者</span></div>
    </div>

    <form
      class="panel community-filter"
      @submit.prevent="applyFilters"
    >
      <label class="field">
        <span>搜索内容</span>
        <input
          v-model="filters.keyword"
          maxlength="100"
          placeholder="标题、摘要或正文"
        >
      </label>
      <label class="field">
        <span>帖子分类</span>
        <select v-model="filters.categoryId">
          <option value="">全部分类</option>
          <option
            v-for="item in categories"
            :key="item.categoryId"
            :value="String(item.categoryId)"
          >
            {{ categoryName(item.categoryId) }}（{{ item.postCount }}）
          </option>
        </select>
      </label>
      <label class="field">
        <span>排序</span>
        <select v-model="filters.sort">
          <option value="RELEVANCE">综合热度</option>
          <option value="NEWEST">最新发布</option>
          <option value="HOT">热门</option>
          <option value="FEATURED">精华</option>
        </select>
      </label>
      <button
        class="button button--primary"
        type="submit"
      >
        查询
      </button>
    </form>

    <div
      v-if="hotTags.length"
      class="tag-strip"
      aria-label="热门标签"
    >
      <button
        v-for="item in hotTags"
        :key="item.tag"
        type="button"
        :class="{ active: filters.tag === item.tag }"
        @click="selectTag(item.tag)"
      >
        #{{ item.tag }} · {{ item.postCount }}
      </button>
    </div>

    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" />
      <strong>正在加载社区内容…</strong>
    </div>
    <div
      v-else-if="errorMessage"
      class="panel state-panel"
    >
      <strong>社区内容加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="loadPosts"
      >
        重试
      </button>
    </div>
    <div
      v-else-if="!posts.length"
      class="panel empty-panel"
    >
      <span class="empty-icon">✦</span>
      <h2>还没有匹配的帖子</h2>
      <p>换个分类或关键词看看。</p>
    </div>
    <div
      v-else
      class="community-grid"
    >
      <RouterLink
        v-for="post in posts"
        :key="post.id"
        class="panel community-card"
        :to="`/community/posts/${post.id}`"
      >
        <div class="community-card__meta">
          <span>{{ categoryName(post.categoryId) }}</span>
          <span v-if="post.hot">热门</span>
          <span v-if="post.featured">精华</span>
        </div>
        <h2>{{ post.title }}</h2>
        <p>{{ post.summary || post.title }}</p>
        <div class="tag-strip tag-strip--card">
          <span
            v-for="tag in tags(post.tags)"
            :key="tag"
          >#{{ tag }}</span>
        </div>
        <footer>
          <span>{{ post.authorName }}</span>
          <span>浏览 {{ post.viewCount }} · 赞 {{ post.likeCount }} · 评论 {{ post.commentCount }}</span>
        </footer>
      </RouterLink>
    </div>

    <div
      v-if="total > 12"
      class="pagination"
    >
      <button
        class="button button--secondary button--small"
        type="button"
        :disabled="filters.page <= 1"
        @click="changePage(-1)"
      >
        上一页
      </button>
      <span>第 {{ filters.page }} / {{ pageCount }} 页，共 {{ total }} 篇</span>
      <button
        class="button button--secondary button--small"
        type="button"
        :disabled="filters.page >= pageCount"
        @click="changePage(1)"
      >
        下一页
      </button>
    </div>
  </section>
</template>

<style scoped>
.community-page {
  display: grid;
  gap: 22px;
}
.community-hero {
  display: flex;
  min-height: 240px;
  align-items: center;
  justify-content: space-between;
  gap: 28px;
  padding: clamp(30px, 6vw, 62px);
  border-radius: 26px;
  color: white;
  background: linear-gradient(135deg, #122857, #315fc4 58%, #0f766e);
}
.community-hero h1 {
  margin: 8px 0;
  font-size: clamp(34px, 5vw, 54px);
}
.community-hero p:not(.eyebrow) {
  color: #dbeafe;
}
.community-hero__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.community-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}
.community-stats div {
  display: grid;
  gap: 4px;
  padding: 20px;
  border: 1px solid #dbe4f2;
  border-radius: 16px;
  background: white;
}
.community-stats strong {
  color: #1d4ed8;
  font-size: 28px;
}
.community-stats span,
.community-card p,
.community-card footer {
  color: #64748b;
}
.community-filter {
  display: grid;
  grid-template-columns: 1.5fr 1fr 1fr auto;
  align-items: end;
  gap: 14px;
  padding: 18px;
}
.tag-strip {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.tag-strip button,
.tag-strip span {
  padding: 7px 10px;
  border: 1px solid #dbe5ff;
  border-radius: 999px;
  color: #315fc4;
  background: #f5f8ff;
  font-size: 12px;
}
.tag-strip button {
  cursor: pointer;
}
.tag-strip button.active {
  color: white;
  background: #3563e9;
}
.community-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
  gap: 16px;
}
.community-card {
  display: grid;
  gap: 14px;
  padding: 22px;
  color: inherit;
  text-decoration: none;
}
.community-card h2 {
  margin: 0;
  color: #0f172a;
  font-size: 21px;
}
.community-card p {
  min-height: 48px;
  margin: 0;
  line-height: 1.65;
}
.community-card__meta,
.community-card footer {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
}
.community-card__meta span {
  padding: 4px 8px;
  border-radius: 999px;
  color: #1d4ed8;
  background: #dbeafe;
}
.tag-strip--card span {
  padding: 4px 8px;
}
@media (max-width: 760px) {
  .community-hero {
    align-items: flex-start;
    flex-direction: column;
  }
  .community-stats,
  .community-filter {
    grid-template-columns: 1fr;
  }
}
</style>
