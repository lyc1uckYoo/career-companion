<script setup lang="ts">
import { useRoute } from 'vue-router'
import {
  educationLevelLabels,
  employmentTypeLabels,
  experienceLevelLabels,
  type PublicJobSummary,
} from '../../types/job'

const props = defineProps<{
  job: PublicJobSummary
}>()

const route = useRoute()

function formatSalary(): string {
  if (props.job.salaryMin !== null && props.job.salaryMax !== null) {
    return `${props.job.salaryMin}-${props.job.salaryMax} 元/月`
  }
  return props.job.salaryDescription || '薪资面议'
}

function formatDate(value: string): string {
  return new Date(value).toLocaleDateString('zh-CN')
}
</script>

<template>
  <article class="panel public-job-card">
    <div class="job-title-line">
      <h2>
        <RouterLink
          :to="{
            name: 'public-job-detail',
            params: { jobId: job.jobId },
            query: route.query,
          }"
        >
          {{ job.title }}
        </RouterLink>
      </h2>
      <span
        v-if="job.urgent"
        class="status-chip status-chip--warning"
      >
        急招
      </span>
      <strong class="public-job-card__salary">{{ formatSalary() }}</strong>
    </div>

    <p class="public-job-card__company">
      {{ job.companyName }}
    </p>
    <div class="job-detail-summary">
      <span>{{ job.city }}</span>
      <span>{{ employmentTypeLabels[job.employmentType] }}</span>
      <span>{{ experienceLevelLabels[job.experienceLevel] }}</span>
      <span>{{ educationLevelLabels[job.educationLevel] }}</span>
    </div>
    <div
      v-if="job.tags.length"
      class="job-tags"
    >
      <span
        v-for="tag in job.tags"
        :key="tag"
        class="job-tag"
      >
        {{ tag }}
      </span>
    </div>
    <p class="public-job-card__excerpt">
      {{ job.descriptionExcerpt }}
    </p>
    <div class="public-job-card__footer">
      <span>发布于 {{ formatDate(job.publishedAt) }}</span>
      <RouterLink
        class="button button--primary button--small"
        :to="{
          name: 'public-job-detail',
          params: { jobId: job.jobId },
          query: route.query,
        }"
      >
        查看详情
      </RouterLink>
    </div>
  </article>
</template>
