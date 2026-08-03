<script setup lang="ts">
import { reactive, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { ContactType } from '../../types/accountAuxiliary'
import {
  resetPassword,
  sendVerificationCode,
  verifyPasswordReset,
} from './accountAuxiliaryApi'

const form = reactive({
  contactType: 'PHONE' as ContactType,
  target: '',
  code: '',
  newPassword: '',
  confirmPassword: '',
})
const ticket = ref('')
const localCode = ref('')
const busy = ref(false)
const error = ref('')
const success = ref('')

async function send(): Promise<void> {
  busy.value = true
  error.value = ''
  try {
    const result = await sendVerificationCode(
      'USER_PASSWORD_RESET',
      form.contactType,
      form.target,
    )
    localCode.value = result.localCode ?? ''
    success.value = `验证码已发送至 ${result.maskedTarget}`
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    busy.value = false
  }
}

async function verify(): Promise<void> {
  busy.value = true
  error.value = ''
  try {
    ticket.value = (await verifyPasswordReset(form)).resetTicket
    localCode.value = ''
    success.value = '身份验证通过，请设置新密码。'
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    busy.value = false
  }
}

async function reset(): Promise<void> {
  busy.value = true
  error.value = ''
  try {
    await resetPassword({
      resetTicket: ticket.value,
      newPassword: form.newPassword,
      confirmPassword: form.confirmPassword,
    })
    ticket.value = ''
    form.newPassword = ''
    form.confirmPassword = ''
    success.value = '密码已更新，请使用新密码登录。'
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="auth-page">
    <section class="auth-card">
      <p class="eyebrow">
        Password recovery
      </p><h1>找回密码</h1>
      <p class="intro">
        验证码仅用于本次密码重置，请勿转发给他人。
      </p>
      <form
        v-if="!ticket"
        class="form-stack"
        @submit.prevent="verify"
      >
        <label class="field"><span>联系方式类型</span><select v-model="form.contactType"><option value="PHONE">手机号</option><option value="EMAIL">邮箱</option></select></label>
        <label class="field"><span>联系方式</span><input v-model="form.target"></label>
        <div class="inline-compose">
          <label class="field"><span>验证码</span><input
            v-model="form.code"
            maxlength="6"
          ></label><button
            class="button button--secondary"
            type="button"
            :disabled="busy"
            @click="send"
          >
            发送验证码
          </button>
        </div>
        <p
          v-if="localCode"
          class="notice notice--warning"
        >
          本地验证码：<strong>{{ localCode }}</strong>
        </p>
        <button
          class="button button--primary"
          type="submit"
          :disabled="busy"
        >
          验证身份
        </button>
      </form>
      <form
        v-else
        class="form-stack"
        @submit.prevent="reset"
      >
        <label class="field"><span>新密码</span><input
          v-model="form.newPassword"
          type="password"
          autocomplete="new-password"
        ></label>
        <label class="field"><span>确认新密码</span><input
          v-model="form.confirmPassword"
          type="password"
          autocomplete="new-password"
        ></label>
        <button
          class="button button--primary"
          type="submit"
          :disabled="busy"
        >
          更新密码
        </button>
      </form>
      <p
        v-if="error"
        class="notice notice--error"
      >
        {{ error }}
      </p>
      <p
        v-if="success"
        class="notice notice--success"
      >
        {{ success }}
      </p>
      <RouterLink
        class="button button--ghost button--block"
        to="/login"
      >
        返回登录
      </RouterLink>
    </section>
  </main>
</template>
