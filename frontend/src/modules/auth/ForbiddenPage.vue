<script setup lang="ts">
import { useRouter } from 'vue-router'
import { authStore } from '../../stores/authStore'

const router = useRouter()

async function signOut(): Promise<void> {
  authStore.logoutLocal()
  await router.replace('/login')
}
</script>

<template>
  <main class="state-page">
    <section class="state-card">
      <span class="state-code">403</span>
      <h1>当前账号无权访问</h1>
      <p>
        当前账号类型或实时权限不允许进入这个工作台。你可以返回自己的功能入口，或退出后切换账号。
      </p>
      <button
        class="button button--primary"
        type="button"
        @click="signOut"
      >
        切换账号
      </button>
    </section>
  </main>
</template>
