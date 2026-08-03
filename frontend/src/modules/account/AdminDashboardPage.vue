<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { AdminDashboard } from '../../types/accountAuxiliary'
import { adminDashboard } from './accountAuxiliaryApi'

const range = ref('7_DAYS')
const data = ref<AdminDashboard | null>(null)
const error = ref('')
const loading = ref(true)
async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try { data.value = await adminDashboard(range.value) } catch (reason) { error.value = getErrorMessage(reason) } finally { loading.value = false }
}
onMounted(load)
</script>
<template>
  <section class="page-section auxiliary-page">
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Operations dashboard
        </p><h1>运营总览</h1><p>只汇总账号、简历、职位和企业数量，不读取简历正文。</p>
      </div>
      <label class="field compact-field"><span>趋势范围</span><select
        v-model="range"
        @change="load"
      ><option value="7_DAYS">近 7 天</option><option value="30_DAYS">近 30 天</option><option value="3_MONTHS">近 3 个月</option></select></label>
    </div>
    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" /><strong>正在汇总…</strong>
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
    <template v-else-if="data">
      <div class="metric-grid metric-grid--four">
        <article class="panel metric-card">
          <span>求职者</span><strong>{{ data.totalUsers }}</strong>
        </article>
        <article class="panel metric-card">
          <span>简历</span><strong>{{ data.totalResumes }}</strong>
        </article>
        <article class="panel metric-card">
          <span>职位</span><strong>{{ data.totalJobs }}</strong>
        </article>
        <article class="panel metric-card">
          <span>企业</span><strong>{{ data.totalEnterprises }}</strong>
        </article>
      </div>
      <article class="panel auxiliary-panel">
        <div class="panel-heading">
          <h2>新增趋势</h2><span>{{ data.trend.granularity === 'DAY' ? '按日' : '按月' }}</span>
        </div>
        <div class="trend-table">
          <div class="trend-row trend-row--head">
            <b>周期</b><b>求职者</b><b>职位</b><b>企业</b>
          </div>
          <div
            v-for="point in data.trend.points"
            :key="point.period"
            class="trend-row"
          >
            <span>{{ point.period }}</span><span>{{ point.newUsers }}</span><span>{{ point.newJobs }}</span><span>{{ point.newEnterprises }}</span>
          </div>
        </div>
      </article>
    </template>
  </section>
</template>
