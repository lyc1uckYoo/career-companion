<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ImageUploadField from '../../components/ImageUploadField.vue'
import { getApplicantProfile } from '../applicant/applicantApi'
import { ApiError, getErrorMessage } from '../../services/httpClient'
import type {
  EmploymentType,
  ResumeContentRequest,
  ResumeEducationRequest,
  ResumeExperienceRequest,
  ResumeSkillRequest,
  ResumeTemplateCode,
} from '../../types/resume'
import { createResume, getResume, replaceResume } from './resumeApi'

type EditorState = 'loading' | 'ready' | 'error' | 'forbidden'

interface EditableResume extends ResumeContentRequest {
  version: number
}

const route = useRoute()
const router = useRouter()
const controller = new AbortController()
const resumeId = computed(() => {
  const raw = route.params.resumeId
  return typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : null
})
const isEditing = computed(() => resumeId.value !== null)
const editorState = ref<EditorState>('loading')
const submitting = ref(false)
const errorMessage = ref('')
const validationMessage = ref('')
const staleConflict = ref(false)

const form = reactive<EditableResume>({
  title: '',
  description: null,
  templateCode: 'BASIC_01',
  name: '',
  phone: '',
  email: '',
  targetPosition: null,
  avatarUrl: null,
  education: [],
  experience: [],
  skills: [],
  version: 0,
})

const templateOptions: Array<{ value: ResumeTemplateCode; label: string }> = [
  { value: 'BASIC_01', label: '基础模板' },
  { value: 'CREATIVE_01', label: '创意模板' },
  { value: 'BUSINESS_01', label: '商务模板' },
]

const employmentOptions: Array<{ value: EmploymentType; label: string }> = [
  { value: 'FULL_TIME', label: '全职' },
  { value: 'INTERNSHIP', label: '实习' },
  { value: 'PART_TIME', label: '兼职' },
  { value: 'PROJECT', label: '项目' },
]

function emptyEducation(): ResumeEducationRequest {
  return {
    schoolName: '',
    majorName: '',
    degree: null,
    startMonth: '',
    endMonth: null,
    current: false,
    description: null,
  }
}

function emptyExperience(): ResumeExperienceRequest {
  return {
    companyName: '',
    position: '',
    employmentType: 'FULL_TIME',
    startMonth: '',
    endMonth: null,
    current: false,
    description: null,
  }
}

function nullable(value: string | null): string | null {
  const normalized = value?.trim() ?? ''
  return normalized || null
}

function hydrate(detail: Awaited<ReturnType<typeof getResume>>): void {
  form.title = detail.title
  form.description = detail.description
  form.templateCode = detail.templateCode
  form.name = detail.name
  form.phone = detail.phone
  form.email = detail.email
  form.targetPosition = detail.targetPosition
  form.avatarUrl = detail.avatarUrl
  form.education = detail.education.map(({ schoolName, majorName, degree, startMonth, endMonth, current, description }) => ({
    schoolName,
    majorName,
    degree,
    startMonth,
    endMonth,
    current,
    description,
  }))
  form.experience = detail.experience.map(({
    companyName,
    position,
    employmentType,
    startMonth,
    endMonth,
    current,
    description,
  }) => ({
    companyName,
    position,
    employmentType,
    startMonth,
    endMonth,
    current,
    description,
  }))
  form.skills = detail.skills.map(({ name }) => ({ name }))
  form.version = detail.version
}

async function load(): Promise<void> {
  editorState.value = 'loading'
  errorMessage.value = ''
  staleConflict.value = false
  try {
    if (resumeId.value !== null) {
      hydrate(await getResume(resumeId.value, controller.signal))
    } else {
      const profile = await getApplicantProfile(controller.signal)
      form.name = profile.displayName
      form.phone = profile.phone ?? ''
      form.email = profile.email ?? ''
      form.avatarUrl = profile.avatarUrl
      if (profile.schoolName && profile.majorName) {
        form.education.push({
          ...emptyEducation(),
          schoolName: profile.schoolName,
          majorName: profile.majorName,
        })
      }
    }
    editorState.value = 'ready'
  } catch (error) {
    if (controller.signal.aborted) return
    editorState.value =
      error instanceof ApiError && error.status === 403 ? 'forbidden' : 'error'
    errorMessage.value = getErrorMessage(error)
  }
}

function addEducation(): void {
  if (form.education.length < 10) form.education.push(emptyEducation())
}

function addExperience(): void {
  if (form.experience.length < 20) form.experience.push(emptyExperience())
}

function addSkill(): void {
  if (form.skills.length < 30) form.skills.push({ name: '' })
}

function validateMonth(start: string, end: string | null, current: boolean): boolean {
  if (!/^\d{4}-\d{2}$/.test(start)) return false
  if (current) return true
  return Boolean(end && /^\d{4}-\d{2}$/.test(end) && end >= start)
}

function validate(): boolean {
  validationMessage.value = ''
  if (!form.title.trim() || !form.name.trim() || !form.phone.trim() || !form.email.trim()) {
    validationMessage.value = '标题、姓名、手机号和邮箱为必填项。'
    return false
  }
  if (!/^\+?[1-9]\d{5,14}$/.test(form.phone.trim())) {
    validationMessage.value = '手机号需使用 6 至 15 位国际号码格式。'
    return false
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
    validationMessage.value = '邮箱格式不正确。'
    return false
  }
  for (const item of form.education) {
    if (
      !item.schoolName.trim() ||
      !item.majorName.trim() ||
      !validateMonth(item.startMonth, item.endMonth, item.current)
    ) {
      validationMessage.value = '请完整填写每段教育经历，并检查起止月份。'
      return false
    }
  }
  for (const item of form.experience) {
    if (
      !item.companyName.trim() ||
      !item.position.trim() ||
      !validateMonth(item.startMonth, item.endMonth, item.current)
    ) {
      validationMessage.value = '请完整填写每段工作经历，并检查起止月份。'
      return false
    }
  }
  const skills = form.skills.map((item) => item.name.trim()).filter(Boolean)
  if (skills.length !== form.skills.length) {
    validationMessage.value = '技能名称不能为空。'
    return false
  }
  if (new Set(skills.map((name) => name.toLocaleLowerCase())).size !== skills.length) {
    validationMessage.value = '同一技能不能重复填写。'
    return false
  }
  return true
}

function payload(): ResumeContentRequest {
  return {
    title: form.title.trim(),
    description: nullable(form.description),
    templateCode: form.templateCode,
    name: form.name.trim(),
    phone: form.phone.trim(),
    email: form.email.trim().toLocaleLowerCase(),
    targetPosition: nullable(form.targetPosition),
    avatarUrl: nullable(form.avatarUrl),
    education: form.education.map((item) => ({
      schoolName: item.schoolName.trim(),
      majorName: item.majorName.trim(),
      degree: nullable(item.degree),
      startMonth: item.startMonth,
      endMonth: item.current ? null : nullable(item.endMonth),
      current: item.current,
      description: nullable(item.description),
    })),
    experience: form.experience.map((item) => ({
      companyName: item.companyName.trim(),
      position: item.position.trim(),
      employmentType: item.employmentType,
      startMonth: item.startMonth,
      endMonth: item.current ? null : nullable(item.endMonth),
      current: item.current,
      description: nullable(item.description),
    })),
    skills: form.skills.map((item): ResumeSkillRequest => ({ name: item.name.trim() })),
  }
}

async function save(): Promise<void> {
  if (!validate()) return
  submitting.value = true
  errorMessage.value = ''
  staleConflict.value = false
  try {
    const content = payload()
    const result =
      resumeId.value === null
        ? await createResume(content, controller.signal)
        : await replaceResume(
            resumeId.value,
            { ...content, version: form.version },
            controller.signal,
          )
    await router.replace(`/app/resumes/${result.id}/preview`)
  } catch (error) {
    if (controller.signal.aborted) return
    staleConflict.value =
      error instanceof ApiError && error.code === 'RESUME_VERSION_CONFLICT'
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
    aria-labelledby="resume-editor-title"
  >
    <div class="page-heading">
      <div>
        <p class="eyebrow">
          Resume editor
        </p>
        <h1 id="resume-editor-title">
          {{ isEditing ? '编辑简历' : '新建简历' }}
        </h1>
        <p>分步骤完善简历内容，保存后可返回列表预览或用于职位投递。</p>
      </div>
    </div>

    <div
      v-if="editorState === 'loading'"
      class="panel state-panel"
      aria-live="polite"
    >
      <span
        class="spinner"
        aria-hidden="true"
      />
      <strong>正在准备简历表单…</strong>
    </div>

    <div
      v-else-if="editorState === 'forbidden'"
      class="panel state-panel"
    >
      <strong>没有简历编辑权限</strong>
      <p>{{ errorMessage }}</p>
    </div>

    <div
      v-else-if="editorState === 'error'"
      class="panel state-panel"
    >
      <strong>无法打开简历</strong>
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
      class="resume-form"
      @submit.prevent="save"
    >
      <section class="panel form-panel">
        <div class="section-heading">
          <div>
            <span>01</span>
            <h2>基本信息</h2>
          </div>
          <small v-if="isEditing">修改后记得保存</small>
        </div>

        <div class="form-grid">
          <label class="field">
            <span>简历标题 <b>*</b></span>
            <input
              v-model="form.title"
              maxlength="100"
              :disabled="submitting"
            >
          </label>
          <label class="field">
            <span>模板 <b>*</b></span>
            <select
              v-model="form.templateCode"
              :disabled="submitting"
            >
              <option
                v-for="option in templateOptions"
                :key="option.value"
                :value="option.value"
              >
                {{ option.label }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>姓名 <b>*</b></span>
            <input
              v-model="form.name"
              maxlength="64"
              :disabled="submitting"
            >
          </label>
          <label class="field">
            <span>目标岗位</span>
            <input
              v-model="form.targetPosition"
              maxlength="128"
              :disabled="submitting"
            >
          </label>
          <label class="field">
            <span>手机号 <b>*</b></span>
            <input
              v-model="form.phone"
              maxlength="32"
              :disabled="submitting"
            >
          </label>
          <label class="field">
            <span>邮箱 <b>*</b></span>
            <input
              v-model="form.email"
              maxlength="128"
              :disabled="submitting"
            >
          </label>
          <div class="field field--wide">
            <span>头像地址</span>
            <input
              v-model="form.avatarUrl"
              maxlength="512"
              :disabled="submitting"
            >
            <ImageUploadField
              v-model="form.avatarUrl"
              :disabled="submitting"
            />
          </div>
          <label class="field field--wide">
            <span>简历说明</span>
            <textarea
              v-model="form.description"
              rows="3"
              maxlength="500"
              :disabled="submitting"
            />
          </label>
        </div>
      </section>

      <section class="panel form-panel">
        <div class="section-heading">
          <div>
            <span>02</span>
            <h2>教育经历</h2>
          </div>
          <button
            class="button button--secondary button--small"
            type="button"
            :disabled="submitting || form.education.length >= 10"
            @click="addEducation"
          >
            添加教育经历
          </button>
        </div>
        <p
          v-if="!form.education.length"
          class="inline-empty"
        >
          暂无教育经历，可按需添加。
        </p>

        <article
          v-for="(item, index) in form.education"
          :key="index"
          class="repeat-card"
        >
          <div class="repeat-card__heading">
            <strong>教育经历 {{ index + 1 }}</strong>
            <button
              class="text-button text-button--danger"
              type="button"
              :disabled="submitting"
              @click="form.education.splice(index, 1)"
            >
              删除
            </button>
          </div>
          <div class="form-grid">
            <label class="field">
              <span>学校 <b>*</b></span>
              <input
                v-model="item.schoolName"
                maxlength="128"
                :disabled="submitting"
              >
            </label>
            <label class="field">
              <span>专业 <b>*</b></span>
              <input
                v-model="item.majorName"
                maxlength="128"
                :disabled="submitting"
              >
            </label>
            <label class="field">
              <span>学位</span>
              <input
                v-model="item.degree"
                maxlength="64"
                :disabled="submitting"
              >
            </label>
            <label class="field">
              <span>开始月份 <b>*</b></span>
              <input
                v-model="item.startMonth"
                type="month"
                :disabled="submitting"
              >
            </label>
            <label class="field">
              <span>结束月份</span>
              <input
                v-model="item.endMonth"
                type="month"
                :disabled="submitting || item.current"
              >
            </label>
            <label class="check-field">
              <input
                v-model="item.current"
                type="checkbox"
                :disabled="submitting"
              >
              <span>正在就读</span>
            </label>
            <label class="field field--wide">
              <span>说明</span>
              <textarea
                v-model="item.description"
                rows="3"
                maxlength="2000"
                :disabled="submitting"
              />
            </label>
          </div>
        </article>
      </section>

      <section class="panel form-panel">
        <div class="section-heading">
          <div>
            <span>03</span>
            <h2>工作经历</h2>
          </div>
          <button
            class="button button--secondary button--small"
            type="button"
            :disabled="submitting || form.experience.length >= 20"
            @click="addExperience"
          >
            添加工作经历
          </button>
        </div>
        <p
          v-if="!form.experience.length"
          class="inline-empty"
        >
          暂无工作经历，可按需添加。
        </p>

        <article
          v-for="(item, index) in form.experience"
          :key="index"
          class="repeat-card"
        >
          <div class="repeat-card__heading">
            <strong>工作经历 {{ index + 1 }}</strong>
            <button
              class="text-button text-button--danger"
              type="button"
              :disabled="submitting"
              @click="form.experience.splice(index, 1)"
            >
              删除
            </button>
          </div>
          <div class="form-grid">
            <label class="field">
              <span>公司 <b>*</b></span>
              <input
                v-model="item.companyName"
                maxlength="128"
                :disabled="submitting"
              >
            </label>
            <label class="field">
              <span>岗位 <b>*</b></span>
              <input
                v-model="item.position"
                maxlength="128"
                :disabled="submitting"
              >
            </label>
            <label class="field">
              <span>工作类型 <b>*</b></span>
              <select
                v-model="item.employmentType"
                :disabled="submitting"
              >
                <option
                  v-for="option in employmentOptions"
                  :key="option.value"
                  :value="option.value"
                >
                  {{ option.label }}
                </option>
              </select>
            </label>
            <label class="field">
              <span>开始月份 <b>*</b></span>
              <input
                v-model="item.startMonth"
                type="month"
                :disabled="submitting"
              >
            </label>
            <label class="field">
              <span>结束月份</span>
              <input
                v-model="item.endMonth"
                type="month"
                :disabled="submitting || item.current"
              >
            </label>
            <label class="check-field">
              <input
                v-model="item.current"
                type="checkbox"
                :disabled="submitting"
              >
              <span>仍在任职</span>
            </label>
            <label class="field field--wide">
              <span>工作内容</span>
              <textarea
                v-model="item.description"
                rows="4"
                maxlength="4000"
                :disabled="submitting"
              />
            </label>
          </div>
        </article>
      </section>

      <section class="panel form-panel">
        <div class="section-heading">
          <div>
            <span>04</span>
            <h2>技能</h2>
          </div>
          <button
            class="button button--secondary button--small"
            type="button"
            :disabled="submitting || form.skills.length >= 30"
            @click="addSkill"
          >
            添加技能
          </button>
        </div>
        <p
          v-if="!form.skills.length"
          class="inline-empty"
        >
          暂无技能，可按需添加。
        </p>
        <div class="skill-editor">
          <label
            v-for="(item, index) in form.skills"
            :key="index"
            class="skill-input"
          >
            <span class="sr-only">技能 {{ index + 1 }}</span>
            <input
              v-model="item.name"
              maxlength="64"
              :disabled="submitting"
            >
            <button
              class="text-button text-button--danger"
              type="button"
              :disabled="submitting"
              @click="form.skills.splice(index, 1)"
            >
              删除
            </button>
          </label>
        </div>
      </section>

      <div
        v-if="validationMessage"
        class="notice notice--error"
        role="alert"
      >
        {{ validationMessage }}
      </div>
      <div
        v-if="errorMessage"
        class="notice notice--error"
        role="alert"
      >
        {{ errorMessage }}
        <button
          v-if="staleConflict"
          class="button button--secondary button--small notice-action"
          type="button"
          @click="load"
        >
          重新读取最新内容
        </button>
      </div>

      <div class="sticky-actions">
        <RouterLink
          class="button button--secondary"
          to="/app/resumes"
        >
          取消
        </RouterLink>
        <button
          class="button button--primary"
          type="submit"
          :disabled="submitting"
        >
          {{ submitting ? '正在保存…' : isEditing ? '保存完整修改' : '创建草稿' }}
        </button>
      </div>
    </form>
  </section>
</template>
