<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { RecapItem, RecapSummary } from '../../types/accountAuxiliary'
import { applicationStatusLabels } from '../../types/application'
import { recapPage, recapSummary } from './accountAuxiliaryApi'

const items = ref<RecapItem[]>([])
const summary = ref<RecapSummary | null>(null)
const loading = ref(true)
const error = ref('')

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const [page, totals] = await Promise.all([recapPage(), recapSummary()])
    items.value = page.items
    summary.value = totals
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
    <div class="page-heading">
      <p class="eyebrow">
        Application recap
      </p>
      <h1>求职复盘</h1>
      <p>回顾每次投递的结果和个人总结，逐步优化后续求职策略。</p>
    </div>
    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" /><strong>读取复盘记录…</strong>
    </div>
    <div
      v-else-if="error"
      class="panel state-panel"
    >
      <strong>加载失败</strong><p>{{ error }}</p><button
        class="button button--primary"
        @click="load"
      >
        重试
      </button>
    </div>
    <template v-else>
      <div
        v-if="summary"
        class="metric-grid metric-grid--four"
      >
        <article class="panel metric-card">
          <span>已复盘</span><strong>{{ summary.totalCompleted }}</strong>
        </article>
        <article class="panel metric-card">
          <span>曾获 Offer</span><strong>{{ summary.offersReceived }}</strong>
        </article>
        <article class="panel metric-card">
          <span>已入职</span><strong>{{ summary.onboarded }}</strong>
        </article>
        <article class="panel metric-card">
          <span>Offer 率</span><strong>{{ summary.offerRate }}%</strong>
        </article>
      </div>
      <div
        v-if="!items.length"
        class="panel state-panel"
      >
        <strong>还没有复盘记录</strong><p>在投递详情中完成个人复盘后会显示在这里。</p>
      </div>
      <div
        v-else
        class="recap-list"
      >
        <RouterLink
          v-for="item in items"
          :key="item.applicationId"
          class="panel recap-card"
          :to="`/app/applications/${item.applicationId}`"
        >
          <div><strong>{{ item.jobTitle }}</strong><span>{{ item.companyName }}</span></div>
          <div><b>平台：{{ applicationStatusLabels[item.applicationStatus] }}</b><span>复盘：{{ item.outcome }}</span></div>
          <p>{{ item.remark || '没有补充备注' }}</p>
        </RouterLink>
      </div>
    </template>
  </section>
</template>
