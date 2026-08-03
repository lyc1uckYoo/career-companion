import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import NanaAssistant from './NanaAssistant.vue'

const nanaApiMocks = vi.hoisted(() => ({
  streamNanaMessage: vi.fn(),
  cancelNanaTask: vi.fn(),
  listNanaConversations: vi.fn(),
  getNanaOpeningSuggestions: vi.fn(),
  getNanaConversationMessages: vi.fn(),
  deleteNanaConversation: vi.fn(),
}))

const authMocks = vi.hoisted(() => ({
  isAuthenticated: { value: true },
  hasPermission: vi.fn(() => true),
  state: {
    session: {
      principal: {
        principalType: 'USER',
      },
    },
  },
}))

const routerMocks = vi.hoisted(() => ({
  currentRoute: { value: { fullPath: '/jobs' } },
  push: vi.fn(),
}))

vi.mock('../stores/authStore', () => ({
  authStore: authMocks,
}))

vi.mock('../app/router', () => ({
  router: routerMocks,
}))

vi.mock('../modules/nana/nanaApi', () => nanaApiMocks)

describe('NanaAssistant', () => {
  beforeEach(() => {
    nanaApiMocks.streamNanaMessage.mockReset()
    nanaApiMocks.cancelNanaTask.mockReset()
    nanaApiMocks.listNanaConversations.mockReset()
    nanaApiMocks.getNanaOpeningSuggestions.mockReset()
    nanaApiMocks.getNanaConversationMessages.mockReset()
    nanaApiMocks.deleteNanaConversation.mockReset()
    nanaApiMocks.cancelNanaTask.mockResolvedValue(undefined)
    nanaApiMocks.listNanaConversations.mockResolvedValue([])
    nanaApiMocks.getNanaOpeningSuggestions.mockResolvedValue([])
    nanaApiMocks.deleteNanaConversation.mockResolvedValue(undefined)
    authMocks.isAuthenticated.value = true
    authMocks.hasPermission.mockReset()
    authMocks.hasPermission.mockReturnValue(true)
    routerMocks.currentRoute.value.fullPath = '/jobs'
    routerMocks.push.mockReset()
    routerMocks.push.mockResolvedValue(undefined)
    document.body.className = ''
  })

  it('keeps the drawer open and routes the page workspace to login', async () => {
    authMocks.isAuthenticated.value = false
    authMocks.hasPermission.mockReturnValue(false)
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })

    await wrapper.get('button[aria-label="和 NaNa 聊聊"]').trigger('click')
    await wrapper.get('.nana-promise__login').trigger('click')

    expect(routerMocks.push).toHaveBeenCalledWith({
      name: 'login',
      query: { redirect: '/jobs' },
    })
    expect(document.querySelector('[role="dialog"]')).not.toBeNull()
    expect(document.body.classList.contains('nana-drawer-open')).toBe(true)
    wrapper.unmount()
  })

  it('opens the conversation drawer with an enabled AI composer', async () => {
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })

    const launcher = wrapper.get('button[aria-label="和 NaNa 聊聊"]')
    expect(launcher.attributes('aria-expanded')).toBe('false')
    expect(launcher.attributes('style')).toContain('--nana-facing: -1')

    await launcher.trigger('click')

    expect(launcher.attributes('aria-expanded')).toBe('true')
    expect(document.body.classList.contains('nana-drawer-open')).toBe(true)
    expect(document.body.classList.contains('nana-drawer-right')).toBe(true)
    expect(document.querySelector('[role="dialog"]')).not.toBeNull()
    expect(document.querySelector('.nana-drawer-backdrop')).toBeNull()
    expect(
      document.querySelector<HTMLTextAreaElement>('#nana-message-input')?.disabled,
    ).toBe(false)
    expect(
      document.querySelector<HTMLButtonElement>('button[aria-label="发送消息"]')
        ?.disabled,
    ).toBe(true)

    const conversationBody =
      document.querySelector<HTMLElement>('.nana-drawer__body')
    expect(conversationBody).not.toBeNull()
    if (conversationBody) {
      conversationBody.scrollTop = 10
      conversationBody.dispatchEvent(
        new WheelEvent('wheel', {
          bubbles: true,
          cancelable: true,
          deltaY: 80,
        }),
      )
      expect(conversationBody.scrollTop).toBe(90)
    }
    wrapper.unmount()
  })

  it('runs an opening tool recommendation and renders next-step actions', async () => {
    nanaApiMocks.streamNanaMessage.mockImplementation(
      async (_payload, callbacks) => {
        callbacks.onToolCall({
          toolName: 'resume_diagnosis',
          summary: '正在读取并诊断你的简历',
          traceNodeId: 'resume-node',
          taskId: 'resume-task',
          traceId: 'resume-trace',
        })
        callbacks.onToolResult({
          toolName: 'resume_diagnosis',
          status: 'SUCCESS',
          summary: '已完成「Java 求职简历」的简历诊断',
          data: {
            resumeId: 42,
            resumeTitle: 'Java 求职简历',
            markdown: '## 综合评分\n\n82 分\n\n## 修改建议\n\n补充量化成果。',
            selectionRequired: false,
            options: [],
          },
          safeForModel: true,
          traceNodeId: 'resume-node',
          errorCode: null,
          taskId: 'resume-task',
          traceId: 'resume-trace',
        })
        callbacks.onContent({
          delta: '最优先补充项目成果数据。',
          taskId: 'resume-task',
          traceId: 'resume-trace',
        })
        callbacks.onSuggestions({
          items: [
            {
              id: 'edit-resume',
              label: '按建议修改简历',
              description: '打开刚刚诊断的简历',
              action: 'NAVIGATE',
              route: '/app/resumes/42/edit',
            },
          ],
          taskId: 'resume-task',
          traceId: 'resume-trace',
        })
        callbacks.onDone({
          conversationId: 'resume-conversation',
          messageId: 'resume-message',
          taskId: 'resume-task',
          traceId: 'resume-trace',
          finishReason: 'stop',
        })
      },
    )
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })

    await wrapper.get('button.nana-pet').trigger('click')
    expect(wrapper.text()).toContain('试试 NaNa 的能力')
    const diagnosisButton = wrapper
      .findAll('.nana-suggestions--opening button')
      .find((button) => button.text().includes('诊断我的简历'))
    expect(diagnosisButton).toBeDefined()
    await diagnosisButton?.trigger('click')

    await vi.waitFor(
      () => {
        expect(wrapper.text()).toContain('Java 求职简历')
        expect(wrapper.text()).toContain('补充量化成果')
        expect(wrapper.text()).toContain('按建议修改简历')
      },
      { timeout: 4_000 },
    )
    expect(nanaApiMocks.streamNanaMessage).toHaveBeenCalledWith(
      expect.objectContaining({
        message: '请诊断我的默认简历',
      }),
      expect.any(Object),
      expect.any(AbortSignal),
    )
    await wrapper.get('.nana-suggestions--followup button').trigger('click')
    expect(routerMocks.push).toHaveBeenCalledWith('/app/resumes/42/edit')
    wrapper.unmount()
  })

  it('closes the drawer with Escape and restores the page state', async () => {
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })

    await wrapper.get('button[aria-label="和 NaNa 聊聊"]').trigger('click')
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await wrapper.vm.$nextTick()

    expect(document.querySelector('[role="dialog"]')).toBeNull()
    expect(document.body.classList.contains('nana-drawer-open')).toBe(false)
    expect(
      wrapper
        .get('button[aria-label="和 NaNa 聊聊"]')
      .attributes('aria-expanded'),
    ).toBe('false')
    wrapper.unmount()
  })

  it('closes from the middle edge handle like a collapsible sidebar', async () => {
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })

    await wrapper.get('button[aria-label="和 NaNa 聊聊"]').trigger('click')
    await wrapper.get('button[aria-label="收起 NaNa 对话"]').trigger('click')
    await wrapper.vm.$nextTick()

    expect(document.querySelector('[role="dialog"]')).toBeNull()
    expect(document.body.classList.contains('nana-drawer-open')).toBe(false)
    wrapper.unmount()
  })

  it('snaps to the nearest edge, turns inward and opens from that side', async () => {
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })
    const launcher = wrapper.get('button[aria-label="和 NaNa 聊聊"]')

    Object.defineProperty(launcher.element, 'getBoundingClientRect', {
      value: () => ({
        top: 420,
        right: 1024,
        bottom: 608,
        left: 874,
        width: 150,
        height: 188,
        x: 874,
        y: 420,
        toJSON: () => ({}),
      }),
    })

    launcher.element.dispatchEvent(
      new MouseEvent('pointerdown', {
        bubbles: true,
        button: 0,
        clientX: 940,
        clientY: 500,
      }),
    )
    window.dispatchEvent(
      new MouseEvent('pointermove', {
        bubbles: true,
        clientX: 45,
        clientY: 300,
      }),
    )
    window.dispatchEvent(new MouseEvent('pointerup', { bubbles: true }))
    await wrapper.vm.$nextTick()
    await new Promise((resolve) => window.setTimeout(resolve, 40))

    expect(launcher.classes()).toContain('nana-pet--left')
    expect(launcher.attributes('style')).toContain('left: 0px')
    expect(launcher.attributes('style')).toContain('--nana-facing: 1')

    await new Promise((resolve) => window.setTimeout(resolve, 0))
    await launcher.trigger('click')

    expect(document.body.classList.contains('nana-drawer-left')).toBe(true)
    expect(document.querySelector('.nana-drawer--left')).not.toBeNull()
    wrapper.unmount()
  })

  it('renders streamed reasoning and answer in separate UI regions', async () => {
    nanaApiMocks.streamNanaMessage.mockImplementation(
      async (_payload, callbacks) => {
        callbacks.onStatus({
          stage: 'generating',
          description: 'NaNa 正在思考',
          taskId: 'task-1',
          traceId: 'trace-1',
        })
        callbacks.onReasoning({
          delta: '先梳理职业目标。',
          taskId: 'task-1',
          traceId: 'trace-1',
        })
        callbacks.onContent({
          delta: '建议先明确目标岗位。',
          taskId: 'task-1',
          traceId: 'trace-1',
        })
        callbacks.onDone({
          conversationId: 'conversation-1',
          messageId: 'message-1',
          taskId: 'task-1',
          traceId: 'trace-1',
          finishReason: 'stop',
        })
      },
    )
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })
    await wrapper.get('button[aria-label="和 NaNa 聊聊"]').trigger('click')
    await wrapper.get('#nana-message-input').setValue('我该如何规划方向？')
    await wrapper.get('button[aria-label="发送消息"]').trigger('click')
    await new Promise((resolve) => window.setTimeout(resolve, 0))

    expect(wrapper.text()).not.toContain('建议先明确目标岗位。')
    await vi.waitFor(
      () => {
        expect(wrapper.text()).toContain('先梳理职业目标。')
        expect(wrapper.text()).toContain('建议先明确目标岗位。')
      },
      { timeout: 2_000 },
    )
    expect(wrapper.text()).toContain('执行过程')
    expect(nanaApiMocks.streamNanaMessage).toHaveBeenCalledWith(
      expect.objectContaining({
        message: '我该如何规划方向？',
        deepThinking: true,
      }),
      expect.any(Object),
      expect.any(AbortSignal),
    )
    wrapper.unmount()
  })

  it('renders job search tool results and routes only the page workspace', async () => {
    const planningReasoning =
      '先理解用户的技能偏好，再区分必须条件与可选条件，然后查询真实职位。'
    let finishStream: (() => void) | undefined
    nanaApiMocks.streamNanaMessage.mockImplementation(
      async (_payload, callbacks) => {
        callbacks.onStatus({
          stage: 'generating',
          description: 'Planning',
          taskId: 'task-job-search',
          traceId: 'trace-job-search',
        })
        callbacks.onReasoning({
          delta: planningReasoning,
          taskId: 'task-job-search',
          traceId: 'trace-job-search',
        })
        callbacks.onToolCall({
          toolName: 'job_search',
          summary: 'Search visible jobs',
          traceNodeId: 'node-job-search',
          taskId: 'task-job-search',
          traceId: 'trace-job-search',
        })
        const emitToolResult = () => callbacks.onToolResult({
          toolName: 'job_search',
          status: 'SUCCESS',
          summary: 'Found one visible job',
          data: {
            filters: {
              keywords: 'Java',
              city: 'Hangzhou',
              preferredSkills: ['Java', 'Spring Boot'],
            },
            items: [
              {
                jobId: 31003,
                companyId: 21001,
                companyName: 'Career Companion',
                companyLogoUrl: null,
                title: 'Senior Java Engineer',
                employmentType: 'FULL_TIME',
                city: 'Hangzhou',
                salaryMin: 18000,
                salaryMax: 30000,
                salaryDescription: null,
                experienceLevel: 'THREE_TO_FIVE_YEARS',
                educationLevel: 'BACHELOR',
                tags: ['Java', 'Spring Boot'],
                descriptionExcerpt: 'Build reliable services.',
                urgent: false,
                publishedAt: '2026-07-28T02:00:00Z',
                expiresAt: '2026-08-28T02:00:00Z',
                matchScore: 94,
                matchReasons: [
                  '岗位方向匹配 Java',
                  '技能匹配 Java、Spring Boot',
                ],
                matchedSkills: ['Java', 'Spring Boot'],
                missingPreferredSkills: [],
              },
            ],
            page: 1,
            size: 5,
            total: 1,
            interpretation: {
              summary: '偏好技能采用任一命中召回，并按多字段相关度排序',
              hardConstraints: ['城市：Hangzhou'],
              preferences: ['偏好技能：Java、Spring Boot'],
              skillMode: 'ANY_PREFERENCE',
            },
            relaxation: {
              applied: false,
              details: [],
            },
          },
          safeForModel: true,
          traceNodeId: 'node-job-search',
          errorCode: null,
          taskId: 'task-job-search',
          traceId: 'trace-job-search',
        })
        await new Promise<void>((resolve) => {
          finishStream = () => {
            callbacks.onReasoning({
              delta: '再根据匹配原因比较结果。',
              taskId: 'task-job-search',
              traceId: 'trace-job-search',
            })
            emitToolResult()
            callbacks.onContent({
              delta: 'I found a matching role.',
              taskId: 'task-job-search',
              traceId: 'trace-job-search',
            })
            callbacks.onDone({
              conversationId: 'conversation-job-search',
              messageId: 'message-job-search',
              taskId: 'task-job-search',
              traceId: 'trace-job-search',
              finishReason: 'stop',
            })
            resolve()
          }
        })
      },
    )
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })
    await wrapper.get('button.nana-pet').trigger('click')
    await wrapper.get('#nana-message-input').setValue('Find Java jobs')
    await wrapper.get('.nana-composer__field button').trigger('click')

    expect(wrapper.findAll('.nana-job-card')).toHaveLength(0)
    await vi.waitFor(
      () => {
        expect(wrapper.text()).toContain(planningReasoning)
      },
      { timeout: 4_000 },
    )
    expect(wrapper.findAll('.nana-job-card')).toHaveLength(0)
    finishStream?.()
    await vi.waitFor(
      () => {
        expect(wrapper.text()).toContain('再根据匹配原因比较结果。')
        expect(wrapper.findAll('.nana-job-card')).toHaveLength(1)
      },
      { timeout: 4_000 },
    )
    expect(wrapper.get('.nana-job-card').text()).toContain(
      'Senior Java Engineer',
    )
    expect(wrapper.get('.nana-job-card').text()).toContain('匹配 94')
    await wrapper.get('.nana-job-card').trigger('click')

    expect(routerMocks.push).toHaveBeenCalledWith({
      name: 'public-job-detail',
      params: { jobId: 31003 },
    })
    expect(document.querySelector('[role="dialog"]')).not.toBeNull()
    expect(document.body.classList.contains('nana-drawer-open')).toBe(true)
    await vi.waitFor(
      () => {
        expect(wrapper.text()).toContain('I found a matching role.')
      },
      { timeout: 4_000 },
    )
    wrapper.unmount()
  })

  it('reveals large reasoning chunks with an independent steady cadence', async () => {
    const reasoning =
      'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789'
    let finishStream: (() => void) | undefined
    nanaApiMocks.streamNanaMessage.mockImplementation(
      async (_payload, callbacks) => {
        callbacks.onStatus({
          stage: 'generating',
          description: 'NaNa 正在思考',
          taskId: 'task-reasoning',
          traceId: 'trace-reasoning',
        })
        callbacks.onReasoning({
          delta: reasoning,
          taskId: 'task-reasoning',
          traceId: 'trace-reasoning',
        })
        await new Promise<void>((resolve) => {
          finishStream = () => {
            callbacks.onDone({
              conversationId: 'conversation-reasoning',
              messageId: 'message-reasoning',
              taskId: 'task-reasoning',
              traceId: 'trace-reasoning',
              finishReason: 'stop',
            })
            resolve()
          }
        })
      },
    )
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })
    await wrapper.get('button[aria-label="和 NaNa 聊聊"]').trigger('click')
    await wrapper.get('#nana-message-input').setValue('测试思考流节拍')
    await wrapper.get('button[aria-label="发送消息"]').trigger('click')

    await vi.waitFor(() => {
      expect(wrapper.text()).toContain('ABC')
    })
    expect(wrapper.text()).not.toContain(reasoning)

    finishStream?.()
    await vi.waitFor(
      () => {
        expect(wrapper.text()).toContain(reasoning)
      },
      { timeout: 3_000 },
    )
    wrapper.unmount()
  })

  it('restores the latest durable conversation and can start a clean chat', async () => {
    nanaApiMocks.listNanaConversations.mockResolvedValue([
      {
        conversationId: 'caad1fdf-be4e-4b0e-855b-a7d703bdb2e8',
        title: 'Java 后端规划',
        lastMessagePreview: '建议先明确目标岗位',
        createdAt: '2026-07-29T01:00:00Z',
        updatedAt: '2026-07-29T01:02:00Z',
        lastMessageAt: '2026-07-29T01:02:00Z',
      },
    ])
    nanaApiMocks.getNanaConversationMessages.mockResolvedValue({
      conversationId: 'caad1fdf-be4e-4b0e-855b-a7d703bdb2e8',
      title: 'Java 后端规划',
      items: [
        {
          messageId: '82bd95df-f522-423b-bdb5-dc7529c6425d',
          role: 'assistant',
          content: '建议先明确目标岗位。',
          reasoning: '先梳理职业目标。',
          status: 'COMPLETE',
          traceId: 'trace-1',
          workflow: {
            workflowId: 'workflow-1',
            status: 'COMPLETED',
            revision: 1,
            goal: 'Recommend Java backend roles',
            constraints: [
              {
                name: 'city',
                value: 'unlimited',
                source: 'user',
              },
            ],
            steps: [
              {
                stepId: 'step-1',
                revision: 1,
                stepKey: 'search-jobs',
                ordinal: 1,
                title: 'Search matching jobs',
                action: 'TOOL',
                toolName: 'job_search',
                successCriteria: 'At least one relevant opening is returned',
                status: 'SUCCEEDED',
                attempt: 1,
                traceNodeId: 'job-node',
                resultSummary: 'Found matching jobs',
                errorCode: null,
              },
            ],
            failureCode: null,
          },
          createdAt: '2026-07-29T01:02:00Z',
          updatedAt: '2026-07-29T01:02:00Z',
        },
      ],
    })
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })

    await wrapper.get('button[aria-label="和 NaNa 聊聊"]').trigger('click')
    await vi.waitFor(() => {
      expect(wrapper.text()).toContain('建议先明确目标岗位。')
      expect(wrapper.text()).toContain('先梳理职业目标。')
      expect(wrapper.text()).toContain('Java 后端规划')
    })

    expect(wrapper.text()).toContain('Recommend Java backend roles')
    expect(wrapper.text()).toContain('Search matching jobs')
    expect(wrapper.find('.nana-message__process li.is-complete').exists()).toBe(
      true,
    )

    await wrapper.get('.nana-conversation-bar__new').trigger('click')
    expect(wrapper.text()).not.toContain('建议先明确目标岗位。')
    expect(wrapper.text()).toContain('新对话')
    wrapper.unmount()
  })

  it('keeps the conversation pinned while buffered content is revealed', async () => {
    let virtualScrollHeight = 320
    nanaApiMocks.streamNanaMessage.mockImplementation(
      async (_payload, callbacks) => {
        callbacks.onStatus({
          stage: 'generating',
          description: 'NaNa 正在思考',
          taskId: 'task-scroll',
          traceId: 'trace-scroll',
        })
        virtualScrollHeight = 960
        callbacks.onContent({
          delta: '这是一段需要平滑显示并持续跟随到底部的回答。',
          taskId: 'task-scroll',
          traceId: 'trace-scroll',
        })
        callbacks.onDone({
          conversationId: 'conversation-scroll',
          messageId: 'message-scroll',
          taskId: 'task-scroll',
          traceId: 'trace-scroll',
          finishReason: 'stop',
        })
      },
    )
    const wrapper = mount(NanaAssistant, {
      attachTo: document.body,
    })
    await wrapper.get('button[aria-label="和 NaNa 聊聊"]').trigger('click')
    const body = wrapper.get('.nana-drawer__body')
      .element as HTMLElement
    Object.defineProperty(body, 'clientHeight', {
      configurable: true,
      value: 320,
    })
    Object.defineProperty(body, 'scrollHeight', {
      configurable: true,
      get: () => virtualScrollHeight,
    })

    await wrapper.get('#nana-message-input').setValue('测试自动跟随')
    await wrapper.get('button[aria-label="发送消息"]').trigger('click')

    await vi.waitFor(
      () => {
        expect(body.scrollTop).toBe(960)
      },
      { timeout: 2_000 },
    )
    wrapper.unmount()
  })
})
