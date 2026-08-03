import { beforeEach, describe, expect, it, vi } from 'vitest'
import { authenticatedFetch } from '../../services/httpClient'
import {
  cancelNanaTask,
  deleteNanaConversation,
  getNanaOpeningSuggestions,
  getNanaConversationMessages,
  listNanaConversations,
  streamNanaMessage,
  type NanaStreamCallbacks,
} from './nanaApi'
import { SseTelemetry } from './sseTelemetry'

vi.mock('../../services/httpClient', () => ({
  authenticatedFetch: vi.fn(),
}))

const fetchMock = vi.mocked(authenticatedFetch)

function callbacks(): NanaStreamCallbacks {
  return {
    onStatus: vi.fn(),
    onPlan: vi.fn(),
    onPlanStep: vi.fn(),
    onPlanRevision: vi.fn(),
    onReasoning: vi.fn(),
    onContent: vi.fn(),
    onToolCall: vi.fn(),
    onToolResult: vi.fn(),
    onSuggestions: vi.fn(),
    onDone: vi.fn(),
    onError: vi.fn(),
  }
}

describe('nanaApi', () => {
  beforeEach(() => {
    fetchMock.mockReset()
  })

  it('parses fragmented reasoning, tool and content SSE events', async () => {
    const encoder = new TextEncoder()
    const chunks = [
      'event: status\ndata: {"stage":"generating","description":"思考中","taskId":"t1",',
      '"traceId":"r1"}\r',
      '\n\r\nevent: plan\r\ndata: {"workflowId":"w1","status":"RUNNING","revision":1,"goal":"推荐岗位","constraints":[],"steps":[],"taskId":"t1","traceId":"r1"}\r\n\r\n',
      'event: plan_step\ndata: {"workflowId":"w1","revision":1,"step":{"stepId":"s1","revision":1,"stepKey":"search","ordinal":1,"title":"查询岗位","action":"TOOL","toolName":"job_search","successCriteria":"返回真实岗位","status":"RUNNING","attempt":1},"taskId":"t1","traceId":"r1"}\n\n',
      '\n\r\nevent: reasoning\r\ndata: {"delta":"分析","taskId":"t1","traceId":"r1"}\r\n\r\n',
      'event: tool_call\ndata: {"toolName":"job_search","summary":"查询职位","taskId":"t1","traceId":"r1"}\n\n',
      'event: tool_result\ndata: {"toolName":"job_search","status":"SUCCESS","summary":"找到职位","data":{"filters":{"city":"Hangzhou"},"items":[{"jobId":31003}],"page":1,"size":5,"total":1},"safeForModel":true,"traceNodeId":"node-1","taskId":"t1","traceId":"r1"}\n\n',
      'event: content\ndata: {"delta":"回答","taskId":"t1","traceId":"r1"}\n\n',
      'event: suggestions\ndata: {"items":[{"id":"diagnose-resume","label":"诊断简历","description":"读取默认简历","action":"SEND_MESSAGE","prompt":"诊断我的简历","route":null}],"taskId":"t1","traceId":"r1"}\n\n',
      'event: done\ndata: {"conversationId":"c1","messageId":"m1","taskId":"t1","traceId":"r1","finishReason":"stop"}\n\n',
    ]
    fetchMock.mockResolvedValue(
      new Response(
        new ReadableStream({
          start(controller) {
            for (const chunk of chunks) {
              controller.enqueue(encoder.encode(chunk))
            }
            controller.close()
          },
        }),
      ),
    )
    const handlers = callbacks()
    const telemetrySink = vi.fn()
    let timestamp = 0
    const telemetry = new SseTelemetry(
      telemetrySink,
      () => {
        timestamp += 5
        return timestamp
      },
    )

    await streamNanaMessage(
      {
        message: '帮我分析',
        conversationId: null,
        deepThinking: true,
      },
      handlers,
      new AbortController().signal,
      telemetry,
    )

    expect(handlers.onReasoning).toHaveBeenCalledWith(
      expect.objectContaining({ delta: '分析' }),
    )
    expect(handlers.onPlan).toHaveBeenCalledWith(
      expect.objectContaining({ workflowId: 'w1', goal: '推荐岗位' }),
    )
    expect(handlers.onPlanStep).toHaveBeenCalledWith(
      expect.objectContaining({
        step: expect.objectContaining({ stepId: 's1', status: 'RUNNING' }),
      }),
    )
    expect(handlers.onToolCall).toHaveBeenCalledWith(
      expect.objectContaining({ toolName: 'job_search' }),
    )
    expect(handlers.onToolResult).toHaveBeenCalledWith(
      expect.objectContaining({
        status: 'SUCCESS',
        safeForModel: true,
        traceNodeId: 'node-1',
        data: expect.objectContaining({
          total: 1,
          items: [{ jobId: 31003 }],
        }),
      }),
    )
    expect(handlers.onContent).toHaveBeenCalledWith(
      expect.objectContaining({ delta: '回答' }),
    )
    expect(handlers.onSuggestions).toHaveBeenCalledWith(
      expect.objectContaining({
        items: [
          expect.objectContaining({
            id: 'diagnose-resume',
            action: 'SEND_MESSAGE',
          }),
        ],
      }),
    )
    expect(handlers.onDone).toHaveBeenCalledWith(
      expect.objectContaining({ conversationId: 'c1' }),
    )
    expect(fetchMock).toHaveBeenCalledWith(
      '/nana/chat/stream',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({
          message: '帮我分析',
          conversationId: null,
          deepThinking: true,
        }),
      }),
    )
    expect(telemetry.snapshot()).toEqual(
      expect.objectContaining({
        supported: true,
        receivedEvents: 9,
        receivedCharacters: 4,
        outOfOrderEvents: 0,
        eventsAfterDone: 0,
      }),
    )
    expect(telemetrySink).not.toHaveBeenCalled()
  })

  it('uses an authenticated DELETE request to cancel a running task', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }))

    await cancelNanaTask('task-id')

    expect(fetchMock).toHaveBeenCalledWith(
      '/nana/chat/tasks/task-id',
      expect.objectContaining({ method: 'DELETE' }),
    )
  })

  it('loads opening recommendations from the registered tool catalog', async () => {
    fetchMock.mockResolvedValue(
      new Response(
        JSON.stringify({
          code: 'OK',
          message: 'Success',
          traceId: 'trace-suggestions',
          data: {
            items: [
              {
                id: 'diagnose-resume',
                label: '诊断我的简历',
                description: '读取默认简历',
                action: 'SEND_MESSAGE',
                prompt: '请诊断我的默认简历',
              },
            ],
          },
        }),
      ),
    )

    await expect(getNanaOpeningSuggestions()).resolves.toEqual([
      expect.objectContaining({ id: 'diagnose-resume' }),
    ])
    expect(fetchMock).toHaveBeenCalledWith(
      '/nana/suggestions',
      expect.objectContaining({ method: 'GET' }),
    )
  })

  it('loads and deletes principal-scoped conversation history', async () => {
    fetchMock
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            code: 'OK',
            message: 'Success',
            traceId: 'trace-list',
            data: {
              items: [
                {
                  conversationId: 'conversation-1',
                  title: 'Java 后端规划',
                  lastMessagePreview: '优先杭州',
                  createdAt: '2026-07-29T01:00:00Z',
                  updatedAt: '2026-07-29T01:02:00Z',
                  lastMessageAt: '2026-07-29T01:02:00Z',
                },
              ],
            },
          }),
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            code: 'OK',
            message: 'Success',
            traceId: 'trace-messages',
            data: {
              conversationId: 'conversation-1',
              title: 'Java 后端规划',
              items: [
                {
                  messageId: 'message-1',
                  role: 'user',
                  content: '优先杭州',
                  reasoning: '',
                  status: 'COMPLETE',
                  traceId: 'trace-1',
                  createdAt: '2026-07-29T01:02:00Z',
                  updatedAt: '2026-07-29T01:02:00Z',
                },
              ],
            },
          }),
        ),
      )
      .mockResolvedValueOnce(new Response(null, { status: 204 }))

    const conversations = await listNanaConversations()
    const history = await getNanaConversationMessages('conversation-1')
    await deleteNanaConversation('conversation-1')

    expect(conversations[0]?.title).toBe('Java 后端规划')
    expect(history.items[0]?.content).toBe('优先杭州')
    expect(fetchMock).toHaveBeenNthCalledWith(
      3,
      '/nana/conversations/conversation-1',
      expect.objectContaining({ method: 'DELETE' }),
    )
  })
})
