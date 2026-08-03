<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { authStore } from '../../stores/authStore'

const route = useRoute()
const router = useRouter()

async function signOut(): Promise<void> {
  authStore.logoutLocal()
  await router.replace('/login')
}
</script>

<template>
  <div class="workspace workspace--applicant">
    <header class="workspace-header">
      <div class="workspace-header__inner">
        <RouterLink
          class="brand"
          to="/app/dashboard"
        >
          <span class="brand-mark">研</span>
          <span>
            <strong>研途伴侣</strong>
            <small>Graduate Career Hub</small>
          </span>
        </RouterLink>

        <div class="account-menu">
          <RouterLink
            class="workspace-header__link"
            to="/jobs"
          >
            职位大厅
          </RouterLink>
          <span class="account-menu__identity">
            <b>{{ authStore.state.session?.principal.username }}</b>
            <small>求职者</small>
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
          <span class="workspace-sidebar__icon">求</span>
          <span>
            <strong>个人空间</strong>
            <small>管理完整求职进程</small>
          </span>
        </div>

        <nav
          class="workspace-side-nav"
          aria-label="求职者工作台导航"
        >
          <p class="workspace-side-nav__group">
            求职管理
          </p>
          <RouterLink to="/app/dashboard">
            <span>⌂</span><b>求职总览</b><small>数据与待办</small>
          </RouterLink>
          <RouterLink to="/app/resumes">
            <span>▤</span><b>我的简历</b><small>编辑与诊断</small>
          </RouterLink>
          <RouterLink to="/app/applications">
            <span>↗</span><b>投递工作台</b><small>跟踪求职进度</small>
          </RouterLink>
          <RouterLink to="/app/application-recaps">
            <span>◫</span><b>求职复盘</b><small>回顾投递表现</small>
          </RouterLink>
          <RouterLink to="/app/collections">
            <span>☆</span><b>收藏与关注</b><small>职位和企业</small>
          </RouterLink>
          <RouterLink to="/app/interviews">
            <span>◷</span><b>我的面试</b><small>日程与结果</small>
          </RouterLink>

          <p class="workspace-side-nav__group">
            沟通与工具
          </p>
          <RouterLink to="/app/notifications">
            <span>◇</span><b>通知中心</b><small>系统与业务消息</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('CHAT_USE')"
            to="/app/chat"
          >
            <span>◌</span><b>招聘沟通</b><small>与企业实时联系</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('COMMUNITY_USE')"
            to="/app/community"
          >
            <span>◎</span><b>我的社区</b><small>内容与互动</small>
          </RouterLink>
          <p class="workspace-side-nav__group">
            账号设置
          </p>
          <RouterLink to="/app/profile">
            <span>○</span><b>本人资料</b><small>基本信息</small>
          </RouterLink>
          <RouterLink to="/app/security">
            <span>□</span><b>账号安全</b><small>密码与设备</small>
          </RouterLink>
          <RouterLink to="/app/preferences">
            <span>⚙</span><b>偏好设置</b><small>求职与通知偏好</small>
          </RouterLink>
        </nav>

        <div class="workspace-sidebar__footer">
          <RouterLink to="/community">
            社区大厅
          </RouterLink>
          <RouterLink to="/jobs">
            公开职位
          </RouterLink>
        </div>
      </aside>

      <main class="workspace-main">
        <RouterView :key="route.fullPath" />
      </main>
    </div>
  </div>
</template>
