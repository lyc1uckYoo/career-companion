<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import { changePassword, sendPasswordChangeCode } from './accountAuxiliaryApi'

const router = useRouter()
const form = reactive({ oldPassword: '', newPassword: '', confirmPassword: '', code: '' })
const busy = ref(false)
const error = ref('')
const message = ref('')
const localCode = ref('')

async function sendCode(): Promise<void> {
  busy.value = true
  error.value = ''
  try {
    const delivery = await sendPasswordChangeCode()
    localCode.value = delivery.localCode ?? ''
    message.value = `验证码已发送至 ${delivery.maskedTarget}`
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    busy.value = false
  }
}

async function submit(): Promise<void> {
  busy.value = true
  error.value = ''
  try {
    await changePassword(form)
    authStore.logoutLocal()
    await router.replace('/login')
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section class="page-section auxiliary-page">
    <div class="page-heading">
      <p class="eyebrow">
        Account security
      </p><h1>账号安全</h1><p>修改密码前需要完成身份验证；修改成功后请使用新密码重新登录。</p>
    </div>
    <form
      class="panel form-panel security-form"
      @submit.prevent="submit"
    >
      <label class="field"><span>当前密码</span><input
        v-model="form.oldPassword"
        type="password"
        autocomplete="current-password"
        maxlength="128"
      ></label>
      <label class="field"><span>新密码</span><input
        v-model="form.newPassword"
        type="password"
        autocomplete="new-password"
        maxlength="128"
      ></label>
      <label class="field"><span>确认新密码</span><input
        v-model="form.confirmPassword"
        type="password"
        autocomplete="new-password"
        maxlength="128"
      ></label>
      <div class="inline-compose">
        <label class="field"><span>验证码</span><input
          v-model="form.code"
          inputmode="numeric"
          maxlength="6"
        ></label>
        <button
          class="button button--secondary"
          type="button"
          :disabled="busy"
          @click="sendCode"
        >
          发送验证码
        </button>
      </div>
      <p
        v-if="localCode"
        class="notice notice--warning"
      >
        本地验证码：<strong>{{ localCode }}</strong>（仅本次页面内显示）
      </p>
      <p
        v-if="message"
        class="notice notice--success"
      >
        {{ message }}
      </p>
      <p
        v-if="error"
        class="notice notice--error"
      >
        {{ error }}
      </p>
      <button
        class="button button--primary"
        type="submit"
        :disabled="busy"
      >
        修改密码并退出
      </button>
    </form>
  </section>
</template>
