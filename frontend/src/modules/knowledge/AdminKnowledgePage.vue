<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type {
  KnowledgeBase,
  KnowledgeBaseDetail,
  KnowledgeBaseVisibility,
  KnowledgeQueryResponse,
  KnowledgeTask,
} from '../../types/knowledge'
import {
  createKnowledgeBase,
  deleteKnowledgeDocument,
  getKnowledgeBase,
  getKnowledgeTask,
  listKnowledgeBases,
  queryKnowledge,
  reindexKnowledgeDocument,
  uploadKnowledgeDocument,
} from './knowledgeApi'

const bases = ref<KnowledgeBase[]>([])
const selectedId = ref<number | null>(null)
const detail = ref<KnowledgeBaseDetail | null>(null)
const queryResult = ref<KnowledgeQueryResponse | null>(null)
const tasks = ref<Record<string, KnowledgeTask>>({})
const loading = ref(false)
const error = ref('')
const message = ref('')
const fileInput = ref<HTMLInputElement | null>(null)
const timers = new Set<number>()
const createForm = reactive({
  name: '',
  description: '',
  visibility: 'AUTHENTICATED' as KnowledgeBaseVisibility,
})
const uploadForm = reactive({ sourceUrl: '' })
const queryForm = reactive({ query: '', topK: 6 })

const selected = computed(() =>
  bases.value.find((item) => item.id === selectedId.value) ?? null,
)
const selectedQueryableByAdmin = computed(() =>
  selected.value?.visibility === 'AUTHENTICATED'
    || selected.value?.visibility === 'ADMIN',
)

const visibilityLabels: Record<KnowledgeBaseVisibility, string> = {
  AUTHENTICATED: '全部已登录用户',
  APPLICANT: '仅求职者',
  ENTERPRISE: '仅企业用户',
  ADMIN: '仅管理员',
  RESTRICTED: '指定 ACL',
}

async function loadBases(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    bases.value = await listKnowledgeBases()
    if (!selectedId.value && bases.value.length) {
      selectedId.value = bases.value[0].id
    }
    if (selectedId.value) await selectBase(selectedId.value)
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

async function selectBase(baseId: number): Promise<void> {
  selectedId.value = baseId
  error.value = ''
  try {
    detail.value = await getKnowledgeBase(baseId)
  } catch (reason) {
    error.value = getErrorMessage(reason)
  }
}

async function createBase(): Promise<void> {
  if (!createForm.name.trim()) return
  loading.value = true
  error.value = ''
  try {
    const created = await createKnowledgeBase({
      name: createForm.name.trim(),
      description: createForm.description.trim() || null,
      visibility: createForm.visibility,
    })
    createForm.name = ''
    createForm.description = ''
    message.value = `已创建知识库“${created.name}”。`
    await loadBases()
    await selectBase(created.id)
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

async function upload(): Promise<void> {
  const file = fileInput.value?.files?.[0]
  if (!selectedId.value || !file) {
    error.value = '请选择知识库和待上传文档。'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const task = await uploadKnowledgeDocument(
      selectedId.value,
      file,
      uploadForm.sourceUrl,
    )
    tasks.value = { ...tasks.value, [task.id]: task }
    message.value = '文档已进入后台解析与向量化队列。'
    pollTask(task.id)
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

function pollTask(taskId: string): void {
  const timer = window.setTimeout(async () => {
    timers.delete(timer)
    try {
      const task = await getKnowledgeTask(taskId)
      tasks.value = { ...tasks.value, [task.id]: task }
      if (task.status === 'RUNNING') {
        pollTask(task.id)
      } else if (selectedId.value) {
        await selectBase(selectedId.value)
      }
    } catch (reason) {
      error.value = getErrorMessage(reason)
    }
  }, 900)
  timers.add(timer)
}

async function reindex(documentId: number): Promise<void> {
  if (!selectedId.value) return
  try {
    const task = await reindexKnowledgeDocument(
      selectedId.value,
      documentId,
    )
    tasks.value = { ...tasks.value, [task.id]: task }
    message.value = '重新索引任务已创建。'
    pollTask(task.id)
  } catch (reason) {
    error.value = getErrorMessage(reason)
  }
}

async function remove(documentId: number): Promise<void> {
  if (!selectedId.value) return
  try {
    await deleteKnowledgeDocument(selectedId.value, documentId)
    message.value = '文档及其当前索引已删除。'
    await selectBase(selectedId.value)
  } catch (reason) {
    error.value = getErrorMessage(reason)
  }
}

async function runQuery(): Promise<void> {
  if (!queryForm.query.trim()) return
  if (!selectedQueryableByAdmin.value) {
    error.value = '当前知识库可由管理员维护，但必须使用对应角色或 ACL 账号验证检索。'
    return
  }
  loading.value = true
  error.value = ''
  queryResult.value = null
  try {
    queryResult.value = await queryKnowledge({
      query: queryForm.query.trim(),
      knowledgeBaseIds: selectedId.value ? [selectedId.value] : undefined,
      topK: queryForm.topK,
    })
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

onMounted(loadBases)
onBeforeUnmount(() => timers.forEach((timer) => window.clearTimeout(timer)))
</script>

<template>
  <section class="page-section knowledge-page">
    <div class="page-heading">
      <p class="eyebrow">
        Knowledge operations
      </p>
      <h1>知识库与检索验证</h1>
      <p>查看真实文档、后台入库任务、Milvus 检索结果和可追溯引用。</p>
    </div>

    <p
      v-if="error"
      class="notice notice--error"
    >
      {{ error }}
    </p>
    <p
      v-if="message"
      class="notice notice--success"
    >
      {{ message }}
    </p>

    <div class="knowledge-layout">
      <section class="panel knowledge-catalog">
        <div class="panel-heading">
          <h2>知识库</h2><span>{{ bases.length }} 个</span>
        </div>
        <button
          v-for="base in bases"
          :key="base.id"
          type="button"
          class="knowledge-base-row"
          :class="{ 'knowledge-base-row--active': base.id === selectedId }"
          @click="selectBase(base.id)"
        >
          <strong>{{ base.name }}</strong>
          <small>{{ visibilityLabels[base.visibility] }}</small>
        </button>
        <form
          class="create-base"
          @submit.prevent="createBase"
        >
          <h3>创建知识库</h3>
          <label class="field"><span>名称</span><input
            v-model="createForm.name"
            maxlength="120"
            required
          ></label>
          <label class="field"><span>说明</span><textarea
            v-model="createForm.description"
            rows="3"
            maxlength="500"
          /></label>
          <label class="field"><span>可见范围</span><select v-model="createForm.visibility">
            <option
              v-for="(label, value) in visibilityLabels"
              :key="value"
              :value="value"
            >{{ label }}</option>
          </select></label>
          <button
            class="button button--secondary"
            type="submit"
          >
            创建
          </button>
        </form>
      </section>

      <div class="knowledge-main">
        <section class="panel knowledge-documents">
          <div class="panel-heading">
            <h2>{{ selected?.name ?? '文档管理' }}</h2>
            <span>{{ detail?.documents.length ?? 0 }} 份文档</span>
          </div>
          <form
            class="upload-form"
            @submit.prevent="upload"
          >
            <label class="field"><span>文档文件</span><input
              ref="fileInput"
              type="file"
              accept=".pdf,.doc,.docx,.md,.markdown,.txt"
              required
            ></label>
            <label class="field"><span>原文链接</span><input
              v-model="uploadForm.sourceUrl"
              type="url"
              placeholder="https://career.test/help/..."
            ></label>
            <button
              class="button button--primary"
              type="submit"
              :disabled="loading"
            >
              上传并向量化
            </button>
          </form>

          <div
            v-if="detail?.documents.length"
            class="document-list"
          >
            <article
              v-for="document in detail.documents"
              :key="document.id"
              class="document-card"
            >
              <div>
                <strong>{{ document.name }}</strong>
                <p>{{ document.sourceUrl || '未提供原文链接' }}</p>
                <small>文档 #{{ document.id }} · 当前版本 {{ document.currentVersionId ?? '—' }}</small>
              </div>
              <div class="document-actions">
                <span
                  class="status-chip"
                  :data-status="document.status"
                >
                  {{ document.status }}
                </span>
                <button
                  type="button"
                  class="button button--ghost button--small"
                  @click="reindex(document.id)"
                >
                  重建索引
                </button>
                <button
                  type="button"
                  class="button button--ghost button--small"
                  @click="remove(document.id)"
                >
                  删除
                </button>
              </div>
            </article>
          </div>
          <p
            v-else
            class="empty-state"
          >
            当前知识库还没有文档。
          </p>

          <div
            v-if="Object.keys(tasks).length"
            class="task-list"
          >
            <h3>最近入库任务</h3>
            <article
              v-for="task in tasks"
              :key="task.id"
              class="task-row"
            >
              <span><strong>{{ task.operationType }}</strong><small>{{ task.id }}</small></span>
              <span :data-status="task.status">{{ task.status }}</span>
              <p v-if="task.errorMessage">
                {{ task.errorCode }} · {{ task.errorMessage }}
              </p>
            </article>
          </div>
        </section>

        <section class="panel query-lab">
          <div class="panel-heading">
            <h2>混合检索实验台</h2><span>Exact + Keyword + Vector</span>
          </div>
          <p
            v-if="selected && !selectedQueryableByAdmin"
            class="scope-note"
          >
            管理员可以维护此知识库，但不能绕过“{{ visibilityLabels[selected.visibility] }}”范围执行检索。请使用对应角色或 ACL 账号验证。
          </p>
          <form
            data-testid="knowledge-query"
            @submit.prevent="runQuery"
          >
            <label class="field"><span>测试问题</span><textarea
              v-model="queryForm.query"
              name="knowledgeQuery"
              rows="4"
              maxlength="1000"
              placeholder="例如：企业发布职位时必须遵守哪些规则？"
              required
            /></label>
            <label class="field compact-field"><span>引用数量</span><input
              v-model.number="queryForm.topK"
              type="number"
              min="1"
              max="12"
            ></label>
            <button
              class="button button--primary"
              type="submit"
              :disabled="loading || !selectedQueryableByAdmin"
            >
              执行真实检索
            </button>
          </form>

          <div
            v-if="queryResult"
            class="query-result"
          >
            <section class="query-plan">
              <h3>查询理解</h3>
              <p><b>Standalone Query：</b>{{ queryResult.queryPlan.standaloneQuery }}</p>
              <p><b>关键词：</b>{{ queryResult.queryPlan.keywords.join('、') }}</p>
              <p><b>子问题：</b>{{ queryResult.queryPlan.subQuestions.join('；') }}</p>
            </section>
            <section>
              <h3>三路召回</h3>
              <div class="channel-grid">
                <article
                  v-for="channel in queryResult.channels"
                  :key="channel.channel"
                >
                  <strong>{{ channel.channel }}</strong>
                  <span>{{ channel.status }}</span>
                  <small>{{ channel.hitCount }} 条 · {{ channel.elapsedMs }} ms</small>
                </article>
              </div>
            </section>
            <section class="answer-card">
              <h3>最终回答</h3>
              <p>{{ queryResult.answer }}</p>
            </section>
            <section>
              <h3>引用证据</h3>
              <article
                v-for="citation in queryResult.citations"
                :key="citation.chunkId"
                class="citation-card"
              >
                <strong>[{{ citation.citationNumber }}] {{ citation.documentName }}</strong>
                <p>{{ citation.snippet }}</p>
                <a
                  v-if="citation.sourceUrl"
                  :href="citation.sourceUrl"
                  target="_blank"
                  rel="noreferrer"
                >查看原文</a>
                <small>{{ citation.knowledgeBaseName }} · Chunk {{ citation.chunkIndex }} · {{ citation.score.toFixed(4) }}</small>
              </article>
            </section>
          </div>
        </section>
      </div>
    </div>
  </section>
</template>

<style scoped>
.knowledge-page, .knowledge-main, .knowledge-catalog, .knowledge-documents, .query-lab, .query-result { display: grid; gap: 20px; }
.knowledge-layout { display: grid; grid-template-columns: minmax(250px, .65fr) minmax(0, 1.8fr); gap: 20px; align-items: start; }
.knowledge-catalog, .knowledge-documents, .query-lab { padding: 22px; }
.knowledge-base-row { display: grid; gap: 5px; width: 100%; padding: 14px; border: 1px solid #dbe3ee; border-radius: 12px; background: #fff; color: #17223b; text-align: left; cursor: pointer; }
.knowledge-base-row small { color: #64748b; }
.knowledge-base-row--active { border-color: #5567df; background: #f4f6ff; }
.create-base, .upload-form, .query-lab form { display: grid; gap: 14px; }
.create-base { padding-top: 18px; border-top: 1px solid #e8edf4; }
.document-list, .task-list { display: grid; gap: 12px; }
.document-card { display: flex; justify-content: space-between; gap: 18px; padding: 16px; border: 1px solid #e0e7f0; border-radius: 14px; }
.document-card p, .document-card small { color: #64748b; overflow-wrap: anywhere; }
.document-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; justify-content: flex-end; }
.status-chip, .task-row > span:last-of-type { padding: 5px 9px; border-radius: 999px; background: #eef2ff; color: #4653b8; font-size: 12px; font-weight: 800; }
.task-row { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 6px 14px; padding: 13px; border-radius: 12px; background: #f7f9fc; }
.task-row span:first-child { display: grid; gap: 3px; }
.task-row small { color: #7b8799; overflow-wrap: anywhere; }
.task-row p { grid-column: 1 / -1; margin: 0; color: #b42318; }
.compact-field { max-width: 150px; }
.scope-note { margin: 0; padding: 12px 14px; border-radius: 12px; background: #fff8e8; color: #7a5411; line-height: 1.65; }
.query-plan, .answer-card, .citation-card { padding: 16px; border-radius: 14px; background: #f7f9fc; }
.channel-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; }
.channel-grid article { display: grid; gap: 5px; padding: 14px; border: 1px solid #e0e7f0; border-radius: 12px; }
.channel-grid span, .channel-grid small, .citation-card small { color: #64748b; }
.answer-card p, .citation-card p { white-space: pre-wrap; overflow-wrap: anywhere; line-height: 1.75; }
.citation-card { display: grid; gap: 10px; margin-top: 10px; }
.citation-card a { color: #4f5ed7; font-weight: 700; }
@media (max-width: 980px) {
  .knowledge-layout { grid-template-columns: 1fr; }
}
@media (max-width: 680px) {
  .document-card { display: grid; }
  .document-actions { justify-content: flex-start; }
  .channel-grid { grid-template-columns: 1fr; }
}
</style>
