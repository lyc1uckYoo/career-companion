<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type { EmploymentType, ResumeDetail, ResumeStatus } from '../../types/resume'
import { getResume } from './resumeApi'

type PageState = 'loading' | 'success' | 'error' | 'forbidden'

const route = useRoute()
const controller = new AbortController()
const pageState = ref<PageState>('loading')
const detail = ref<ResumeDetail | null>(null)
const errorMessage = ref('')
const resumeId = computed(() => {
  const raw = route.params.resumeId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})

const statusLabels: Record<ResumeStatus, string> = {
  DRAFT: '草稿',
  ACTIVE: '已启用',
  ARCHIVED: '已归档',
}

const employmentLabels: Record<EmploymentType, string> = {
  FULL_TIME: '全职',
  INTERNSHIP: '实习',
  PART_TIME: '兼职',
  PROJECT: '项目',
}

async function load(): Promise<void> {
  pageState.value = 'loading'
  errorMessage.value = ''
  if (resumeId.value === null) {
    pageState.value = 'error'
    errorMessage.value = '简历地址无效。'
    return
  }
  try {
    detail.value = await getResume(resumeId.value, controller.signal)
    pageState.value = 'success'
  } catch (error) {
    if (controller.signal.aborted) return
    pageState.value =
      error instanceof ApiError && error.status === 403 ? 'forbidden' : 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

function monthRange(start: string, end: string | null, current: boolean): string {
  return `${start} — ${current ? '至今' : end ?? '未填写'}`
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="resume-preview-title"
  >
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Resume preview
        </p>
        <h1 id="resume-preview-title">
          简历预览
        </h1>
        <p>检查简历的完整内容与排版，确认无误后即可用于职位投递。</p>
      </div>
      <div class="heading-actions">
        <RouterLink
          class="button button--secondary"
          to="/app/resumes"
        >
          返回列表
        </RouterLink>
        <RouterLink
          v-if="detail"
          class="button button--primary"
          :to="`/app/resumes/${detail.id}/edit`"
        >
          编辑
        </RouterLink>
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
      <strong>正在读取简历详情…</strong>
    </div>

    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有简历预览权限</strong>
      <p>{{ errorMessage }}</p>
    </div>

    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>简历预览加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重新加载
      </button>
    </div>

    <article
      v-else-if="detail"
      class="resume-preview"
    >
      <header class="preview-hero">
        <div>
          <div class="badge-row">
            <span :class="['badge', `badge--${detail.status.toLowerCase()}`]">
              {{ statusLabels[detail.status] }}
            </span>
            <span
              v-if="detail.defaultResume"
              class="badge badge--default"
            >默认简历</span>
          </div>
          <h2>{{ detail.name }}</h2>
          <p>{{ detail.targetPosition || detail.title }}</p>
          <div class="contact-line">
            <span>{{ detail.phone }}</span>
            <span>{{ detail.email }}</span>
          </div>
        </div>
        <div class="preview-score">
          <strong>{{ detail.completeness }}</strong>
          <span>完整度</span>
        </div>
      </header>

      <section
        v-if="detail.description"
        class="preview-section"
      >
        <h3>个人摘要</h3>
        <p class="preserve-lines">
          {{ detail.description }}
        </p>
      </section>

      <section class="preview-section">
        <h3>教育经历</h3>
        <p
          v-if="!detail.education.length"
          class="inline-empty"
        >
          尚未填写教育经历。
        </p>
        <article
          v-for="item in detail.education"
          :key="item.id"
          class="timeline-item"
        >
          <div>
            <strong>{{ item.schoolName }}</strong>
            <span>{{ item.majorName }}<template v-if="item.degree"> · {{ item.degree }}</template></span>
          </div>
          <time>{{ monthRange(item.startMonth, item.endMonth, item.current) }}</time>
          <p
            v-if="item.description"
            class="preserve-lines"
          >
            {{ item.description }}
          </p>
        </article>
      </section>

      <section class="preview-section">
        <h3>工作经历</h3>
        <p
          v-if="!detail.experience.length"
          class="inline-empty"
        >
          尚未填写工作经历。
        </p>
        <article
          v-for="item in detail.experience"
          :key="item.id"
          class="timeline-item"
        >
          <div>
            <strong>{{ item.companyName }}</strong>
            <span>{{ item.position }} · {{ employmentLabels[item.employmentType] }}</span>
          </div>
          <time>{{ monthRange(item.startMonth, item.endMonth, item.current) }}</time>
          <p
            v-if="item.description"
            class="preserve-lines"
          >
            {{ item.description }}
          </p>
        </article>
      </section>

      <section class="preview-section">
        <h3>技能</h3>
        <p
          v-if="!detail.skills.length"
          class="inline-empty"
        >
          尚未填写技能。
        </p>
        <ul
          v-else
          class="skill-list"
        >
          <li
            v-for="item in detail.skills"
            :key="item.id"
          >
            {{ item.name }}
          </li>
        </ul>
      </section>

      <footer class="preview-footer">
        <span>模板：{{ detail.templateCode }}</span>
        <span>更新：{{ new Date(detail.updatedAt).toLocaleString('zh-CN') }}</span>
      </footer>
    </article>
  </section>
</template>
