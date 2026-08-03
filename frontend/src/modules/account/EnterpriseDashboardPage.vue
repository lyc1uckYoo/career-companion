<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { EnterpriseDashboard } from '../../types/accountAuxiliary'
import { enterpriseDashboard } from './accountAuxiliaryApi'
const data = ref<EnterpriseDashboard | null>(null)
const error = ref('')
async function load(): Promise<void> {
  error.value = ''
  try { data.value = await enterpriseDashboard() } catch (reason) { error.value = getErrorMessage(reason) }
}
onMounted(load)
const percent = (value: number) => `${(value * 100).toFixed(1)}%`
</script>
<template>
  <section class="page-section auxiliary-page">
    <div class="page-heading">
      <p class="eyebrow">
        Enterprise dashboard
      </p><h1>企业概览</h1><p>集中查看本企业职位、候选人和面试数据，及时掌握招聘进展。</p>
    </div>
    <div
      v-if="error"
      class="panel state-panel"
    >
      <strong>概览加载失败</strong><p>{{ error }}</p><button
        class="button button--primary"
        @click="load"
      >
        重试
      </button>
    </div>
    <div
      v-else-if="!data"
      class="panel state-panel"
    >
      <span class="spinner" /><strong>读取企业数据…</strong>
    </div>
    <template v-else>
      <div class="metric-grid metric-grid--four">
        <article class="panel metric-card">
          <span>在招职位</span><strong>{{ data.activeJobs }}</strong>
        </article>
        <article class="panel metric-card">
          <span>全部投递</span><strong>{{ data.totalApplications }}</strong>
        </article>
        <article class="panel metric-card">
          <span>待处理投递</span><strong>{{ data.pendingApplications }}</strong>
        </article>
        <article class="panel metric-card">
          <span>本月面试</span><strong>{{ data.monthlyInterviews }}</strong>
        </article>
      </div>
      <div class="metric-grid metric-grid--four">
        <article class="panel metric-card">
          <span>职位发布率</span><strong>{{ percent(data.publishRate) }}</strong>
        </article>
        <article class="panel metric-card">
          <span>投递处理率</span><strong>{{ percent(data.applicationProcessRate) }}</strong>
        </article>
        <article class="panel metric-card">
          <span>面试完成率</span><strong>{{ percent(data.interviewCompletionRate) }}</strong>
        </article>
        <article class="panel metric-card">
          <span>Offer 转化率</span><strong>{{ percent(data.offerRate) }}</strong>
        </article>
      </div>
    </template>
  </section>
</template>
