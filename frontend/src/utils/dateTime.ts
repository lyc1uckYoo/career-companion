const LOCAL_DATE_TIME =
  /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?$/
const SHANGHAI_OFFSET_MILLISECONDS = 8 * 60 * 60 * 1000

export function toShanghaiOffsetDateTime(value: string): string | undefined {
  const normalized = value.trim()
  const match = LOCAL_DATE_TIME.exec(normalized)
  if (!match) return undefined
  const second = match[6] ?? '00'
  const wallClock = `${match[1]}-${match[2]}-${match[3]}T${match[4]}:${match[5]}:${second}`
  const instant = new Date(`${wallClock}+08:00`)
  if (Number.isNaN(instant.getTime())) return undefined
  const roundTrip = new Date(
    instant.getTime() + SHANGHAI_OFFSET_MILLISECONDS,
  )
    .toISOString()
    .slice(0, 19)
  return roundTrip === wallClock ? `${wallClock}+08:00` : undefined
}
export function toShanghaiDateTimeLocal(value: string): string {
  const instant = new Date(value)
  if (Number.isNaN(instant.getTime())) return ''
  return new Date(instant.getTime() + SHANGHAI_OFFSET_MILLISECONDS)
    .toISOString()
    .slice(0, 19)
}

export function formatShanghaiTime(value: string | null): string {
  if (!value) return '—'
  const instant = new Date(value)
  if (Number.isNaN(instant.getTime())) return value
  return new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(instant)
}

export function codePointLength(value: string): number {
  return Array.from(value).length
}

export function safeHttpUrl(value: string): string | null {
  try {
    const url = new URL(value)
    return url.protocol === 'http:' || url.protocol === 'https:'
      ? url.href
      : null
  } catch {
    return null
  }
}
