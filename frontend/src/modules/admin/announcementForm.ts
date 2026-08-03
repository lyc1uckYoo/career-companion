import type {
  AnnouncementAudienceType,
  AnnouncementContentPayload,
} from '../../types/announcement'
import { codePointLength } from '../../utils/dateTime'

export type AnnouncementFormResult =
  | { ok: true; payload: AnnouncementContentPayload }
  | { ok: false; message: string }

export function normalizeAnnouncementForm(
  titleValue: string,
  contentValue: string,
  audienceType: AnnouncementAudienceType,
  targetValue: string,
): AnnouncementFormResult {
  const title = titleValue.trim()
  const content = contentValue.trim()
  const titleLength = codePointLength(title)
  const contentLength = codePointLength(content)
  if (titleLength < 2 || titleLength > 100) {
    return { ok: false, message: '公告标题需为 trim 后 2 至 100 个字符。' }
  }
  if (contentLength < 2 || contentLength > 2000) {
    return { ok: false, message: '公告正文需为 trim 后 2 至 2000 个字符。' }
  }
  const targeted =
    audienceType === 'USER_ONE' || audienceType === 'ENTERPRISE_ONE'
  const normalizedTarget = targetValue.trim()
  const parsedTarget = Number(normalizedTarget)
  if (
    targeted &&
    (
      !/^\d+$/.test(normalizedTarget) ||
      !Number.isSafeInteger(parsedTarget) ||
      parsedTarget <= 0
    )
  ) {
    return { ok: false, message: '定向受众必须填写有效的正整数主体 ID。' }
  }
  return {
    ok: true,
    payload: {
      title,
      content,
      audienceType,
      targetPrincipalId: targeted ? parsedTarget : null,
    },
  }
}
