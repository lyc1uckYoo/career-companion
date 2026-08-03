<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { authStore } from '../../stores/authStore'
import { homeForPrincipal } from '../auth/navigation'

const route = useRoute()
const workspaceLink = computed(() => {
  const principal = authStore.state.session?.principal
  return principal ? homeForPrincipal(principal.principalType) : '/login'
})
const workspaceLabel = computed(() =>
  authStore.state.session ? '返回工作台' : '登录',
)
</script>

<template>
  <div class="workspace workspace--public">
    <header class="workspace-header">
      <RouterLink
        class="brand"
        to="/"
      >
        <span class="brand-mark brand-mark--public">研</span>
        <span>
          <strong>研途伴侣</strong>
          <small>Graduate Career Hub</small>
        </span>
      </RouterLink>

      <nav
        class="workspace-nav"
        aria-label="公开站点导航"
      >
        <RouterLink to="/">
          首页
        </RouterLink>
        <RouterLink to="/jobs">
          职位大厅
        </RouterLink>
        <RouterLink to="/companies">
          企业大厅
        </RouterLink>
        <RouterLink to="/community">
          社区交流
        </RouterLink>
      </nav>

      <div class="account-menu">
        <span v-if="authStore.state.session">
          {{ authStore.state.session.principal.username }}
        </span>
        <RouterLink
          class="button button--ghost button--small"
          :to="workspaceLink"
        >
          {{ workspaceLabel }}
        </RouterLink>
      </div>
    </header>

    <main class="workspace-main workspace-main--wide">
      <RouterView :key="route.fullPath" />
    </main>
    <footer class="public-footer">
      <span>© 2026 Career Companion</span>
      <nav aria-label="公开信息">
        <RouterLink to="/about">
          关于我们
        </RouterLink>
        <RouterLink to="/privacy">
          隐私说明
        </RouterLink>
        <RouterLink to="/terms">
          服务条款
        </RouterLink>
      </nav>
    </footer>
  </div>
</template>
