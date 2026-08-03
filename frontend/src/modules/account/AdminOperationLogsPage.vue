<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { OperationLogItem } from '../../types/accountAuxiliary'
import { operationLogs } from './accountAuxiliaryApi'
const items = ref<OperationLogItem[]>([])
const error = ref('')
const filters = reactive({ actorType: '', module: '', result: '', begin: '', end: '' })
const actorLabels: Record<string, string> = {
  SYSTEM: '系统',
  USER: '求职者',
  ENTERPRISE: '企业',
  ADMIN: '管理员',
}
const moduleLabels: Record<string, string> = {
  AUTH: '登录与安全',
  APPLICATION_WORKSPACE: '投递管理',
  ADMIN_USER: '求职者账号',
  ADMIN_ACCOUNT: '管理员账号',
}
const resultLabels: Record<string, string> = {
  SUCCESS: '成功',
  FAILURE: '失败',
}
async function load(): Promise<void> {
  error.value = ''
  try {
    items.value = (await operationLogs({
      page: 1, size: 50,
      actorType: filters.actorType || undefined,
      module: filters.module || undefined,
      result: filters.result || undefined,
      begin: filters.begin || undefined,
      end: filters.end || undefined,
    })).items
  } catch (reason) { error.value = getErrorMessage(reason) }
}
onMounted(load)
</script>
<template>
  <section class="page-section auxiliary-page">
    <div class="page-heading">
      <p class="eyebrow">
        Operation logs
      </p><h1>操作记录</h1><p>查看后台重要操作、处理结果和耗时；密码、验证码及正文等敏感内容不会记录。</p>
    </div>
    <form
      class="panel auxiliary-filter auxiliary-filter--logs"
      @submit.prevent="load"
    >
      <label class="field"><span>操作人</span><select v-model="filters.actorType"><option value="">全部</option><option value="SYSTEM">系统</option><option value="USER">求职者</option><option value="ADMIN">管理员</option></select></label><label class="field"><span>功能</span><select v-model="filters.module"><option value="">全部</option><option value="AUTH">登录与安全</option><option value="APPLICATION_WORKSPACE">投递管理</option><option value="ADMIN_USER">求职者账号</option><option value="ADMIN_ACCOUNT">管理员账号</option></select></label><label class="field"><span>结果</span><select v-model="filters.result"><option value="">全部</option><option value="SUCCESS">成功</option><option value="FAILURE">失败</option></select></label><label class="field"><span>开始日期</span><input
        v-model="filters.begin"
        type="date"
      ></label><label class="field"><span>结束日期</span><input
        v-model="filters.end"
        type="date"
      ></label><button class="button button--primary">
        查询
      </button>
    </form>
    <p
      v-if="error"
      class="notice notice--error"
    >
      {{ error }}
    </p>
    <div class="log-table">
      <article
        v-for="item in items"
        :key="item.id"
        class="panel log-row"
      >
        <div><strong>{{ item.action }}</strong><small>{{ moduleLabels[item.module] || '其他功能' }} · #{{ item.id }}</small></div><span>{{ actorLabels[item.actorType] || '其他账号' }} {{ item.actorId ? `#${item.actorId}` : '' }}</span><span>{{ item.targetId ? `相关记录 #${item.targetId}` : '无关联记录' }}</span><span :class="item.result === 'SUCCESS' ? 'text-success' : 'text-danger'">{{ resultLabels[item.result] || item.result }}<small>{{ item.result === 'SUCCESS' ? `${item.durationMs} ms` : '处理失败' }}</small></span><code>操作编号 #{{ item.id }}</code>
      </article>
      <div
        v-if="!items.length"
        class="panel state-panel"
      >
        <strong>没有匹配日志</strong>
      </div>
    </div>
  </section>
</template>
