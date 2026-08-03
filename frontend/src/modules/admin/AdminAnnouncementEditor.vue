<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
  announcementAudienceLabels,
  type AnnouncementAudienceType,
  type AnnouncementContentPayload,
} from '../../types/announcement'
import { codePointLength } from '../../utils/dateTime'
import { normalizeAnnouncementForm } from './announcementForm'

const props = withDefaults(
  defineProps<{
    initialTitle?: string
    initialContent?: string
    initialAudienceType?: AnnouncementAudienceType
    initialTargetPrincipalId?: number | null
    submitting?: boolean
    disabled?: boolean
    submitLabel?: string
  }>(),
  {
    initialTitle: '',
    initialContent: '',
    initialAudienceType: 'USER_ALL',
    initialTargetPrincipalId: null,
    submitting: false,
    disabled: false,
    submitLabel: '保存公告',
  },
)
const emit = defineEmits<{
  submit: [payload: AnnouncementContentPayload]
  cancel: []
}>()

const form = reactive({
  title: props.initialTitle,
  content: props.initialContent,
  audienceType: props.initialAudienceType,
  targetPrincipalId:
    props.initialTargetPrincipalId === null
      ? ''
      : String(props.initialTargetPrincipalId),
})
const validationMessage = ref('')
const targeted = computed(
  () =>
    form.audienceType === 'USER_ONE' ||
    form.audienceType === 'ENTERPRISE_ONE',
)

function submit(): void {
  if (props.disabled || props.submitting) return
  const result = normalizeAnnouncementForm(
    form.title,
    form.content,
    form.audienceType,
    form.targetPrincipalId,
  )
  if (!result.ok) {
    validationMessage.value = result.message
    return
  }
  validationMessage.value = ''
  emit('submit', result.payload)
}
</script>

<template>
  <form
    class="form-stack announcement-form"
    @submit.prevent="submit"
  >
    <label class="field">
      <span>标题<b>*</b></span>
      <input
        v-model="form.title"
        :disabled="submitting || disabled"
        required
      >
      <small>trim 后 {{ codePointLength(form.title.trim()) }} / 100</small>
    </label>
    <label class="field">
      <span>正文<b>*</b></span>
      <textarea
        v-model="form.content"
        rows="10"
        :disabled="submitting || disabled"
        required
      />
      <small>trim 后 {{ codePointLength(form.content.trim()) }} / 2000 Unicode 字符</small>
    </label>
    <div class="form-grid form-grid--two">
      <label class="field">
        <span>受众<b>*</b></span>
        <select
          v-model="form.audienceType"
          :disabled="submitting || disabled"
        >
          <option
            v-for="(label, value) in announcementAudienceLabels"
            :key="value"
            :value="value"
          >
            {{ label }}
          </option>
        </select>
      </label>
      <label
        v-if="targeted"
        class="field"
      >
        <span>接收账号编号<b>*</b></span>
        <input
          v-model="form.targetPrincipalId"
          inputmode="numeric"
          :disabled="submitting || disabled"
          required
        >
      </label>
    </div>
    <p
      v-if="validationMessage"
      class="notice notice--error"
      role="alert"
    >
      {{ validationMessage }}
    </p>
    <div class="dialog-actions">
      <button
        class="button button--secondary"
        type="button"
        :disabled="submitting"
        @click="emit('cancel')"
      >
        取消
      </button>
      <button
        class="button button--primary"
        type="submit"
        :disabled="submitting || disabled"
      >
        {{ submitting ? '提交中…' : submitLabel }}
      </button>
    </div>
  </form>
</template>
