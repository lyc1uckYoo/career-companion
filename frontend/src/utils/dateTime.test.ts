import { describe, expect, it } from 'vitest'
import {
  codePointLength,
  safeHttpUrl,
  toShanghaiDateTimeLocal,
  toShanghaiOffsetDateTime,
} from './dateTime'

describe('fixed Shanghai date-time and text utilities', () => {
  it('adds the fixed offset without trusting the browser time zone', () => {
    expect(toShanghaiOffsetDateTime('2026-07-29T10:30')).toBe(
      '2026-07-29T10:30:00+08:00',
    )
    expect(toShanghaiOffsetDateTime('2026-07-29T10:30:45')).toBe(
      '2026-07-29T10:30:45+08:00',
    )
    expect(toShanghaiOffsetDateTime('2026-02-30T10:30')).toBeUndefined()
    expect(toShanghaiDateTimeLocal('2026-07-29T02:30:45Z')).toBe(
      '2026-07-29T10:30:45',
    )
  })

  it('counts Unicode code points instead of UTF-16 code units', () => {
    expect('𠮷'.length).toBe(2)
    expect(codePointLength('𠮷')).toBe(1)
    expect(codePointLength('𠮷'.repeat(2000))).toBe(2000)
  })

  it('allows only complete absolute HTTP(S) locations', () => {
    expect(safeHttpUrl('https://meet.example.com/room')).toBe(
      'https://meet.example.com/room',
    )
    expect(safeHttpUrl('javascript:alert(1)')).toBeNull()
    expect(safeHttpUrl('会议室 A')).toBeNull()
  })
})
