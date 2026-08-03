<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import type { CompanyDetail, CompanySummary } from '../../types/portal'
import {
  getCompany,
  getCompanyFollowStatus,
  getSimilarCompanies,
  setCompanyFollowed,
} from './portalApi'

const route = useRoute()
const company = ref<CompanyDetail | null>(null)
const similar = ref<CompanySummary[]>([])
const followed = ref(false)
const loading = ref(true)
const saving = ref(false)
const errorMessage = ref('')
let controller: AbortController | null = null
let loadSerial = 0
const isApplicant = computed(
  () => authStore.state.session?.principal.principalType === 'USER',
)

async function load(): Promise<void> {
  controller?.abort()
  const requestController = new AbortController()
  controller = requestController
  const serial = ++loadSerial
  loading.value = true
  company.value = null
  similar.value = []
  followed.value = false
  errorMessage.value = ''
  const id = Number(route.params.companyId)
  if (!Number.isSafeInteger(id) || id <= 0) {
    errorMessage.value = '企业不存在或当前不可查看。'
    loading.value = false
    return
  }
  try {
    const [detail, related, relation] = await Promise.all([
      getCompany(id, requestController.signal),
      getSimilarCompanies(id, requestController.signal),
      isApplicant.value ? getCompanyFollowStatus(id) : Promise.resolve(null),
    ])
    if (serial !== loadSerial) return
    company.value = detail
    similar.value = related
    followed.value = relation?.active ?? false
  } catch (error) {
    if (!requestController.signal.aborted) {
      errorMessage.value =
        error instanceof ApiError && error.status === 404
          ? '企业不存在或当前不可查看。'
          : getErrorMessage(error)
    }
  } finally {
    if (serial === loadSerial) loading.value = false
  }
}

async function toggleFollow(): Promise<void> {
  if (!company.value || saving.value) return
  saving.value = true
  errorMessage.value = ''
  try {
    const result = await setCompanyFollowed(company.value.id, !followed.value)
    followed.value = result.active
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    saving.value = false
  }
}

watch(() => route.params.companyId, load, { immediate: true })
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <section class="page-section">
    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" /><strong>正在读取企业详情…</strong>
    </div>
    <div
      v-else-if="!company"
      class="panel state-panel"
    >
      <strong>{{ errorMessage }}</strong><RouterLink
        class="button button--primary"
        to="/companies"
      >
        返回企业大厅
      </RouterLink>
    </div>
    <template v-else>
      <div class="panel company-hero">
        <div>
          <p class="eyebrow">
            Verified company
          </p>
          <h1>{{ company.name }}</h1>
          <p>{{ company.industry || '行业未填写' }} · {{ company.city || '城市未填写' }}</p>
        </div>
        <button
          v-if="isApplicant"
          class="button button--primary"
          type="button"
          :disabled="saving"
          @click="toggleFollow"
        >
          {{ saving ? '处理中…' : followed ? '取消关注' : '关注企业' }}
        </button>
        <RouterLink
          v-else
          class="button button--secondary"
          :to="{ name: 'login', query: { redirect: route.fullPath } }"
        >
          登录后关注
        </RouterLink>
      </div>
      <div
        v-if="errorMessage"
        class="notice notice--error"
      >
        {{ errorMessage }}
      </div>
      <div class="company-detail-layout">
        <article class="panel">
          <h2>企业介绍</h2>
          <p>{{ company.description || '企业暂未填写介绍。' }}</p>
          <dl class="company-facts">
            <div><dt>地址</dt><dd>{{ company.address || '未填写' }}</dd></div>
            <div><dt>在招职位</dt><dd>{{ company.openJobCount }}</dd></div>
            <div><dt>关注人数</dt><dd>{{ company.followCount }}</dd></div>
          </dl>
          <RouterLink
            class="button button--primary"
            :to="{ name: 'public-jobs', query: { company: company.name } }"
          >
            查看该企业职位
          </RouterLink>
        </article>
        <aside class="panel">
          <h2>相似企业</h2>
          <div
            v-if="similar.length"
            class="similar-list"
          >
            <RouterLink
              v-for="item in similar"
              :key="item.id"
              :to="`/companies/${item.id}`"
            >
              {{ item.name }}<small>{{ item.city || '城市未填写' }}</small>
            </RouterLink>
          </div>
          <p v-else>
            暂无相似企业。
          </p>
        </aside>
      </div>
    </template>
  </section>
</template>
