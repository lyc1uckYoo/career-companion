<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type {
  ApplicantDashboard,
  ApplicationTrendPoint,
} from '../../types/accountAuxiliary'
import { applicationStatusLabels } from '../../types/application'
import { applicantDashboard, applicationTrend } from './accountAuxiliaryApi'

const data = ref<ApplicantDashboard | null>(null)
const trend = ref<ApplicationTrendPoint[]>([])
const loading = ref(true)
const error = ref('')

function dateTime(value: string): string {
  return new Date(value).toLocaleString('zh-CN', { hour12: false })
}

function localDate(value: Date): string {
  const year = value.getFullYear()
  const month = String(value.getMonth() + 1).padStart(2, '0')
  const day = String(value.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const end = new Date()
    const begin = new Date(end)
    begin.setDate(begin.getDate() - 6)
    const [dashboard, points] = await Promise.all([
      applicantDashboard(),
      applicationTrend(localDate(begin), localDate(end)),
    ])
    data.value = dashboard
    trend.value = points
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-section auxiliary-page">
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Applicant dashboard
        </p>
        <h1>求职总览</h1>
        <p>集中查看简历、投递、面试、提醒和 Offer，掌握最新求职进展。</p>
      </div>
      <RouterLink
        class="button button--primary"
        to="/jobs"
      >
        继续找职位
      </RouterLink>
    </div>

    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取真实投递数据…</strong>
    </div>
    <div
      v-else-if="error"
      class="panel state-panel"
    >
      <strong>求职总览加载失败</strong>
      <p>{{ error }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重试
      </button>
    </div>
    <template v-else-if="data">
      <div class="metric-grid">
        <article class="panel metric-card">
          <span>全部投递</span><strong>{{ data.totalApplications }}</strong>
        </article>
        <article class="panel metric-card">
          <span>本周新增</span><strong>{{ data.thisWeekApplications }}</strong><small>环比 {{ data.weeklyChangePercent }}%</small>
        </article>
        <article class="panel metric-card">
          <span>待参加面试</span><strong>{{ data.scheduledInterviewCount }}</strong>
        </article>
        <article class="panel metric-card">
          <span>当前 Offer</span><strong>{{ data.offerCount }}</strong>
        </article>
        <article class="panel metric-card">
          <span>收藏职位</span><strong>{{ data.favoriteCount }}</strong><small>近 7 日 +{{ data.newFavoriteCount7Days }}</small>
        </article>
      </div>

      <div class="auxiliary-columns">
        <article class="panel auxiliary-panel">
          <div class="panel-heading">
            <h2>最近投递</h2><RouterLink to="/app/applications">
              全部投递
            </RouterLink>
          </div>
          <p
            v-if="!data.recentApplications.length"
            class="muted-text"
          >
            还没有投递记录。
          </p>
          <RouterLink
            v-for="item in data.recentApplications"
            :key="item.applicationId"
            class="auxiliary-row"
            :to="`/app/applications/${item.applicationId}`"
          >
            <span><strong>{{ item.jobTitle }}</strong><small>{{ item.companyName }}</small></span>
            <span><b>{{ applicationStatusLabels[item.status] }}</b><small>{{ dateTime(item.updatedAt) }}</small></span>
          </RouterLink>
        </article>

        <article class="panel auxiliary-panel">
          <div class="panel-heading">
            <h2>个人提醒</h2><span>只对你可见</span>
          </div>
          <p
            v-if="!data.reminders.length"
            class="muted-text"
          >
            暂无待办提醒。
          </p>
          <RouterLink
            v-for="item in data.reminders"
            :key="item.applicationId"
            class="auxiliary-row"
            :to="`/app/applications/${item.applicationId}`"
          >
            <span><strong>{{ item.jobTitle }}</strong><small>{{ item.companyName }}</small></span>
            <time>{{ dateTime(item.reminderAt) }}</time>
          </RouterLink>
        </article>
      </div>

      <article class="panel auxiliary-panel">
        <div class="panel-heading">
          <h2>近 7 日投递趋势</h2><span>缺失日期按 0 补齐</span>
        </div>
        <div class="trend-list">
          <div
            v-for="point in trend"
            :key="point.date"
            class="auxiliary-row"
          >
            <time>{{ point.date }}</time>
            <strong>{{ point.count }} 次投递</strong>
          </div>
        </div>
      </article>

      <article
        v-if="data.nextInterview"
        class="panel auxiliary-panel"
      >
        <div class="panel-heading">
          <h2>下一场面试</h2><RouterLink :to="`/app/interviews/${data.nextInterview.interviewId}`">
            查看安排
          </RouterLink>
        </div>
        <div class="next-interview">
          <strong>{{ data.nextInterview.jobTitle }} · {{ data.nextInterview.companyName }}</strong>
          <span>{{ dateTime(data.nextInterview.scheduledStartAt) }} · {{ data.nextInterview.method === 'ONLINE' ? '线上' : '线下' }}</span>
        </div>
      </article>
    </template>
  </section>
</template>
