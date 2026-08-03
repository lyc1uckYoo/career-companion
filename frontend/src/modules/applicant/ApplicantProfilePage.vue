<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import ImageUploadField from '../../components/ImageUploadField.vue'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type {
  ApplicantProfile,
  ApplicantProfileUpdateRequest,
  EducationLevel,
  Gender,
} from '../../types/applicant'
import { getApplicantProfile, updateApplicantProfile } from './applicantApi'

type PageState = 'loading' | 'success' | 'error' | 'forbidden'

interface ProfileForm {
  displayName: string
  avatarUrl: string
  phone: string
  email: string
  gender: Gender
  schoolName: string
  majorName: string
  educationLevel: EducationLevel | ''
  graduationYear: string
  version: number
}

const pageState = ref<PageState>('loading')
const profile = ref<ApplicantProfile | null>(null)
const errorMessage = ref('')
const successMessage = ref('')
const submitting = ref(false)
const fieldError = ref('')
const controller = new AbortController()

const form = reactive<ProfileForm>({
  displayName: '',
  avatarUrl: '',
  phone: '',
  email: '',
  gender: 'UNSPECIFIED',
  schoolName: '',
  majorName: '',
  educationLevel: '',
  graduationYear: '',
  version: 0,
})

function hydrateForm(value: ApplicantProfile): void {
  form.displayName = value.displayName
  form.avatarUrl = value.avatarUrl ?? ''
  form.phone = value.phone ?? ''
  form.email = value.email ?? ''
  form.gender = value.gender
  form.schoolName = value.schoolName ?? ''
  form.majorName = value.majorName ?? ''
  form.educationLevel = value.educationLevel ?? ''
  form.graduationYear = value.graduationYear?.toString() ?? ''
  form.version = value.version
}

async function load(): Promise<void> {
  pageState.value = 'loading'
  errorMessage.value = ''
  try {
    const result = await getApplicantProfile(controller.signal)
    profile.value = result
    hydrateForm(result)
    pageState.value = 'success'
  } catch (error) {
    if (controller.signal.aborted) return
    pageState.value = error instanceof ApiError && error.status === 403 ? 'forbidden' : 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

function validate(): boolean {
  fieldError.value = ''
  if (!form.displayName.trim()) {
    fieldError.value = '显示名称不能为空。'
    return false
  }
  if (form.phone && !/^\+?[1-9]\d{5,14}$/.test(form.phone.trim())) {
    fieldError.value = '手机号需使用 6 至 15 位国际号码格式。'
    return false
  }
  if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
    fieldError.value = '邮箱格式不正确。'
    return false
  }
  if (form.graduationYear) {
    const year = Number(form.graduationYear)
    if (!Number.isInteger(year) || year < 1900 || year > 2100) {
      fieldError.value = '毕业年份应在 1900 至 2100 之间。'
      return false
    }
  }
  return true
}

function nullable(value: string): string | null {
  const normalized = value.trim()
  return normalized || null
}

async function save(): Promise<void> {
  if (!validate()) return

  submitting.value = true
  errorMessage.value = ''
  successMessage.value = ''
  const payload: ApplicantProfileUpdateRequest = {
    displayName: form.displayName.trim(),
    avatarUrl: nullable(form.avatarUrl),
    phone: nullable(form.phone),
    email: nullable(form.email),
    gender: form.gender,
    schoolName: nullable(form.schoolName),
    majorName: nullable(form.majorName),
    educationLevel: form.educationLevel || null,
    graduationYear: form.graduationYear ? Number(form.graduationYear) : null,
    version: form.version,
  }

  try {
    const result = await updateApplicantProfile(payload, controller.signal)
    profile.value = result
    hydrateForm(result)
    successMessage.value = '资料保存成功。'
  } catch (error) {
    if (controller.signal.aborted) return
    errorMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <section
    class="page-section"
    aria-labelledby="profile-title"
  >
    <div class="page-heading">
      <div>
        <p class="eyebrow">
          Applicant profile
        </p>
        <h1 id="profile-title">
          本人资料
        </h1>
        <p>完善联系方式、教育背景和求职方向，让企业更全面地了解你。</p>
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
      <strong>正在读取本人资料…</strong>
    </div>

    <div
      v-else-if="pageState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有资料管理权限</strong>
      <p>{{ errorMessage }}</p>
    </div>

    <div
      v-else-if="pageState === 'error'"
      class="panel state-panel"
    >
      <strong>资料加载失败</strong>
      <p>{{ errorMessage }}</p>
      <button
        class="button button--primary"
        type="button"
        @click="load"
      >
        重新加载
      </button>
    </div>

    <form
      v-else
      class="panel form-panel"
      @submit.prevent="save"
    >
      <div class="form-grid">
        <label class="field">
          <span>用户名</span>
          <input
            :value="profile?.username"
            disabled
          >
          <small>认证账号不可在资料页修改</small>
        </label>

        <label class="field">
          <span>显示名称 <b>*</b></span>
          <input
            v-model="form.displayName"
            maxlength="64"
            :disabled="submitting"
          >
        </label>

        <label class="field">
          <span>手机号</span>
          <input
            v-model="form.phone"
            maxlength="16"
            autocomplete="tel"
            placeholder="+8613800000000"
            :disabled="submitting"
          >
        </label>

        <label class="field">
          <span>邮箱</span>
          <input
            v-model="form.email"
            maxlength="128"
            autocomplete="email"
            placeholder="name@example.com"
            :disabled="submitting"
          >
        </label>

        <label class="field">
          <span>性别</span>
          <select
            v-model="form.gender"
            :disabled="submitting"
          >
            <option value="UNSPECIFIED">不设置</option>
            <option value="FEMALE">女</option>
            <option value="MALE">男</option>
          </select>
        </label>

        <label class="field">
          <span>学历</span>
          <select
            v-model="form.educationLevel"
            :disabled="submitting"
          >
            <option value="">未设置</option>
            <option value="COLLEGE">专科</option>
            <option value="BACHELOR">本科</option>
            <option value="MASTER">硕士</option>
            <option value="DOCTORATE">博士</option>
          </select>
        </label>

        <label class="field">
          <span>学校</span>
          <input
            v-model="form.schoolName"
            maxlength="128"
            :disabled="submitting"
          >
        </label>

        <label class="field">
          <span>专业</span>
          <input
            v-model="form.majorName"
            maxlength="128"
            :disabled="submitting"
          >
        </label>

        <label class="field">
          <span>毕业年份</span>
          <input
            v-model="form.graduationYear"
            type="number"
            min="1900"
            max="2100"
            :disabled="submitting"
          >
        </label>

        <div class="field field--wide">
          <span>头像地址</span>
          <input
            v-model="form.avatarUrl"
            maxlength="512"
            placeholder="上传本地图片或填写 HTTPS 地址"
            :disabled="submitting"
          >
          <ImageUploadField
            v-model="form.avatarUrl"
            :disabled="submitting"
          />
        </div>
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
      </div>
      <div
        v-if="successMessage"
        class="notice notice--success"
        role="status"
      >
        {{ successMessage }}
      </div>

      <div class="form-actions">
        <span class="version-note">请确认信息真实有效</span>
        <button
          class="button button--secondary"
          type="button"
          :disabled="submitting"
          @click="load"
        >
          刷新
        </button>
        <button
          class="button button--primary"
          type="submit"
          :disabled="submitting"
        >
          {{ submitting ? '正在保存…' : '保存资料' }}
        </button>
      </div>
    </form>
  </section>
</template>
