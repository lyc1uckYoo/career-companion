import { describe, expect, it } from 'vitest'
import { router } from '../../app/router'

describe('interview, notification and announcement route permissions', () => {
  it('keeps enterprise history readable while gating announcements explicitly', () => {
    const enterprise = router.options.routes.find(
      (route) => route.path === '/enterprise',
    )
    const enterpriseInterviews = enterprise?.children?.find(
      (route) => route.name === 'enterprise-interviews',
    )
    const enterpriseNotifications = enterprise?.children?.find(
      (route) => route.name === 'enterprise-notifications',
    )
    const admin = router.options.routes.find((route) => route.path === '/admin')
    const adminAnnouncements = admin?.children?.find(
      (route) => route.name === 'admin-system-announcements',
    )

    expect(enterpriseInterviews?.meta?.requiredPermissions).toBeUndefined()
    expect(enterpriseNotifications?.meta?.requiredPermissions).toBeUndefined()
    expect(adminAnnouncements?.meta?.requiredPermissions).toEqual([
      'ADMIN_NOTIFICATION_MANAGE',
    ])
  })
})
