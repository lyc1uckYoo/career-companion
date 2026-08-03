<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import type {
  CommunityComment,
  CommunityPostDetail,
} from '../../types/community'
import { formatShanghaiTime } from '../../utils/dateTime'
import {
  createCommunityComment,
  getCommunityPost,
  listCommunityComments,
  setCommunityPostFavorited,
  setCommunityPostLiked,
  setCommunityUserFollowed,
} from './communityApi'

const route = useRoute()
const router = useRouter()
const controller = new AbortController()
const loading = ref(true)
const submitting = ref(false)
const errorMessage = ref('')
const actionMessage = ref('')
const post = ref<CommunityPostDetail | null>(null)
const comments = ref<CommunityComment[]>([])
const commentContent = ref('')

const postId = computed(() => {
  const raw = route.params.postId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})
const isApplicant = computed(
  () =>
    authStore.state.session?.principal.principalType === 'USER' &&
    authStore.hasPermission('COMMUNITY_USE'),
)
const isOwner = computed(
  () =>
    post.value?.authorId ===
    authStore.state.session?.principal.principalId,
)

function tags(value: string | null): string[] {
  return value?.split(',').map((item) => item.trim()).filter(Boolean) ?? []
}

async function load(): Promise<void> {
  if (postId.value === null) {
    await router.replace('/community')
    return
  }
  loading.value = true
  errorMessage.value = ''
  try {
    const [detail, commentPage] = await Promise.all([
      getCommunityPost(postId.value, controller.signal),
      listCommunityComments(postId.value, controller.signal),
    ])
    post.value = detail
    comments.value = commentPage.items
  } catch (error) {
    if (!controller.signal.aborted) {
      errorMessage.value = getErrorMessage(error)
    }
  } finally {
    loading.value = false
  }
}

async function requireApplicant(action: () => Promise<void>): Promise<void> {
  if (!isApplicant.value) {
    await router.push({
      path: '/login',
      query: { redirect: route.fullPath },
    })
    return
  }
  await action()
}

async function toggleLike(): Promise<void> {
  if (!post.value || submitting.value) return
  await requireApplicant(async () => {
    if (!post.value) return
    submitting.value = true
    actionMessage.value = ''
    try {
      const result = await setCommunityPostLiked(
        post.value.id,
        !post.value.liked,
      )
      post.value.liked = result.active
      post.value.likeCount = result.count
    } catch (error) {
      actionMessage.value = getErrorMessage(error)
    } finally {
      submitting.value = false
    }
  })
}

async function toggleFavorite(): Promise<void> {
  if (!post.value || submitting.value) return
  await requireApplicant(async () => {
    if (!post.value) return
    submitting.value = true
    actionMessage.value = ''
    try {
      const result = await setCommunityPostFavorited(
        post.value.id,
        !post.value.favorited,
      )
      post.value.favorited = result.active
      post.value.favoriteCount = result.count
    } catch (error) {
      actionMessage.value = getErrorMessage(error)
    } finally {
      submitting.value = false
    }
  })
}

async function toggleFollow(): Promise<void> {
  if (!post.value || isOwner.value || submitting.value) return
  await requireApplicant(async () => {
    if (!post.value) return
    submitting.value = true
    actionMessage.value = ''
    try {
      const result = await setCommunityUserFollowed(
        post.value.authorId,
        !post.value.followingAuthor,
      )
      post.value.followingAuthor = result.active
    } catch (error) {
      actionMessage.value = getErrorMessage(error)
    } finally {
      submitting.value = false
    }
  })
}

async function submitComment(): Promise<void> {
  if (!post.value || submitting.value || !commentContent.value.trim()) return
  await requireApplicant(async () => {
    if (!post.value) return
    submitting.value = true
    actionMessage.value = ''
    try {
      await createCommunityComment(post.value.id, {
        content: commentContent.value.trim(),
      })
      commentContent.value = ''
      const page = await listCommunityComments(post.value.id)
      comments.value = page.items
      post.value.commentCount = page.total
    } catch (error) {
      actionMessage.value = getErrorMessage(error)
    } finally {
      submitting.value = false
    }
  })
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section class="community-detail-page">
    <RouterLink
      class="back-link"
      to="/community"
    >
      ← 返回社区
    </RouterLink>

    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" />
      <strong>正在读取帖子…</strong>
    </div>
    <div
      v-else-if="errorMessage || !post"
      class="panel state-panel"
    >
      <strong>帖子暂不可用</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重试
      </button>
    </div>

    <template v-else>
      <article class="panel community-post">
        <header>
          <div class="community-post__badges">
            <span>分类 {{ post.categoryId }}</span>
            <span v-if="post.hot">热门</span>
            <span v-if="post.featured">精华</span>
          </div>
          <h1>{{ post.title }}</h1>
          <p v-if="post.summary">
            {{ post.summary }}
          </p>
          <div class="community-author">
            <span class="community-avatar">
              {{ post.authorName.slice(0, 1) }}
            </span>
            <div>
              <strong>{{ post.authorName }}</strong>
              <small>{{ formatShanghaiTime(post.publishedAt) }}</small>
            </div>
            <button
              v-if="!isOwner"
              class="button button--ghost button--small"
              type="button"
              :disabled="submitting"
              @click="toggleFollow"
            >
              {{ post.followingAuthor ? '取消关注' : '关注作者' }}
            </button>
            <RouterLink
              v-else
              class="button button--ghost button--small"
              :to="`/app/community/${post.id}/edit`"
            >
              编辑帖子
            </RouterLink>
          </div>
        </header>

        <div class="community-post__content">
          {{ post.content }}
        </div>

        <div class="community-tags">
          <span
            v-for="tag in tags(post.tags)"
            :key="tag"
          >#{{ tag }}</span>
        </div>
        <footer>
          <span>浏览 {{ post.viewCount }}</span>
          <button
            type="button"
            :class="{ active: post.liked }"
            :disabled="submitting"
            @click="toggleLike"
          >
            {{ post.liked ? '已点赞' : '点赞' }} {{ post.likeCount }}
          </button>
          <button
            type="button"
            :class="{ active: post.favorited }"
            :disabled="submitting"
            @click="toggleFavorite"
          >
            {{ post.favorited ? '已收藏' : '收藏' }} {{ post.favoriteCount }}
          </button>
          <span>评论 {{ post.commentCount }}</span>
        </footer>
      </article>

      <p
        v-if="actionMessage"
        class="notice notice--error"
      >
        {{ actionMessage }}
      </p>

      <section class="panel community-comments">
        <div class="section-heading">
          <div>
            <span>评</span>
            <h2>评论交流</h2>
          </div>
          <small>{{ comments.length }} 条</small>
        </div>
        <form
          class="comment-form"
          @submit.prevent="submitComment"
        >
          <textarea
            v-model="commentContent"
            maxlength="1000"
            rows="4"
            :placeholder="isApplicant ? '理性交流，分享你的看法' : '登录求职者账号后参与评论'"
          />
          <button
            class="button button--primary"
            type="submit"
            :disabled="submitting || !commentContent.trim()"
          >
            发表评论
          </button>
        </form>
        <div
          v-if="!comments.length"
          class="empty-comments"
        >
          还没有评论，来分享第一个观点吧。
        </div>
        <article
          v-for="comment in comments"
          :key="comment.id"
          class="comment-item"
        >
          <div>
            <strong>{{ comment.authorName }}</strong>
            <time>{{ formatShanghaiTime(comment.createdAt) }}</time>
          </div>
          <p>{{ comment.content }}</p>
        </article>
      </section>
    </template>
  </section>
</template>

<style scoped>
.community-detail-page {
  display: grid;
  width: min(100%, 980px);
  gap: 18px;
  margin: 0 auto;
}
.back-link {
  width: fit-content;
  color: #315fc4;
  text-decoration: none;
}
.community-post {
  overflow: hidden;
}
.community-post header,
.community-post__content,
.community-post footer,
.community-comments {
  padding: clamp(22px, 4vw, 34px);
}
.community-post header {
  border-bottom: 1px solid #e2e8f0;
  background: linear-gradient(180deg, #f8fbff, #fff);
}
.community-post h1 {
  margin: 12px 0;
  color: #0f172a;
  font-size: clamp(30px, 5vw, 46px);
}
.community-post header > p {
  color: #64748b;
  line-height: 1.7;
}
.community-post__badges,
.community-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.community-post__badges span,
.community-tags span {
  padding: 5px 9px;
  border-radius: 999px;
  color: #1d4ed8;
  background: #dbeafe;
  font-size: 12px;
  font-weight: 700;
}
.community-author {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 22px;
}
.community-author > div {
  display: grid;
  flex: 1;
  gap: 3px;
}
.community-author small {
  color: #64748b;
}
.community-avatar {
  display: grid;
  width: 42px;
  height: 42px;
  place-items: center;
  border-radius: 50%;
  color: white;
  background: linear-gradient(135deg, #3563e9, #14b8a6);
  font-weight: 800;
}
.community-post__content {
  min-height: 220px;
  color: #26354f;
  font-size: 16px;
  line-height: 1.9;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}
.community-tags {
  padding: 0 34px 24px;
}
.community-post footer {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  border-top: 1px solid #e2e8f0;
  color: #64748b;
}
.community-post footer button {
  border: 0;
  cursor: pointer;
  color: #475569;
  background: transparent;
}
.community-post footer button.active {
  color: #1d4ed8;
  font-weight: 800;
}
.community-comments {
  display: grid;
  gap: 16px;
}
.comment-form {
  display: grid;
  gap: 10px;
}
.comment-form textarea {
  padding: 13px;
  border: 1px solid #cbd5e1;
  border-radius: 11px;
  resize: vertical;
}
.comment-form .button {
  justify-self: end;
}
.comment-item {
  padding: 16px 0;
  border-top: 1px solid #e2e8f0;
}
.comment-item > div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}
.comment-item time,
.empty-comments {
  color: #94a3b8;
  font-size: 13px;
}
.comment-item p {
  margin: 9px 0 0;
  color: #334155;
  line-height: 1.7;
  white-space: pre-wrap;
}
</style>
