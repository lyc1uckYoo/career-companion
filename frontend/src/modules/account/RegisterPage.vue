<script setup lang="ts">
import { reactive, ref } from 'vue'
import { getErrorMessage } from '../../services/httpClient'
import type { ContactType } from '../../types/accountAuxiliary'
import {
  registerApplicant,
  registerEnterprise,
  sendVerificationCode,
} from './accountAuxiliaryApi'

const kind = ref<'USER' | 'ENTERPRISE'>('USER')
const busy = ref(false)
const error = ref('')
const success = ref('')
const localCode = ref('')
const form = reactive({
  username: '',
  nickname: '',
  companyName: '',
  password: '',
  confirmPassword: '',
  contactType: 'PHONE' as ContactType,
  target: '',
  code: '',
})

async function sendCode(): Promise<void> {
  busy.value = true
  error.value = ''
  try {
    const delivery = await sendVerificationCode(
      'USER_REGISTER',
      form.contactType,
      form.target,
    )
    localCode.value = delivery.localCode ?? ''
    success.value = `验证码已发送至 ${delivery.maskedTarget}`
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    busy.value = false
  }
}

async function submit(): Promise<void> {
  busy.value = true
  error.value = ''
  success.value = ''
  try {
    if (kind.value === 'USER') {
      const created = await registerApplicant({
        username: form.username,
        nickname: form.nickname,
        password: form.password,
        confirmPassword: form.confirmPassword,
        contactType: form.contactType,
        target: form.target,
        code: form.code,
      })
      success.value = `求职者账号 ${created.username} 注册成功，可以登录。`
    } else {
      const created = await registerEnterprise({
        username: form.username,
        companyName: form.companyName,
        password: form.password,
        confirmPassword: form.confirmPassword,
      })
      success.value = `企业账号 ${created.username} 已创建，公司资料处于 ${created.companyReviewStatus}。`
    }
    form.password = ''
    form.confirmPassword = ''
    form.code = ''
    localCode.value = ''
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="auth-page">
    <section class="auth-card auth-card--wide">
      <p class="eyebrow">
        Create local account
      </p>
      <h1>注册真实本地账号</h1>
      <p class="intro">
        注册信息仅用于创建平台账号，我们会妥善保护你的账号和企业资料。
      </p>
      <div class="segmented">
        <button
          :class="{ active: kind === 'USER' }"
          type="button"
          @click="kind = 'USER'"
        >
          求职者
        </button>
        <button
          :class="{ active: kind === 'ENTERPRISE' }"
          type="button"
          @click="kind = 'ENTERPRISE'"
        >
          企业
        </button>
      </div>
      <form
        class="form-stack"
        @submit.prevent="submit"
      >
        <label class="field"><span>用户名</span><input
          v-model="form.username"
          maxlength="64"
          autocomplete="username"
        ></label>
        <label
          v-if="kind === 'USER'"
          class="field"
        ><span>显示名称</span><input
          v-model="form.nickname"
          maxlength="64"
        ></label>
        <label
          v-else
          class="field"
        ><span>公司名称</span><input
          v-model="form.companyName"
          maxlength="100"
        ></label>
        <label class="field"><span>密码</span><input
          v-model="form.password"
          type="password"
          maxlength="128"
          autocomplete="new-password"
        ></label>
        <label class="field"><span>确认密码</span><input
          v-model="form.confirmPassword"
          type="password"
          maxlength="128"
          autocomplete="new-password"
        ></label>
        <template v-if="kind === 'USER'">
          <label class="field"><span>联系方式</span><select v-model="form.contactType"><option value="PHONE">手机号</option><option value="EMAIL">邮箱</option></select><input
            v-model="form.target"
            :placeholder="form.contactType === 'PHONE' ? '13800138000' : 'name@example.com'"
          ></label>
          <div class="inline-compose">
            <label class="field"><span>验证码</span><input
              v-model="form.code"
              maxlength="6"
              inputmode="numeric"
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
            本地验证码：<strong>{{ localCode }}</strong>
          </p>
        </template>
        <p
          v-if="error"
          class="notice notice--error"
          role="alert"
        >
          {{ error }}
        </p>
        <p
          v-if="success"
          class="notice notice--success"
          role="status"
        >
          {{ success }}
        </p>
        <button
          class="button button--primary button--block"
          type="submit"
          :disabled="busy"
        >
          {{ busy ? '处理中…' : '创建账号' }}
        </button>
        <RouterLink
          class="button button--ghost button--block"
          to="/login"
        >
          返回登录
        </RouterLink>
      </form>
    </section>
  </main>
</template>
