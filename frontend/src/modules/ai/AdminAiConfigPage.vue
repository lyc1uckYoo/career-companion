<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { AiModelConfig, AiProvider } from '../../types/ai'
import {
  getAiConfiguration,
  saveAiConfiguration,
  testAiConfiguration,
} from './aiApi'

const models = ref<AiModelConfig[]>([])
const loading = ref(false)
const error = ref('')
const message = ref('')
const testResult = ref('')
const testDuration = ref<number | null>(null)
const form = reactive({
  provider: 'volcengine' as AiProvider,
  modelName: 'doubao-seed-2.1-turbo',
  baseUrl: 'https://ark.cn-beijing.volces.com/api/coding/v3',
  apiKey: '',
  enabled: false,
  testMessage: '你好，请用一句话确认连接正常。',
})

function edit(model: AiModelConfig): void {
  Object.assign(form, {
    provider: model.provider,
    modelName: model.modelName,
    baseUrl: model.baseUrl,
    apiKey: '',
    enabled: model.enabled,
  })
  message.value = ''
  testResult.value = ''
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const configuration = await getAiConfiguration()
    models.value = configuration.models
    const selected = models.value.find((item) => item.current) ?? models.value[0]
    if (selected) edit(selected)
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

async function save(): Promise<void> {
  loading.value = true
  error.value = ''
  message.value = ''
  try {
    await saveAiConfiguration({
      provider: form.provider,
      modelName: form.modelName.trim(),
      baseUrl: form.baseUrl.trim(),
      apiKey: form.apiKey.trim() || null,
      enabled: form.enabled,
    })
    form.apiKey = ''
    message.value = 'AI 配置保存成功。'
    await load()
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

async function testConnection(): Promise<void> {
  loading.value = true
  error.value = ''
  testResult.value = ''
  try {
    const result = await testAiConfiguration(
      form.provider,
      form.modelName.trim(),
      form.testMessage.trim(),
    )
    testResult.value = result.result
    testDuration.value = result.responseTimeMs
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-section admin-ai-page">
    <div class="page-heading">
      <p class="eyebrow">
        AI configuration
      </p>
      <h1>AI 配置中心</h1>
      <p>管理来源职业 AI 使用的模型。API Key 只允许写入，读取时仅显示是否已配置。</p>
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

    <div class="ai-admin-grid">
      <section class="panel ai-model-list">
        <div class="panel-heading">
          <h2>模型列表</h2><span>{{ models.length }} 项</span>
        </div>
        <button
          v-for="model in models"
          :key="model.id"
          class="ai-model-row"
          type="button"
          @click="edit(model)"
        >
          <span><strong>{{ model.modelName }}</strong><small>{{ model.provider }}</small></span>
          <span>
            <b v-if="model.current">当前</b>
            {{ model.apiKeyConfigured ? '已配置 Key' : '未配置 Key' }}
          </span>
        </button>
      </section>

      <form
        class="panel form-panel"
        @submit.prevent="save"
      >
        <div class="panel-heading">
          <h2>编辑配置</h2><span>启用后自动设为当前模型</span>
        </div>
        <div class="form-grid">
          <label class="field"><span>提供商</span><select v-model="form.provider">
            <option value="volcengine">火山方舟</option>
            <option value="bailian">阿里百炼</option>
          </select></label>
          <label class="field"><span>模型名称</span><input
            v-model="form.modelName"
            maxlength="100"
            required
          ></label>
          <label class="field field--wide"><span>接口地址</span><input
            v-model="form.baseUrl"
            maxlength="500"
            required
          ></label>
          <label class="field field--wide"><span>API Key（留空则保留原值）</span><input
            v-model="form.apiKey"
            type="password"
            maxlength="500"
            autocomplete="new-password"
          ></label>
          <label class="toggle-field"><input
            v-model="form.enabled"
            type="checkbox"
          ><span>启用并设为当前模型</span></label>
        </div>
        <button
          class="button button--primary"
          type="submit"
          :disabled="loading"
        >
          保存配置
        </button>
      </form>
    </div>

    <form
      class="panel form-panel"
      @submit.prevent="testConnection"
    >
      <div class="panel-heading">
        <h2>连接测试</h2><span>使用当前已保存的访问凭证</span>
      </div>
      <label class="field"><span>测试消息</span><textarea
        v-model="form.testMessage"
        rows="3"
        maxlength="1000"
      /></label>
      <button
        class="button button--secondary"
        type="submit"
        :disabled="loading"
      >
        测试当前表单模型
      </button>
      <div
        v-if="testResult"
        class="ai-test-result"
      >
        <strong>响应（{{ testDuration }} ms）</strong>
        <pre>{{ testResult }}</pre>
      </div>
    </form>
  </section>
</template>

<style scoped>
.admin-ai-page { display: grid; gap: 22px; }
.ai-admin-grid { display: grid; grid-template-columns: minmax(280px, .8fr) minmax(420px, 1.4fr); gap: 20px; align-items: start; }
.ai-model-list { display: grid; gap: 10px; padding: 22px; }
.ai-model-row { display: flex; justify-content: space-between; gap: 14px; padding: 14px; border: 1px solid #dbe3ee; border-radius: 12px; text-align: left; background: #fff; cursor: pointer; }
.ai-model-row > span { display: grid; gap: 4px; color: #64748b; font-size: 12px; }
.ai-model-row strong { color: #17223b; font-size: 15px; }
.ai-model-row b { color: #176b51; }
.field--wide { grid-column: 1 / -1; }
.toggle-field { display: flex; align-items: center; gap: 9px; color: #334155; font-weight: 700; }
.ai-test-result { margin-top: 16px; padding: 16px; border-radius: 12px; background: #f6f8fc; }
.ai-test-result pre { white-space: pre-wrap; overflow-wrap: anywhere; font: inherit; line-height: 1.7; }
@media (max-width: 900px) { .ai-admin-grid { grid-template-columns: 1fr; } }
</style>
