<script setup lang="ts">
import { onMounted, ref } from 'vue'
import BaseSideDrawer from '../../components/BaseSideDrawer.vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type {
  AdminUserItem,
  AdminUserStatistics,
} from '../../types/accountAuxiliary'
import {
  adminUser,
  adminUsers,
  adminUserStatistics,
  updateAdminUserStatus,
} from './accountAuxiliaryApi'

const items = ref<AdminUserItem[]>([])
const statistics = ref<AdminUserStatistics | null>(null)
const selected = ref<AdminUserItem | null>(null)
const keyword = ref('')
const status = ref('')
const loading = ref(true)
const error = ref('')
async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const [page, totals] = await Promise.all([
      adminUsers({
        page: 1,
        size: 50,
        keyword: keyword.value || undefined,
        status: status.value || undefined,
      }),
      adminUserStatistics(),
    ])
    items.value = page.items
    statistics.value = totals
  } catch (reason) { error.value = getErrorMessage(reason) } finally { loading.value = false }
}
async function showDetail(id: number): Promise<void> {
  error.value = ''
  try {
    selected.value = await adminUser(id)
  } catch (reason) {
    error.value = getErrorMessage(reason)
  }
}
async function toggle(item: AdminUserItem): Promise<void> {
  try {
    const next = item.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
    const updated = await updateAdminUserStatus(item.id, next, item.version)
    items.value = items.value.map((candidate) => candidate.id === item.id ? updated : candidate)
  } catch (reason) {
    error.value = getErrorMessage(reason)
    if (reason instanceof ApiError && reason.status === 409) await load()
  }
}
onMounted(load)
</script>
<template>
  <section class="page-section auxiliary-page">
    <div class="page-heading">
      <p class="eyebrow">
        Applicant accounts
      </p><h1>求职者账号</h1><p>查看平台求职者的账号状态，并在需要时启用或禁用账号。</p>
    </div>
    <form
      class="panel auxiliary-filter"
      @submit.prevent="load"
    >
      <label class="field"><span>关键词</span><input
        v-model="keyword"
        maxlength="64"
      ></label><label class="field"><span>状态</span><select v-model="status"><option value="">全部</option><option value="ACTIVE">启用</option><option value="DISABLED">禁用</option></select></label><button class="button button--primary">
        查询
      </button>
    </form>
    <div
      v-if="statistics"
      class="metric-grid metric-grid--four"
    >
      <article class="panel metric-card">
        <span>账号总数</span><strong>{{ statistics.total }}</strong>
      </article>
      <article class="panel metric-card">
        <span>启用</span><strong>{{ statistics.active }}</strong>
      </article>
      <article class="panel metric-card">
        <span>禁用</span><strong>{{ statistics.disabled }}</strong>
      </article>
      <article class="panel metric-card">
        <span>近 7 日新增</span><strong>{{ statistics.newLast7Days }}</strong>
      </article>
    </div>
    <p
      v-if="error"
      class="notice notice--error"
    >
      {{ error }}
    </p>
    <div
      v-if="loading"
      class="panel state-panel"
    >
      <span class="spinner" /><strong>读取账号…</strong>
    </div>
    <div
      v-else
      class="account-table"
    >
      <article
        v-for="item in items"
        :key="item.id"
        class="panel account-row"
      >
        <div><strong>{{ item.displayName }}</strong><small>#{{ item.id }} · {{ item.username }}</small></div><span
          class="status-chip"
          :class="{ 'status-chip--success': item.status === 'ACTIVE' }"
        >{{ item.status === 'ACTIVE' ? '正常使用' : '已禁用' }}</span><div class="account-actions">
          <button
            class="button button--small button--secondary"
            type="button"
            @click="showDetail(item.id)"
          >
            详情
          </button>
          <button
            class="button button--small"
            type="button"
            :class="item.status === 'ACTIVE' ? 'button--danger' : 'button--secondary'"
            @click="toggle(item)"
          >
            {{ item.status === 'ACTIVE' ? '禁用' : '启用' }}
          </button>
        </div>
      </article>
      <div
        v-if="!items.length"
        class="panel state-panel"
      >
        <strong>没有匹配账号</strong>
      </div>
    </div>
    <BaseSideDrawer
      v-if="selected"
      title="求职者账号详情"
      description="查看账号的基本状态与注册时间。"
      @close="selected = null"
    >
      <div class="drawer-profile">
        <span class="drawer-profile__avatar">{{ selected.displayName.slice(0, 1) }}</span>
        <div>
          <h3>{{ selected.displayName }}</h3>
          <p>@{{ selected.username }}</p>
        </div>
      </div>
      <dl class="drawer-facts">
        <div><dt>账号编号</dt><dd>#{{ selected.id }}</dd></div>
        <div><dt>当前状态</dt><dd>{{ selected.status === 'ACTIVE' ? '正常使用' : '已禁用' }}</dd></div>
        <div><dt>注册时间</dt><dd>{{ new Date(selected.createdAt).toLocaleString('zh-CN', { hour12: false }) }}</dd></div>
        <div><dt>最近更新</dt><dd>{{ new Date(selected.updatedAt).toLocaleString('zh-CN', { hour12: false }) }}</dd></div>
      </dl>
      <template #footer>
        <button
          class="button button--secondary"
          type="button"
          @click="selected = null"
        >
          关闭
        </button>
        <button
          class="button"
          type="button"
          :class="selected.status === 'ACTIVE' ? 'button--danger' : 'button--primary'"
          @click="toggle(selected)"
        >
          {{ selected.status === 'ACTIVE' ? '禁用账号' : '启用账号' }}
        </button>
      </template>
    </BaseSideDrawer>
  </section>
</template>
