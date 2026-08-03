<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { CompanySummary } from '../../types/portal'
import { listCompanies } from './portalApi'

const keywords = ref('')
const city = ref('')
const items = ref<CompanySummary[]>([])
const total = ref(0)
const loading = ref(true)
const errorMessage = ref('')
const controller = new AbortController()
const empty = computed(() => !loading.value && !errorMessage.value && !items.value.length)

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = ''
  try {
    const page = await listCompanies(
      {
        page: 1,
        size: 30,
        keywords: keywords.value.trim() || undefined,
        city: city.value.trim() || undefined,
      },
      controller.signal,
    )
    items.value = page.items
    total.value = page.total
  } catch (error) {
    if (!controller.signal.aborted) errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section class="page-section">
    <div class="page-heading page-heading--actions">
      <div>
        <p class="eyebrow">
          Companies
        </p><h1>企业大厅</h1><p>仅展示审核通过且账号有效的企业。</p>
      </div>
      <span class="review-total">共 {{ total }} 家</span>
    </div>
    <form
      class="panel company-filter"
      @submit.prevent="load"
    >
      <label class="field"><span>企业或行业</span><input
        v-model="keywords"
        maxlength="100"
      ></label>
      <label class="field"><span>城市</span><input
        v-model="city"
        maxlength="50"
      ></label>
      <button
        class="button button--primary"
        type="submit"
      >
        搜索企业
      </button>
    </form>
    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" /><strong>正在读取企业…</strong>
    </div>
    <div
      v-else-if="errorMessage"
      class="panel state-panel"
    >
      <strong>企业加载失败</strong><p>{{ errorMessage }}</p>
    </div>
    <div
      v-else-if="empty"
      class="panel empty-panel"
    >
      <h2>没有符合条件的企业</h2>
    </div>
    <div
      v-else
      class="company-grid"
    >
      <RouterLink
        v-for="company in items"
        :key="company.id"
        class="panel company-card"
        :to="`/companies/${company.id}`"
      >
        <div class="company-card__header">
          <img
            v-if="company.logoUrl"
            :src="company.logoUrl"
            :alt="`${company.name} Logo`"
            class="company-card__logo"
          >
          <span
            v-else
            class="company-card__logo company-card__logo--fallback"
            aria-hidden="true"
          >
            {{ company.name.slice(0, 1) }}
          </span>
          <div class="company-card__title">
            <h2>{{ company.name }}</h2>
            <p>{{ company.industry || '行业未填写' }}</p>
          </div>
        </div>
        <div class="company-card__facts">
          <span>📍 {{ company.city || '城市未填写' }}</span>
          <span>💼 {{ company.openJobCount }} 个在招职位</span>
          <span>☆ {{ company.followCount }} 人关注</span>
        </div>
        <p class="company-card__description">
          {{ company.description || '企业暂未填写介绍。' }}
        </p>
        <span class="company-card__link">查看企业详情 <b aria-hidden="true">→</b></span>
      </RouterLink>
    </div>
  </section>
</template>
