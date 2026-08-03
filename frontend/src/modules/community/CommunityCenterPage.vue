<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type {
  CommunityCenterStats,
  CommunityEditablePost,
  CommunityPostSummary,
  CommunityUserBrief,
} from '../../types/community'
import { formatShanghaiTime } from '../../utils/dateTime'
import {
  clearCommunityHistory,
  deleteCommunityPost,
  getCommunityCenterStats,
  listCommunityFollowers,
  listCommunityFollowing,
  listCommunityHistory,
  listFavoriteCommunityPosts,
  listOwnedCommunityPosts,
  setCommunityPostFavorited,
  setCommunityUserFollowed,
} from './communityApi'

type CenterTab =
  | 'published'
  | 'drafts'
  | 'favorites'
  | 'history'
  | 'following'
  | 'followers'

const loading = ref(true)
const errorMessage = ref('')
const successMessage = ref('')
const activeTab = ref<CenterTab>('published')
const stats = ref<CommunityCenterStats | null>(null)
const ownedPosts = ref<CommunityEditablePost[]>([])
const favoritePosts = ref<CommunityPostSummary[]>([])
const historyPosts = ref<CommunityPostSummary[]>([])
const following = ref<CommunityUserBrief[]>([])
const followers = ref<CommunityUserBrief[]>([])

const visibleOwnedPosts = computed(() =>
  ownedPosts.value.filter((post) =>
    activeTab.value === 'drafts'
      ? post.status === 'DRAFT'
      : post.status === 'PUBLISHED',
  ),
)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = ''
  try {
    const [centerStats, published, drafts, favorites, history, followingPage, followersPage] =
      await Promise.all([
        getCommunityCenterStats(),
        listOwnedCommunityPosts('PUBLISHED'),
        listOwnedCommunityPosts('DRAFT'),
        listFavoriteCommunityPosts(),
        listCommunityHistory(),
        listCommunityFollowing(),
        listCommunityFollowers(),
      ])
    stats.value = centerStats
    ownedPosts.value = [...published.items, ...drafts.items]
    favoritePosts.value = favorites.items
    historyPosts.value = history.items
    following.value = followingPage.items
    followers.value = followersPage.items
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function removePost(post: CommunityEditablePost): Promise<void> {
  if (!window.confirm(`确认删除“${post.title}”吗？`)) return
  try {
    await deleteCommunityPost(post.id)
    ownedPosts.value = ownedPosts.value.filter((item) => item.id !== post.id)
    if (stats.value) {
      if (post.status === 'DRAFT') stats.value.drafts -= 1
      else stats.value.publishedPosts -= 1
    }
    successMessage.value = '帖子已删除。'
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  }
}

async function removeFavorite(post: CommunityPostSummary): Promise<void> {
  try {
    await setCommunityPostFavorited(post.id, false)
    favoritePosts.value = favoritePosts.value.filter((item) => item.id !== post.id)
    if (stats.value) stats.value.favorites -= 1
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  }
}

async function clearHistory(): Promise<void> {
  if (!window.confirm('确认清空全部社区浏览历史吗？')) return
  try {
    await clearCommunityHistory()
    historyPosts.value = []
    successMessage.value = '浏览历史已清空。'
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  }
}

async function unfollow(user: CommunityUserBrief): Promise<void> {
  try {
    await setCommunityUserFollowed(user.userId, false)
    following.value = following.value.filter((item) => item.userId !== user.userId)
    const follower = followers.value.find((item) => item.userId === user.userId)
    if (follower) follower.followedByCurrentUser = false
    if (stats.value) stats.value.following -= 1
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  }
}

async function toggleFollower(user: CommunityUserBrief): Promise<void> {
  try {
    const result = await setCommunityUserFollowed(
      user.userId,
      !user.followedByCurrentUser,
    )
    user.followedByCurrentUser = result.active
    await load()
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  }
}

onMounted(load)
</script>

<template>
  <section class="page-section community-center">
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          My community
        </p>
        <h1>个人社区中心</h1>
        <p>管理帖子、草稿、收藏、浏览历史和关注关系。</p>
      </div>
      <div class="heading-actions">
        <RouterLink
          class="button button--secondary"
          to="/community"
        >
          社区大厅
        </RouterLink>
        <RouterLink
          class="button button--primary"
          to="/app/community/new"
        >
          发布帖子
        </RouterLink>
      </div>
    </div>

    <p
      v-if="errorMessage"
      class="notice notice--error"
    >
      {{ errorMessage }}
    </p>
    <p
      v-if="successMessage"
      class="notice notice--success"
    >
      {{ successMessage }}
    </p>

    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" />
      <strong>正在加载社区中心…</strong>
    </div>
    <template v-else>
      <div
        v-if="stats"
        class="community-center__stats"
      >
        <button
          type="button"
          @click="activeTab = 'published'"
        >
          <strong>{{ stats.publishedPosts }}</strong><span>已发布</span>
        </button>
        <button
          type="button"
          @click="activeTab = 'drafts'"
        >
          <strong>{{ stats.drafts }}</strong><span>草稿</span>
        </button>
        <button
          type="button"
          @click="activeTab = 'favorites'"
        >
          <strong>{{ stats.favorites }}</strong><span>收藏</span>
        </button>
        <button
          type="button"
          @click="activeTab = 'following'"
        >
          <strong>{{ stats.following }}</strong><span>关注</span>
        </button>
        <button
          type="button"
          @click="activeTab = 'followers'"
        >
          <strong>{{ stats.followers }}</strong><span>粉丝</span>
        </button>
        <div><strong>{{ stats.totalLikes }}</strong><span>获赞</span></div>
        <RouterLink to="/app/notifications">
          <strong>{{ stats.unreadCommunityNotifications }}</strong><span>社区未读通知</span>
        </RouterLink>
      </div>

      <div class="panel center-tabs">
        <button
          v-for="tab in ([
            ['published', '我的帖子'],
            ['drafts', '草稿箱'],
            ['favorites', '我的收藏'],
            ['history', '浏览历史'],
            ['following', '我的关注'],
            ['followers', '我的粉丝'],
          ] as const)"
          :key="tab[0]"
          type="button"
          :class="{ active: activeTab === tab[0] }"
          @click="activeTab = tab[0]"
        >
          {{ tab[1] }}
        </button>
      </div>

      <div
        v-if="activeTab === 'published' || activeTab === 'drafts'"
        class="center-list"
      >
        <article
          v-for="post in visibleOwnedPosts"
          :key="post.id"
          class="panel center-item"
        >
          <div>
            <span class="badge">{{ post.status === 'DRAFT' ? '草稿' : '已发布' }}</span>
            <h2>{{ post.title }}</h2>
            <small>更新于 {{ formatShanghaiTime(post.updatedAt) }}</small>
          </div>
          <div class="center-item__actions">
            <RouterLink
              v-if="post.status === 'PUBLISHED'"
              class="button button--ghost button--small"
              :to="`/community/posts/${post.id}`"
            >
              查看
            </RouterLink>
            <RouterLink
              class="button button--secondary button--small"
              :to="`/app/community/${post.id}/edit`"
            >
              编辑
            </RouterLink>
            <button
              class="button button--danger button--small"
              type="button"
              @click="removePost(post)"
            >
              删除
            </button>
          </div>
        </article>
      </div>

      <div
        v-else-if="activeTab === 'favorites' || activeTab === 'history'"
        class="center-list"
      >
        <div
          v-if="activeTab === 'history' && historyPosts.length"
          class="center-list__tools"
        >
          <button
            class="button button--danger button--small"
            type="button"
            @click="clearHistory"
          >
            清空历史
          </button>
        </div>
        <article
          v-for="post in activeTab === 'favorites' ? favoritePosts : historyPosts"
          :key="post.id"
          class="panel center-item"
        >
          <div>
            <h2>{{ post.title }}</h2>
            <small>{{ post.authorName }} · 赞 {{ post.likeCount }} · 评论 {{ post.commentCount }}</small>
          </div>
          <div class="center-item__actions">
            <RouterLink
              class="button button--ghost button--small"
              :to="`/community/posts/${post.id}`"
            >
              查看
            </RouterLink>
            <button
              v-if="activeTab === 'favorites'"
              class="button button--danger button--small"
              type="button"
              @click="removeFavorite(post)"
            >
              取消收藏
            </button>
          </div>
        </article>
      </div>

      <div
        v-else
        class="center-list"
      >
        <article
          v-for="user in activeTab === 'following' ? following : followers"
          :key="user.userId"
          class="panel center-item"
        >
          <div>
            <h2>{{ user.nickname }}</h2>
            <small>帖子 {{ user.publishedPostCount }} · 粉丝 {{ user.followerCount }}</small>
          </div>
          <button
            class="button button--secondary button--small"
            type="button"
            @click="activeTab === 'following' ? unfollow(user) : toggleFollower(user)"
          >
            {{ activeTab === 'following' ? '取消关注' : (user.followedByCurrentUser ? '取消回关' : '回关') }}
          </button>
        </article>
      </div>

      <div
        v-if="
          (activeTab === 'published' || activeTab === 'drafts') && !visibleOwnedPosts.length ||
            activeTab === 'favorites' && !favoritePosts.length ||
            activeTab === 'history' && !historyPosts.length ||
            activeTab === 'following' && !following.length ||
            activeTab === 'followers' && !followers.length
        "
        class="panel empty-panel"
      >
        <span class="empty-icon">✦</span>
        <h2>这里暂时没有内容</h2>
      </div>
    </template>
  </section>
</template>

<style scoped>
.community-center {
  display: grid;
  gap: 20px;
}
.community-center__stats {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 10px;
}
.community-center__stats > * {
  display: grid;
  gap: 4px;
  padding: 16px;
  border: 1px solid #dbe4f2;
  border-radius: 14px;
  cursor: pointer;
  color: inherit;
  background: white;
  text-align: left;
  text-decoration: none;
}
.community-center__stats strong {
  color: #1d4ed8;
  font-size: 25px;
}
.community-center__stats span {
  color: #64748b;
  font-size: 12px;
}
.center-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 8px;
}
.center-tabs button {
  padding: 10px 15px;
  border: 0;
  border-radius: 9px;
  cursor: pointer;
  color: #64748b;
  background: transparent;
  font-weight: 700;
}
.center-tabs button.active {
  color: #1d4ed8;
  background: #eef3ff;
}
.center-list {
  display: grid;
  gap: 12px;
}
.center-list__tools {
  display: flex;
  justify-content: flex-end;
}
.center-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 20px;
}
.center-item h2 {
  margin: 7px 0;
  color: #0f172a;
  font-size: 19px;
}
.center-item small {
  color: #64748b;
}
.center-item__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
@media (max-width: 1000px) {
  .community-center__stats {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
@media (max-width: 640px) {
  .community-center__stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .center-item {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
