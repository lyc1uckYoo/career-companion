<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getErrorMessage } from '../../services/httpClient'
import { authStore } from '../../stores/authStore'
import type { LoginRequest, PrincipalType } from '../../types/auth'
import { safeRedirectForPrincipal } from './navigation'

const route = useRoute()
const router = useRouter()
const submitting = ref(false)
const errorMessage = ref('')
const form = reactive<LoginRequest>({
  principalType: 'USER',
  username: 'demo',
  password: 'LocalDemo123!',
})

const principalOptions: Array<{ value: PrincipalType; label: string }> = [
  { value: 'USER', label: '求职者' },
  { value: 'ENTERPRISE', label: '企业' },
  { value: 'ADMIN', label: '管理员' },
]

async function submit(): Promise<void> {
  if (!form.username.trim() || !form.password) {
    errorMessage.value = '请输入用户名和密码。'
    return
  }

  submitting.value = true
  errorMessage.value = ''
  try {
    await authStore.login({
      principalType: form.principalType,
      username: form.username.trim(),
      password: form.password,
    })
    const principalType =
      authStore.state.session?.principal.principalType ?? form.principalType
    await router.replace(
      safeRedirectForPrincipal(route.query.redirect, principalType),
    )
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="auth-page">
    <section
      class="auth-card"
      aria-labelledby="login-title"
    >
      <p class="eyebrow">
        Career Companion
      </p>
      <h1 id="login-title">
        登录本地工作台
      </h1>
      <p class="intro">
        使用统一身份进入求职者、企业或管理员工作台。演示账号已预填，可直接验证本地闭环。
      </p>

      <form
        class="form-stack"
        @submit.prevent="submit"
      >
        <label class="field">
          <span>账号类型</span>
          <select
            v-model="form.principalType"
            :disabled="submitting"
          >
            <option
              v-for="option in principalOptions"
              :key="option.value"
              :value="option.value"
            >
              {{ option.label }}
            </option>
          </select>
        </label>

        <label class="field">
          <span>用户名</span>
          <input
            v-model="form.username"
            name="username"
            autocomplete="username"
            maxlength="64"
            :disabled="submitting"
          >
        </label>

        <label class="field">
          <span>密码</span>
          <input
            v-model="form.password"
            name="password"
            type="password"
            autocomplete="current-password"
            maxlength="128"
            :disabled="submitting"
          >
        </label>

        <div
          v-if="errorMessage"
          class="notice notice--error"
          role="alert"
        >
          {{ errorMessage }}
        </div>

        <button
          class="button button--primary button--block"
          type="submit"
          :disabled="submitting"
        >
          {{ submitting ? '正在登录…' : '登录' }}
        </button>
        <div class="auth-links">
          <RouterLink to="/register">
            注册本地账号
          </RouterLink>
          <RouterLink to="/forgot-password">
            忘记密码
          </RouterLink>
        </div>
      </form>
    </section>
  </main>
</template>
