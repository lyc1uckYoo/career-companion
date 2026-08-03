import { describe, expect, it } from 'vitest'
import { router } from '../../app/router'
import { homeForPrincipal, safeRedirectForPrincipal } from './navigation'

describe('role-aware navigation', () => {
  it('selects a distinct legal home for each principal type', () => {
    expect(homeForPrincipal('USER')).toBe('/app/dashboard')
    expect(homeForPrincipal('ENTERPRISE')).toBe('/enterprise/dashboard')
    expect(homeForPrincipal('ADMIN')).toBe('/admin/dashboard')
  })

  it('accepts only redirects inside the authenticated principal workspace', () => {
    expect(safeRedirectForPrincipal('/app/resumes', 'USER')).toBe('/app/resumes')
    expect(safeRedirectForPrincipal('/jobs/99321', 'USER')).toBe('/jobs/99321')
    expect(safeRedirectForPrincipal('/companies/99311', 'USER'))
      .toBe('/companies/99311')
    expect(safeRedirectForPrincipal('/admin/enterprise-reviews', 'ENTERPRISE'))
      .toBe('/enterprise/dashboard')
    expect(safeRedirectForPrincipal('https://example.com', 'ADMIN'))
      .toBe('/admin/dashboard')
    expect(safeRedirectForPrincipal('//example.com', 'USER')).toBe('/app/dashboard')
  })

  it('declares principal and permission gates on enterprise and admin routes', () => {
    const enterprise = router.options.routes.find(
      (route) => route.path === '/enterprise',
    )
    const admin = router.options.routes.find((route) => route.path === '/admin')

    expect(enterprise?.meta?.allowedPrincipalTypes).toEqual(['ENTERPRISE'])
    expect(enterprise?.meta?.requiredPermissions).toEqual([
      'ENTERPRISE_PROFILE_MANAGE',
    ])
    expect(admin?.meta?.allowedPrincipalTypes).toEqual(['ADMIN'])
    expect(admin?.meta?.requiredPermissions).toEqual([
      'ADMIN_ENTERPRISE_REVIEW',
    ])

    const enterpriseJobs = enterprise?.children?.find(
      (route) => route.name === 'enterprise-jobs',
    )
    const enterpriseApplications = enterprise?.children?.find(
      (route) => route.name === 'enterprise-applications',
    )
    const applicantApplications = router.options.routes
      .find((route) => route.path === '/app')
      ?.children?.find((route) => route.name === 'applicant-applications')
    const adminJobs = admin?.children?.find(
      (route) => route.name === 'admin-job-reviews',
    )
    const publicJobs = router.options.routes.find(
      (route) => route.path === '/jobs',
    )

    expect(enterpriseJobs?.meta?.requiredPermissions).toEqual([
      'ENTERPRISE_JOB_MANAGE',
    ])
    expect(enterpriseJobs?.meta?.permissionFallback).toBe('enterprise-profile')
    expect(enterpriseApplications?.meta?.requiredPermissions).toEqual([
      'ENTERPRISE_JOB_MANAGE',
    ])
    expect(enterpriseApplications?.meta?.permissionFallback).toBe(
      'enterprise-profile',
    )
    expect(applicantApplications?.meta?.requiredPermissions).toBeUndefined()
    expect(adminJobs?.meta?.requiredPermissions).toEqual([
      'ADMIN_JOB_REVIEW',
    ])
    expect(publicJobs?.meta?.requiresAuth).toBeUndefined()
  })
})
