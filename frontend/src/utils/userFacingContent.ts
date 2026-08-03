const demoTitleReplacements: Record<string, string> = {
  演示草稿公告: '秋招服务更新预告',
  演示已发布公告: '求职进度提醒',
  演示已撤回公告: '招聘服务维护通知',
}

const demoContentReplacements: Record<string, string> = {
  '仅用于验证草稿状态和 CREATE 审计事件。':
    '新一轮秋招服务调整正在准备中，确认后将统一发布。',
  '用于验证 USER 定向持久收件事实。':
    '你关注的求职进度有新变化，请及时登录平台查看。',
  '用于验证 ENTERPRISE 定向公告撤回。':
    '原定企业招聘服务维护计划已取消，当前功能可正常使用。',
}

export function userFacingTitle(value: string): string {
  return demoTitleReplacements[value] ?? value
}

export function userFacingContent(value: string): string {
  return demoContentReplacements[value] ?? value
}
