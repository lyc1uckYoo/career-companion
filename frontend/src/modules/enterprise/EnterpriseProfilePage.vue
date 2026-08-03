<script setup lang="ts">
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  reactive,
  ref,
  watch,
} from 'vue'
import ImageUploadField from '../../components/ImageUploadField.vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import type {
  CompanyReviewStatus,
  EnterpriseProfile,
  EnterpriseProfileUpdateRequest,
} from '../../types/enterprise'
import {
  getEnterpriseProfile,
  submitEnterpriseProfileReview,
  updateEnterpriseProfile,
} from './enterpriseApi'

type PageState = 'loading' | 'success' | 'error' | 'forbidden'

interface EnterpriseProfileForm {
  name: string
  logoUrl: string
  industry: string
  city: string
  address: string
  websiteUrl: string
  recruitmentUrl: string
  scaleCode: string
  description: string
  version: number
}

const statusLabels: Record<CompanyReviewStatus, string> = {
  DRAFT: '资料草稿',
  PENDING_REVIEW: '审核中',
  APPROVED: '已通过',
  REJECTED: '已拒绝',
}

const pageState = ref<PageState>('loading')
const profile = ref<EnterpriseProfile | null>(null)
const errorMessage = ref('')
const successMessage = ref('')
const fieldError = ref('')
const versionConflict = ref(false)
const submitting = ref(false)
const saveConfirmOpen = ref(false)
const confirmSaveButton = ref<HTMLButtonElement | null>(null)
const controller = new AbortController()

const form = reactive<EnterpriseProfileForm>({
  name: '',
  logoUrl: '',
  industry: '',
  city: '',
  address: '',
  websiteUrl: '',
  recruitmentUrl: '',
  scaleCode: '',
  description: '',
  version: 0,
})

const isPendingReview = computed(
  () => profile.value?.reviewStatus === 'PENDING_REVIEW',
)
const formComplete = computed(
  () =>
    form.name.trim().length >= 2 &&
    Boolean(form.industry.trim()) &&
    Boolean(form.city.trim()) &&
    Boolean(form.scaleCode),
)
const canSubmitReview = computed(
  () =>
    (profile.value?.reviewStatus === 'DRAFT' ||
      profile.value?.reviewStatus === 'REJECTED') &&
    formComplete.value &&
    !submitting.value,
)
const isDirty = computed(() => {
  const current = profile.value
  if (!current) return false
  const payload = buildPayload()
  return (
    payload.name !== current.name ||
    payload.logoUrl !== current.logoUrl ||
    payload.industry !== current.industry ||
    payload.city !== current.city ||
    payload.address !== current.address ||
    payload.websiteUrl !== current.websiteUrl ||
    payload.recruitmentUrl !== current.recruitmentUrl ||
    payload.scaleCode !== current.scaleCode ||
    payload.description !== current.description
  )
})

function hydrateForm(value: EnterpriseProfile): void {
  form.name = value.name
  form.logoUrl = value.logoUrl ?? ''
  form.industry = value.industry ?? ''
  form.city = value.city ?? ''
  form.address = value.address ?? ''
  form.websiteUrl = value.websiteUrl ?? ''
  form.recruitmentUrl = value.recruitmentUrl ?? ''
  form.scaleCode = value.scaleCode?.toString() ?? ''
  form.description = value.description ?? ''
  form.version = value.version
}

function nullable(value: string): string | null {
  const normalized = value.trim()
  return normalized || null
}

function buildPayload(): EnterpriseProfileUpdateRequest {
  return {
    name: form.name.trim(),
    logoUrl: nullable(form.logoUrl),
    industry: nullable(form.industry),
    city: nullable(form.city),
    address: nullable(form.address),
    websiteUrl: nullable(form.websiteUrl),
    recruitmentUrl: nullable(form.recruitmentUrl),
    scaleCode: form.scaleCode ? Number(form.scaleCode) : null,
    description: nullable(form.description),
    version: form.version,
  }
}

function validate(forSubmission = false): boolean {
  fieldError.value = ''
  const name = form.name.trim()
  if (name.length < 2 || name.length > 100) {
    fieldError.value = '企业名称需填写 2 至 100 个字符。'
    return false
  }
  if (form.industry.trim().length > 100) {
    fieldError.value = '行业最多填写 100 个字符。'
    return false
  }
  if (form.city.trim().length > 50) {
    fieldError.value = '城市最多填写 50 个字符。'
    return false
  }
  if (form.address.trim().length > 255) {
    fieldError.value = '详细地址最多填写 255 个字符。'
    return false
  }
  if (form.description.trim().length > 2000) {
    fieldError.value = '企业简介最多填写 2000 个字符。'
    return false
  }
  for (const [label, value] of [
    ['企业官网', form.websiteUrl],
    ['招聘主页', form.recruitmentUrl],
  ] as const) {
    const normalized = value.trim()
    if (
      normalized &&
      (normalized.length > 512 ||
        !/^https?:\/\/[^\s]+$/i.test(normalized))
    ) {
      fieldError.value = `${label}需填写有效的 HTTP/HTTPS 地址。`
      return false
    }
  }
  if (
    form.scaleCode &&
    (!Number.isInteger(Number(form.scaleCode)) ||
      Number(form.scaleCode) < 1 ||
      Number(form.scaleCode) > 5)
  ) {
    fieldError.value = '请选择有效的企业规模。'
    return false
  }
  if (forSubmission && !formComplete.value) {
    fieldError.value = '企业名称、行业、城市和规模完整后才能提交审核。'
    return false
  }
  return true
}

async function load(): Promise<void> {
  pageState.value = 'loading'
  errorMessage.value = ''
  successMessage.value = ''
  fieldError.value = ''
  versionConflict.value = false
  try {
    const result = await getEnterpriseProfile(controller.signal)
    profile.value = result
    hydrateForm(result)
    pageState.value = 'success'
  } catch (error) {
    if (controller.signal.aborted) return
    pageState.value =
      error instanceof ApiError && error.status === 403
        ? 'forbidden'
        : 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

async function refreshPermissionsAfterWrite(): Promise<void> {
  try {
    await authStore.refreshPermissions()
  } catch (error) {
    errorMessage.value = `资料操作已成功，但权限刷新失败。${getErrorMessage(error)}`
  }
}

async function applyWriteResult(
  result: EnterpriseProfile,
  message: string,
): Promise<void> {
  profile.value = result
  hydrateForm(result)
  successMessage.value = message
  versionConflict.value = false
  await refreshPermissionsAfterWrite()
}

function requestSave(): void {
  errorMessage.value = ''
  successMessage.value = ''
  versionConflict.value = false
  if (!validate()) return
  if (!isDirty.value) {
    successMessage.value = '当前资料没有变化，无需重复保存。'
    return
  }
  if (profile.value?.reviewStatus === 'APPROVED') {
    saveConfirmOpen.value = true
    return
  }
  void performSave()
}

async function performSave(): Promise<void> {
  saveConfirmOpen.value = false
  submitting.value = true
  errorMessage.value = ''
  successMessage.value = ''
  try {
    const result = await updateEnterpriseProfile(
      buildPayload(),
      controller.signal,
    )
    await applyWriteResult(
      result,
      result.reviewStatus === 'DRAFT'
        ? '企业资料已保存。'
        : '企业资料已保存，可以重新提交审核。',
    )
  } catch (error) {
    if (controller.signal.aborted) return
    versionConflict.value =
      error instanceof ApiError &&
      error.code === 'ENTERPRISE_PROFILE_VERSION_CONFLICT'
    errorMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

async function submitReview(): Promise<void> {
  errorMessage.value = ''
  successMessage.value = ''
  versionConflict.value = false
  if (!validate(true)) return
  if (isDirty.value) {
    fieldError.value = '当前表单还有未保存修改，请先保存资料再提交审核。'
    return
  }

  submitting.value = true
  try {
    const result = await submitEnterpriseProfileReview(
      form.version,
      controller.signal,
    )
    await applyWriteResult(result, '资料已提交审核，请等待管理员处理。')
  } catch (error) {
    if (controller.signal.aborted) return
    versionConflict.value =
      error instanceof ApiError &&
      error.code === 'ENTERPRISE_REVIEW_VERSION_CONFLICT'
    errorMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

function formatTime(value: string | null): string {
  return value ? new Date(value).toLocaleString('zh-CN') : '—'
}

watch(saveConfirmOpen, async (open) => {
  if (!open) return
  await nextTick()
  confirmSaveButton.value?.focus()
})

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="enterprise-profile-title"
  >
    <div class="page-heading">
      <div>
        <p class="eyebrow">
          Enterprise profile
        </p>
        <h1 id="enterprise-profile-title">
          企业资料
        </h1>
        <p>完善企业公开资料并提交审核，审核通过后即可发布职位和开展招聘。</p>
      </div>
    </div>

    <div
      v-if="pageState === 'loading'"
      class="panel state-panel"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在读取企业资料…</strong>
    </div>

    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有企业资料管理权限</strong>
      <p>{{ errorMessage }}</p>
    </div>

    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>企业资料加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重新加载
      </button>
    </div>

    <template v-else-if="profile">
      <div class="enterprise-overview">
        <article class="panel company-identity-card">
          <div
            v-if="profile.logoUrl"
            class="company-logo"
          >
            <img
              :src="profile.logoUrl"
              :alt="`${profile.name} Logo`"
            >
          </div>
          <div
            v-else
            class="company-logo company-logo--placeholder"
            aria-label="暂无企业 Logo"
          >
            {{ profile.name.slice(0, 1) }}
          </div>
          <div>
            <span
              :class="[
                'badge',
                `badge--company-${profile.reviewStatus.toLowerCase()}`,
              ]"
            >
              {{ statusLabels[profile.reviewStatus] }}
            </span>
            <h2>{{ profile.name }}</h2>
            <p>企业编号：#{{ profile.companyId }} · {{ profile.city || '城市待完善' }}</p>
          </div>
        </article>

        <article class="panel review-summary-card">
          <p class="eyebrow">
            Review status
          </p>
          <strong>{{ statusLabels[profile.reviewStatus] }}</strong>
          <p v-if="profile.reviewStatus === 'DRAFT'">
            完善并保存资料后提交审核；审核通过前不能管理职位。
          </p>
          <p v-else-if="profile.reviewStatus === 'PENDING_REVIEW'">
            已于 {{ formatTime(profile.submittedAt) }} 提交。审核期间资料保持只读。
          </p>
          <p v-else-if="profile.reviewStatus === 'REJECTED'">
            请根据审核意见修改并保存资料，再重新提交。
          </p>
          <p v-else>
            企业资料已通过审核，可以获得职位管理基础权限。
          </p>
        </article>
      </div>

      <div
        v-if="profile.reviewStatus === 'REJECTED'"
        class="notice notice--review"
        role="status"
      >
        <strong>最近审核意见</strong>
        <span>{{ profile.lastReviewReason || '管理员未填写补充说明。' }}</span>
        <small>审核时间：{{ formatTime(profile.lastReviewedAt) }}</small>
      </div>

      <div
        v-if="profile.reviewStatus === 'APPROVED'"
        class="notice notice--warning"
      >
        已通过资料允许继续维护，但实际变化保存后会重新进入草稿，职位管理权限将暂时收回。
      </div>

      <form
        class="panel form-panel"
        @submit.prevent="requestSave"
      >
        <div class="form-grid">
          <label class="field">
            <span>企业名称 <b>*</b></span>
            <input
              v-model="form.name"
              name="companyName"
              maxlength="100"
              :disabled="submitting || isPendingReview"
            >
          </label>

          <label class="field">
            <span>企业规模 <b>*</b></span>
            <select
              v-model="form.scaleCode"
              name="scaleCode"
              :disabled="submitting || isPendingReview"
            >
              <option value="">
                请选择
              </option>
              <option value="1">
                1-49 人
              </option>
              <option value="2">
                50-99 人
              </option>
              <option value="3">
                100-499 人
              </option>
              <option value="4">
                500-999 人
              </option>
              <option value="5">
                1000 人以上
              </option>
            </select>
          </label>

          <label class="field">
            <span>所属行业 <b>*</b></span>
            <input
              v-model="form.industry"
              name="industry"
              maxlength="100"
              :disabled="submitting || isPendingReview"
            >
          </label>

          <label class="field">
            <span>所在城市 <b>*</b></span>
            <input
              v-model="form.city"
              name="city"
              maxlength="50"
              :disabled="submitting || isPendingReview"
            >
          </label>

          <label class="field field--wide">
            <span>详细地址</span>
            <input
              v-model="form.address"
              name="address"
              maxlength="255"
              :disabled="submitting || isPendingReview"
            >
          </label>

          <div class="field field--wide">
            <span>企业 Logo</span>
            <input
              v-model="form.logoUrl"
              name="logoUrl"
              maxlength="512"
              placeholder="上传本地图片或填写 HTTPS 地址"
              :disabled="submitting || isPendingReview"
            >
            <ImageUploadField
              v-model="form.logoUrl"
              :disabled="submitting || isPendingReview"
            />
          </div>

          <label class="field">
            <span>企业官网</span>
            <input
              v-model="form.websiteUrl"
              name="websiteUrl"
              maxlength="512"
              placeholder="https://example.com"
              :disabled="submitting || isPendingReview"
            >
          </label>

          <label class="field">
            <span>招聘主页</span>
            <input
              v-model="form.recruitmentUrl"
              name="recruitmentUrl"
              maxlength="512"
              placeholder="https://example.com/careers"
              :disabled="submitting || isPendingReview"
            >
          </label>

          <label class="field field--wide">
            <span>企业简介</span>
            <textarea
              v-model="form.description"
              name="description"
              rows="7"
              maxlength="2000"
              :disabled="submitting || isPendingReview"
            />
            <small>{{ form.description.trim().length }} / 2000</small>
          </label>
        </div>

        <div
          v-if="fieldError"
          class="notice notice--error"
          role="alert"
        >
          {{ fieldError }}
        </div>
        <div
          v-if="errorMessage"
          class="notice notice--error"
          role="alert"
        >
          {{ errorMessage }}
          <button
            v-if="versionConflict"
            class="button button--secondary button--small notice-action"
            type="button"
            @click="load"
          >
            重新读取最新资料
          </button>
        </div>
        <div
          v-if="successMessage"
          class="notice notice--success"
          role="status"
        >
          {{ successMessage }}
        </div>

        <div class="form-actions">
          <span class="version-note">
            更新于 {{ formatTime(profile.updatedAt) }}
          </span>
          <button
            class="button button--secondary"
            type="button"
            :disabled="submitting"
            @click="load"
          >
            刷新
          </button>
          <button
            v-if="!isPendingReview"
            class="button button--secondary"
            type="submit"
            :disabled="submitting"
          >
            {{ submitting ? '正在处理…' : '保存资料' }}
          </button>
          <button
            v-if="
              profile.reviewStatus === 'DRAFT' ||
                profile.reviewStatus === 'REJECTED'
            "
            class="button button--primary"
            type="button"
            :disabled="!canSubmitReview"
            @click="submitReview"
          >
            {{ submitting ? '正在提交…' : '提交审核' }}
          </button>
        </div>
      </form>
    </template>

    <div
      v-if="saveConfirmOpen"
      class="dialog-backdrop"
      @keydown.esc="saveConfirmOpen = false"
      @click.self="saveConfirmOpen = false"
    >
      <section
        class="confirm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="enterprise-save-dialog-title"
      >
        <p class="eyebrow">
          Permission change
        </p>
        <h2 id="enterprise-save-dialog-title">
          确认修改已通过资料
        </h2>
        <p>
          保存实际变化后，企业资料将回到草稿并需要重新审核，职位管理权限会暂时收回。
        </p>
        <div class="dialog-actions">
          <button
            class="button button--secondary"
            type="button"
            @click="saveConfirmOpen = false"
          >
            取消
          </button>
          <button
            ref="confirmSaveButton"
            class="button button--primary"
            type="button"
            :disabled="submitting"
            @click="performSave"
          >
            确认保存
          </button>
        </div>
      </section>
    </div>
  </section>
</template>
