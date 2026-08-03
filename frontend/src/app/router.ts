import { createRouter, createWebHistory } from 'vue-router'
import { authStore } from '../stores/authStore'
import type { PrincipalType } from '../types/auth'
import { homeForPrincipal } from '../modules/auth/navigation'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    allowedPrincipalTypes?: PrincipalType[]
    requiredPermissions?: string[]
    permissionFallback?: 'enterprise-profile'
  }
}

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: () => import('../modules/jobs/PublicJobShell.vue'),
      children: [
        {
          path: '',
          name: 'public-home',
          component: () => import('../modules/portal/PublicHomePage.vue'),
        },
        {
          path: 'jobs',
          name: 'public-jobs',
          component: () => import('../modules/jobs/PublicJobListPage.vue'),
        },
        {
          path: 'jobs/:jobId',
          name: 'public-job-detail',
          component: () => import('../modules/jobs/PublicJobDetailPage.vue'),
        },
        {
          path: 'companies',
          name: 'public-companies',
          component: () => import('../modules/portal/PublicCompanyListPage.vue'),
        },
        {
          path: 'companies/:companyId',
          name: 'public-company-detail',
          component: () => import('../modules/portal/PublicCompanyDetailPage.vue'),
        },
        {
          path: 'community',
          name: 'community',
          component: () => import('../modules/community/CommunityListPage.vue'),
        },
        {
          path: 'community/posts/:postId',
          name: 'community-post-detail',
          component: () => import('../modules/community/CommunityDetailPage.vue'),
        },
        {
          path: 'about',
          name: 'about',
          component: () => import('../modules/portal/StaticInfoPage.vue'),
          props: { title: '关于我们', description: 'Career Companion 连接求职者、简历、企业与招聘流程。' },
        },
        {
          path: 'privacy',
          name: 'privacy',
          component: () => import('../modules/portal/StaticInfoPage.vue'),
          props: { title: '隐私说明', description: '平台仅在实现求职与招聘流程所需范围内处理账户和简历数据。' },
        },
        {
          path: 'terms',
          name: 'terms',
          component: () => import('../modules/portal/StaticInfoPage.vue'),
          props: { title: '服务条款', description: '使用平台时，请确保提交的企业、职位与个人材料真实、合法。' },
        },
      ],
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('../modules/auth/LoginPage.vue'),
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('../modules/account/RegisterPage.vue'),
    },
    {
      path: '/forgot-password',
      name: 'forgot-password',
      component: () => import('../modules/account/ForgotPasswordPage.vue'),
    },
    {
      path: '/forbidden',
      name: 'forbidden',
      component: () => import('../modules/auth/ForbiddenPage.vue'),
    },
    {
      path: '/app',
      component: () => import('../modules/applicant/ApplicantShell.vue'),
      meta: {
        requiresAuth: true,
        allowedPrincipalTypes: ['USER'],
        requiredPermissions: ['APPLICANT_SELF_MANAGE'],
      },
      children: [
        {
          path: '',
          redirect: '/app/dashboard',
        },
        {
          path: 'dashboard',
          name: 'applicant-dashboard',
          component: () => import('../modules/account/ApplicantDashboardPage.vue'),
        },
        {
          path: 'profile',
          name: 'applicant-profile',
          component: () => import('../modules/applicant/ApplicantProfilePage.vue'),
        },
        {
          path: 'resumes',
          name: 'resume-list',
          component: () => import('../modules/resume/ResumeListPage.vue'),
        },
        {
          path: 'collections',
          name: 'applicant-collections',
          component: () =>
            import('../modules/portal/ApplicantCollectionsPage.vue'),
        },
        {
          path: 'resumes/new',
          name: 'resume-create',
          component: () => import('../modules/resume/ResumeEditorPage.vue'),
        },
        {
          path: 'resumes/:resumeId/edit',
          name: 'resume-edit',
          component: () => import('../modules/resume/ResumeEditorPage.vue'),
        },
        {
          path: 'resumes/:resumeId/preview',
          name: 'resume-preview',
          component: () => import('../modules/resume/ResumePreviewPage.vue'),
        },
        {
          path: 'applications',
          name: 'applicant-applications',
          component: () =>
            import(
              '../modules/applications/ApplicantApplicationListPage.vue'
            ),
        },
        {
          path: 'applications/:applicationId',
          name: 'applicant-application-detail',
          component: () =>
            import(
              '../modules/applications/ApplicantApplicationDetailPage.vue'
            ),
        },
        {
          path: 'application-recaps',
          name: 'application-recaps',
          component: () => import('../modules/account/ApplicationRecapPage.vue'),
        },
        {
          path: 'security',
          name: 'applicant-security',
          component: () => import('../modules/account/ApplicantSecurityPage.vue'),
        },
        {
          path: 'preferences',
          name: 'applicant-preferences',
          component: () => import('../modules/account/ApplicantPreferencesPage.vue'),
        },
        {
          path: 'interviews',
          name: 'applicant-interviews',
          component: () =>
            import('../modules/interviews/ApplicantInterviewListPage.vue'),
        },
        {
          path: 'interviews/:interviewId',
          name: 'applicant-interview-detail',
          component: () =>
            import('../modules/interviews/ApplicantInterviewDetailPage.vue'),
        },
        {
          path: 'notifications',
          name: 'applicant-notifications',
          component: () =>
            import('../modules/notifications/NotificationListPage.vue'),
          props: { surface: 'applicant' },
        },
        {
          path: 'notifications/:notificationId',
          name: 'applicant-notification-detail',
          component: () =>
            import('../modules/notifications/NotificationDetailPage.vue'),
          props: { surface: 'applicant' },
        },
        {
          path: 'chat',
          name: 'applicant-chat',
          component: () => import('../modules/chat/ChatPage.vue'),
          meta: { requiredPermissions: ['CHAT_USE'] },
        },
        {
          path: 'community',
          name: 'applicant-community',
          component: () => import('../modules/community/CommunityCenterPage.vue'),
          meta: { requiredPermissions: ['COMMUNITY_USE'] },
        },
        {
          path: 'community/new',
          name: 'applicant-community-create',
          component: () => import('../modules/community/CommunityEditorPage.vue'),
          meta: { requiredPermissions: ['COMMUNITY_USE'] },
        },
        {
          path: 'community/:postId/edit',
          name: 'applicant-community-edit',
          component: () => import('../modules/community/CommunityEditorPage.vue'),
          meta: { requiredPermissions: ['COMMUNITY_USE'] },
        },
      ],
    },
    {
      path: '/enterprise',
      component: () => import('../modules/enterprise/EnterpriseShell.vue'),
      meta: {
        requiresAuth: true,
        allowedPrincipalTypes: ['ENTERPRISE'],
        requiredPermissions: ['ENTERPRISE_PROFILE_MANAGE'],
      },
      children: [
        {
          path: '',
          redirect: '/enterprise/dashboard',
        },
        {
          path: 'dashboard',
          name: 'enterprise-dashboard',
          component: () => import('../modules/account/EnterpriseDashboardPage.vue'),
        },
        {
          path: 'profile',
          name: 'enterprise-profile',
          component: () =>
            import('../modules/enterprise/EnterpriseProfilePage.vue'),
        },
        {
          path: 'jobs',
          name: 'enterprise-jobs',
          component: () =>
            import('../modules/enterprise/EnterpriseJobListPage.vue'),
          meta: {
            requiredPermissions: ['ENTERPRISE_JOB_MANAGE'],
            permissionFallback: 'enterprise-profile',
          },
        },
        {
          path: 'jobs/new',
          name: 'enterprise-job-create',
          component: () =>
            import('../modules/enterprise/EnterpriseJobEditorPage.vue'),
          meta: {
            requiredPermissions: ['ENTERPRISE_JOB_MANAGE'],
            permissionFallback: 'enterprise-profile',
          },
        },
        {
          path: 'jobs/:jobId',
          name: 'enterprise-job-detail',
          component: () =>
            import('../modules/enterprise/EnterpriseJobEditorPage.vue'),
          meta: {
            requiredPermissions: ['ENTERPRISE_JOB_MANAGE'],
            permissionFallback: 'enterprise-profile',
          },
        },
        {
          path: 'applications',
          name: 'enterprise-applications',
          component: () =>
            import(
              '../modules/applications/EnterpriseApplicationListPage.vue'
            ),
          meta: {
            requiredPermissions: ['ENTERPRISE_JOB_MANAGE'],
            permissionFallback: 'enterprise-profile',
          },
        },
        {
          path: 'applications/:applicationId',
          name: 'enterprise-application-detail',
          component: () =>
            import(
              '../modules/applications/EnterpriseApplicationDetailPage.vue'
            ),
          meta: {
            requiredPermissions: ['ENTERPRISE_JOB_MANAGE'],
            permissionFallback: 'enterprise-profile',
          },
        },
        {
          path: 'interviews',
          name: 'enterprise-interviews',
          component: () =>
            import('../modules/interviews/EnterpriseInterviewListPage.vue'),
        },
        {
          path: 'interviews/:interviewId',
          name: 'enterprise-interview-detail',
          component: () =>
            import('../modules/interviews/EnterpriseInterviewDetailPage.vue'),
        },
        {
          path: 'notifications',
          name: 'enterprise-notifications',
          component: () =>
            import('../modules/notifications/NotificationListPage.vue'),
          props: { surface: 'enterprise' },
        },
        {
          path: 'notifications/:notificationId',
          name: 'enterprise-notification-detail',
          component: () =>
            import('../modules/notifications/NotificationDetailPage.vue'),
          props: { surface: 'enterprise' },
        },
        {
          path: 'chat',
          name: 'enterprise-chat',
          component: () => import('../modules/chat/ChatPage.vue'),
          meta: { requiredPermissions: ['CHAT_USE'] },
        },
        {
          path: 'settings',
          name: 'enterprise-settings',
          component: () => import('../modules/account/EnterpriseSettingsPage.vue'),
        },
      ],
    },
    {
      path: '/admin',
      component: () => import('../modules/admin/AdminShell.vue'),
      meta: {
        requiresAuth: true,
        allowedPrincipalTypes: ['ADMIN'],
        requiredPermissions: ['ADMIN_ENTERPRISE_REVIEW'],
      },
      children: [
        {
          path: '',
          redirect: '/admin/dashboard',
        },
        {
          path: 'dashboard',
          name: 'admin-dashboard',
          component: () => import('../modules/account/AdminDashboardPage.vue'),
          meta: { requiredPermissions: ['ADMIN_OPERATIONS_READ'] },
        },
        {
          path: 'enterprise-reviews',
          name: 'admin-enterprise-reviews',
          component: () =>
            import('../modules/admin/AdminEnterpriseReviewPage.vue'),
        },
        {
          path: 'job-reviews',
          name: 'admin-job-reviews',
          component: () =>
            import('../modules/admin/AdminJobReviewPage.vue'),
          meta: {
            requiredPermissions: ['ADMIN_JOB_REVIEW'],
          },
        },
        {
          path: 'system-announcements',
          name: 'admin-system-announcements',
          component: () =>
            import('../modules/admin/AdminAnnouncementListPage.vue'),
          meta: {
            requiredPermissions: ['ADMIN_NOTIFICATION_MANAGE'],
          },
        },
        {
          path: 'system-announcements/new',
          name: 'admin-system-announcement-create',
          component: () =>
            import('../modules/admin/AdminAnnouncementCreatePage.vue'),
          meta: {
            requiredPermissions: ['ADMIN_NOTIFICATION_MANAGE'],
          },
        },
        {
          path: 'system-announcements/:announcementId',
          name: 'admin-system-announcement-detail',
          component: () =>
            import('../modules/admin/AdminAnnouncementDetailPage.vue'),
          meta: {
            requiredPermissions: ['ADMIN_NOTIFICATION_MANAGE'],
          },
        },
        {
          path: 'users',
          name: 'admin-users',
          component: () => import('../modules/account/AdminUsersPage.vue'),
          meta: { requiredPermissions: ['ADMIN_ACCOUNT_MANAGE'] },
        },
        {
          path: 'accounts',
          name: 'admin-accounts',
          component: () => import('../modules/account/AdminAccountsPage.vue'),
          meta: { requiredPermissions: ['ADMIN_ACCOUNT_MANAGE'] },
        },
        {
          path: 'operation-logs',
          name: 'admin-operation-logs',
          component: () => import('../modules/account/AdminOperationLogsPage.vue'),
          meta: { requiredPermissions: ['ADMIN_OPERATIONS_READ'] },
        },
        {
          path: 'knowledge',
          name: 'admin-knowledge',
          component: () =>
            import('../modules/knowledge/AdminKnowledgePage.vue'),
          meta: { requiredPermissions: ['ADMIN_AI_MANAGE'] },
        },
        {
          path: 'ai',
          name: 'admin-ai',
          component: () => import('../modules/ai/AdminAiConfigPage.vue'),
          meta: { requiredPermissions: ['ADMIN_AI_MANAGE'] },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('../modules/auth/NotFoundPage.vue'),
    },
  ],
})

router.beforeEach(async (to) => {
  await authStore.initialize()

  if (to.name === 'login' && authStore.isAuthenticated.value) {
    const principal = authStore.state.session?.principal
    return principal ? homeForPrincipal(principal.principalType) : true
  }
  if (!to.meta.requiresAuth) {
    return true
  }
  if (!authStore.isAuthenticated.value || !authStore.state.session) {
    return {
      name: 'login',
      query: { redirect: to.fullPath },
    }
  }

  const principalType = authStore.state.session.principal.principalType
  if (
    to.meta.allowedPrincipalTypes?.length &&
    !to.meta.allowedPrincipalTypes.includes(principalType)
  ) {
    return { name: 'forbidden' }
  }
  if (
    to.meta.requiredPermissions?.some(
      (permission) => !authStore.hasPermission(permission),
    )
  ) {
    if (to.meta.permissionFallback === 'enterprise-profile') {
      return { name: 'enterprise-profile' }
    }
    return { name: 'forbidden' }
  }
  return true
})
