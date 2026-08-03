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
  <div class="workspace workspace--admin">
    <header class="workspace-header">
      <div class="workspace-header__inner">
        <RouterLink
          class="brand"
          to="/admin/dashboard"
        >
          <span class="brand-mark brand-mark--admin">研</span>
          <span>
            <strong>研途伴侣</strong>
            <small>Operations Console</small>
          </span>
        </RouterLink>

        <div class="account-menu">
          <span class="system-status"><i />系统运行中</span>
          <span class="account-menu__identity">
            <b>{{ authStore.state.session?.principal.username }}</b>
            <small>管理员</small>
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

    <div class="workspace-body workspace-body--wide">
      <aside class="workspace-sidebar workspace-sidebar--admin">
        <div class="workspace-sidebar__heading">
          <span class="workspace-sidebar__icon workspace-sidebar__icon--admin">管</span>
          <span>
            <strong>运营管理后台</strong>
            <small>平台审核与配置</small>
          </span>
        </div>
        <nav
          class="workspace-side-nav"
          aria-label="管理员工作台导航"
        >
          <p class="workspace-side-nav__group">
            运营中心
          </p>
          <RouterLink
            v-if="authStore.hasPermission('ADMIN_OPERATIONS_READ')"
            to="/admin/dashboard"
          >
            <span>⌂</span><b>运营总览</b><small>平台核心数据</small>
          </RouterLink>
          <RouterLink to="/admin/enterprise-reviews">
            <span>▣</span><b>企业审核</b><small>资质与资料审核</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('ADMIN_JOB_REVIEW')"
            to="/admin/job-reviews"
          >
            <span>▤</span><b>职位审核</b><small>发布内容管理</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('ADMIN_NOTIFICATION_MANAGE')"
            to="/admin/system-announcements"
          >
            <span>◇</span><b>系统公告</b><small>通知发布维护</small>
          </RouterLink>

          <p class="workspace-side-nav__group">
            系统管理
          </p>
          <RouterLink
            v-if="authStore.hasPermission('ADMIN_ACCOUNT_MANAGE')"
            to="/admin/users"
          >
            <span>○</span><b>求职者账号</b><small>用户状态管理</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('ADMIN_ACCOUNT_MANAGE')"
            to="/admin/accounts"
          >
            <span>◉</span><b>管理员账号</b><small>角色与权限</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('ADMIN_OPERATIONS_READ')"
            to="/admin/operation-logs"
          >
            <span>≡</span><b>操作记录</b><small>后台操作查询</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('ADMIN_AI_MANAGE')"
            to="/admin/knowledge"
          >
            <span>⌘</span><b>知识库</b><small>文档、向量与检索</small>
          </RouterLink>
          <RouterLink
            v-if="authStore.hasPermission('ADMIN_AI_MANAGE')"
            to="/admin/ai"
          >
            <span>✦</span><b>AI 配置</b><small>模型与提供商</small>
          </RouterLink>
        </nav>
        <div class="workspace-sidebar__footer">
          <span>Career Companion · 2026</span>
        </div>
      </aside>

      <main class="workspace-main workspace-main--wide">
        <RouterView />
      </main>
    </div>
  </div>
</template>
