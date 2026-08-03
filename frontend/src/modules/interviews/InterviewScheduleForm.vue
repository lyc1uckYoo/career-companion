<script setup lang="ts">
import { reactive, ref } from 'vue'
import type {
  InterviewMethod,
  InterviewSchedulePayload,
} from '../../types/interview'
import {
  codePointLength,
  toShanghaiOffsetDateTime,
} from '../../utils/dateTime'

const props = withDefaults(
  defineProps<{
    submitting?: boolean
    disabled?: boolean
    initialScheduledStartAt?: string
    initialDurationMinutes?: number
    initialMethod?: InterviewMethod
    initialLocationDetails?: string
    initialEnterpriseNote?: string | null
    submitLabel?: string
  }>(),
  {
    submitting: false,
    disabled: false,
    initialScheduledStartAt: '',
    initialDurationMinutes: 60,
    initialMethod: 'ONLINE',
    initialLocationDetails: '',
    initialEnterpriseNote: '',
    submitLabel: '保存排期',
  },
)

const emit = defineEmits<{
  submit: [payload: InterviewSchedulePayload]
  cancel: []
}>()

const form = reactive({
  scheduledStartAt: props.initialScheduledStartAt,
  durationMinutes: props.initialDurationMinutes,
  method: props.initialMethod,
  locationDetails: props.initialLocationDetails,
  enterpriseNote: props.initialEnterpriseNote ?? '',
})
const validationMessage = ref('')

function submit(): void {
  if (props.disabled || props.submitting) return
  const scheduledStartAt = toShanghaiOffsetDateTime(form.scheduledStartAt)
  const locationDetails = form.locationDetails.trim()
  const enterpriseNote = form.enterpriseNote.trim()
  if (!scheduledStartAt) {
    validationMessage.value = '请选择有效的上海时区面试时间。'
    return
  }
  if (
    !Number.isInteger(form.durationMinutes) ||
    form.durationMinutes < 15 ||
    form.durationMinutes > 480
  ) {
    validationMessage.value = '面试时长需为 15 至 480 分钟的整数。'
    return
  }
  if (
    !locationDetails ||
    codePointLength(locationDetails) > 512
  ) {
    validationMessage.value = '地点或会议信息需填写 1 至 512 个字符。'
    return
  }
  if (codePointLength(enterpriseNote) > 500) {
    validationMessage.value = '企业备注不能超过 500 个字符。'
    return
  }
  validationMessage.value = ''
  emit('submit', {
    scheduledStartAt,
    durationMinutes: form.durationMinutes,
    method: form.method,
    locationDetails,
    enterpriseNote: enterpriseNote || null,
  })
}
</script>

<template>
  <form
    class="form-stack interview-form"
    @submit.prevent="submit"
  >
    <label class="field">
      <span>开始时间（Asia/Shanghai）<b>*</b></span>
      <input
        v-model="form.scheduledStartAt"
        type="datetime-local"
        step="1"
        required
        :disabled="submitting || disabled"
      >
    </label>
    <div class="form-grid form-grid--two">
      <label class="field">
        <span>时长（分钟）<b>*</b></span>
        <input
          v-model.number="form.durationMinutes"
          type="number"
          min="15"
          max="480"
          step="1"
          required
          :disabled="submitting || disabled"
        >
      </label>
      <label class="field">
        <span>方式<b>*</b></span>
        <select
          v-model="form.method"
          required
          :disabled="submitting || disabled"
        >
          <option value="ONLINE">
            线上
          </option>
          <option value="OFFLINE">
            线下
          </option>
        </select>
      </label>
    </div>
    <label class="field">
      <span>地点或会议信息<b>*</b></span>
      <input
        v-model="form.locationDetails"
        required
        :disabled="submitting || disabled"
        placeholder="完整 HTTPS 会议链接或纯文本地址"
      >
    </label>
    <label class="field">
      <span>给求职者的备注</span>
      <textarea
        v-model="form.enterpriseNote"
        rows="3"
        :disabled="submitting || disabled"
      />
    </label>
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
