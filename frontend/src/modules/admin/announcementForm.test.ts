import { describe, expect, it } from 'vitest'
import { normalizeAnnouncementForm } from './announcementForm'

describe('announcement form normalization', () => {
  it.each([
    [' ', '正文', false],
    ['a', '正文', false],
    ['ab', '正文', true],
    ['a'.repeat(100), '正文', true],
    ['a'.repeat(101), '正文', false],
    ['𠮷'.repeat(100), '正文', true],
    ['𠮷'.repeat(101), '正文', false],
  ])('validates trim-aware title boundary %#', (title, content, ok) => {
    expect(normalizeAnnouncementForm(title, content, 'ALL', '').ok).toBe(ok)
  })

  it.each([
    [' ', false],
    ['a', false],
    ['ab', true],
    ['𠮷'.repeat(1999), true],
    ['𠮷'.repeat(2000), true],
    ['𠮷'.repeat(2001), false],
  ])('validates content by Unicode code point %#', (content, ok) => {
    expect(normalizeAnnouncementForm('标题', content, 'ALL', '').ok).toBe(ok)
  })

  it('normalizes whitespace and the five audience target shapes', () => {
    for (const audienceType of ['USER_ALL', 'ENTERPRISE_ALL', 'ALL'] as const) {
      expect(
        normalizeAnnouncementForm(' 标题 ', ' 正文 ', audienceType, '99'),
      ).toEqual({
        ok: true,
        payload: {
          title: '标题',
          content: '正文',
          audienceType,
          targetPrincipalId: null,
        },
      })
    }
    expect(
      normalizeAnnouncementForm('标题', '正文', 'USER_ONE', ' 109001 '),
    ).toEqual({
      ok: true,
      payload: {
        title: '标题',
        content: '正文',
        audienceType: 'USER_ONE',
        targetPrincipalId: 109001,
      },
    })
    expect(
      normalizeAnnouncementForm(
        '标题',
        '正文',
        'ENTERPRISE_ONE',
        ' 209001 ',
      ),
    ).toEqual({
      ok: true,
      payload: {
        title: '标题',
        content: '正文',
        audienceType: 'ENTERPRISE_ONE',
        targetPrincipalId: 209001,
      },
    })
    expect(
      normalizeAnnouncementForm('标题', '正文', 'ENTERPRISE_ONE', '0').ok,
    ).toBe(false)
    expect(
      normalizeAnnouncementForm(
        '标题',
        '正文',
        'USER_ONE',
        '9007199254740993',
      ).ok,
    ).toBe(false)
  })
})
