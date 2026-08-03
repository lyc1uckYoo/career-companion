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
  <div class="workspace workspace--enterprise">
    <header class="workspace-header">
      <div class="workspace-header__inner">
        <RouterLink
          class="brand"
          to="/enterprise/dashboard"
        >
          <span class="brand-mark brand-mark--enterprise">研</span>
          <span>
            <strong>研途伴侣</strong>
            <small>Enterprise Center</small>
          </span>
        </RouterLink>

        <div class="account-menu">
          <RouterLink
            class="workspace-header__link"
            to="/"
          >
            返回公开站点
          </RouterLink>
          <span class="account-menu__identity">
            <b>{{ authStore.state.session?.principal.username }}</b>
            <small>企业账号</small>
          </span>
          <button
            class="button button--ghost button--small"
            type="button"
            @click="signOut"
          >
            退出
          </button>
        </div>
      </div>
    </header>

    <div class="workspace-body">
      <aside class="workspace-sidebar">
        <div class="workspace-sidebar__heading">
          <span class="workspace-sidebar__icon">企</span>
          <span>
            <strong>企业管理中心</strong>
            <small>招聘业务一站管理</small>
          </span>
        </div>
        <nav
          class="workspace-side-nav"
          aria-label="企业工作台导航"
        >
          <p class="workspace-side-nav__group">
            招聘管理
          </p>
          <RouterLink to="/enterprise/dashboard">
            <span>⌂</span><b>企业概览</b><small>经营与招聘数据</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('ENTERPRISE_JOB_MANAGE')"
            to="/enterprise/jobs"
          >
            <span>▤</span><b>职位管理</b><small>发布和维护职位</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('ENTERPRISE_JOB_MANAGE')"
            to="/enterprise/applications"
          >
            <span>◉</span><b>候选人管理</b><small>筛选真实投递</small>
          </RouterLink>
          <RouterLink to="/enterprise/interviews">
            <span>◷</span><b>面试管理</b><small>安排与记录结果</small>
          </RouterLink>

          <p class="workspace-side-nav__group">
            消息与资料
          </p>
          <RouterLink to="/enterprise/notifications">
            <span>◇</span><b>通知中心</b><small>系统与业务消息</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('CHAT_USE')"
            to="/enterprise/chat"
          >
            <span>◌</span><b>候选人沟通</b><small>实时招聘沟通</small>
          </RouterLink>
          <RouterLink to="/enterprise/profile">
            <span>▣</span><b>企业资料</b><small>资质与公开信息</small>
          </RouterLink>
          <RouterLink to="/enterprise/settings">
            <span>⚙</span><b>账号设置</b><small>安全与负责人</small>
          </RouterLink>
        </nav>
        <div class="workspace-sidebar__footer">
          <RouterLink to="/jobs">
            查看公开职位
          </RouterLink>
        </div>
      </aside>

      <main class="workspace-main">
        <RouterView />
      </main>
    </div>
  </div>
</template>
