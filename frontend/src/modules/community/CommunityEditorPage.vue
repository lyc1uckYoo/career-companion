<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getErrorMessage } from '../../services/httpClient'
import type {
  CommunityPostInput,
  CommunityPostStatus,
} from '../../types/community'
import {
  createCommunityPost,
  getOwnedCommunityPost,
  updateCommunityPost,
} from './communityApi'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const submitting = ref(false)
const errorMessage = ref('')
const postId = computed(() => {
  const raw = route.params.postId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})
const form = reactive<CommunityPostInput>({
  categoryId: 1,
  title: '',
  summary: '',
  tags: '',
  content: '',
  status: 'DRAFT',
})

async function load(): Promise<void> {
  if (postId.value === null) return
  loading.value = true
  errorMessage.value = ''
  try {
    const post = await getOwnedCommunityPost(postId.value)
    form.categoryId = post.categoryId
    form.title = post.title
    form.summary = post.summary ?? ''
    form.tags = post.tags ?? ''
    form.content = post.content
    form.status = post.status
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function save(status: CommunityPostStatus): Promise<void> {
  if (submitting.value) return
  submitting.value = true
  errorMessage.value = ''
  const payload: CommunityPostInput = {
    categoryId: form.categoryId,
    title: form.title.trim(),
    summary: form.summary.trim(),
    tags: form.tags.trim(),
    content: form.content.trim(),
    status,
  }
  try {
    if (postId.value === null) {
      const createdId = await createCommunityPost(payload)
      await router.replace(
        status === 'PUBLISHED'
          ? `/community/posts/${createdId}`
          : '/app/community',
      )
    } else {
      await updateCommunityPost(postId.value, payload)
      await router.replace(
        status === 'PUBLISHED'
          ? `/community/posts/${postId.value}`
          : '/app/community',
      )
    }
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-section community-editor">
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Community editor
        </p>
        <h1>{{ postId ? '编辑帖子' : '发布新帖子' }}</h1>
        <p>可以先保存草稿，确认内容后再公开发布。</p>
      </div>
      <RouterLink
        class="button button--secondary"
        to="/app/community"
      >
        返回社区中心
      </RouterLink>
    </div>

    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" />
      <strong>正在读取帖子…</strong>
    </div>
    <form
      v-else
      class="panel form-panel community-editor__form"
      @submit.prevent="save('PUBLISHED')"
    >
      <p
        v-if="errorMessage"
        class="notice notice--error"
      >
        {{ errorMessage }}
      </p>
      <div class="form-grid">
        <label class="field">
          <span>分类 <b>*</b></span>
          <select v-model.number="form.categoryId">
            <option :value="1">求职经验</option>
            <option :value="2">面试交流</option>
            <option :value="3">简历优化</option>
            <option :value="4">职场成长</option>
            <option :value="5">行业讨论</option>
            <option :value="6">校园生活</option>
          </select>
        </label>
        <label class="field">
          <span>标签</span>
          <input
            v-model="form.tags"
            maxlength="255"
            placeholder="Java,面试,校招（逗号分隔，最多 8 个）"
          >
        </label>
        <label class="field field--wide">
          <span>标题 <b>*</b></span>
          <input
            v-model="form.title"
            required
            minlength="2"
            maxlength="120"
            placeholder="用一句话说明帖子主题"
          >
        </label>
        <label class="field field--wide">
          <span>摘要</span>
          <textarea
            v-model="form.summary"
            maxlength="300"
            rows="3"
            placeholder="简要概括内容，最多 300 字"
          />
        </label>
        <label class="field field--wide">
          <span>正文 <b>*</b></span>
          <textarea
            v-model="form.content"
            required
            maxlength="50000"
            rows="18"
            placeholder="记录真实经历与可复用的方法，支持纯文本和 Markdown 原文。"
          />
          <small>{{ form.content.length }} / 50000</small>
        </label>
      </div>
      <div class="form-actions">
        <button
          class="button button--secondary"
          type="button"
          :disabled="submitting || !form.title.trim() || !form.content.trim()"
          @click="save('DRAFT')"
        >
          保存草稿
        </button>
        <button
          class="button button--primary"
          type="submit"
          :disabled="submitting || !form.title.trim() || !form.content.trim()"
        >
          {{ submitting ? '正在保存…' : '公开发布' }}
        </button>
      </div>
    </form>
  </section>
</template>

<style scoped>
.community-editor {
  width: min(100%, 980px);
  margin: 0 auto;
}
.community-editor__form {
  display: grid;
  gap: 18px;
}
</style>
