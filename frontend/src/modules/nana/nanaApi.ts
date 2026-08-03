import { authenticatedFetch } from '../../services/httpClient'
import type { PublicJobSummary } from '../../types/job'
import type { SseTelemetry } from './sseTelemetry'

interface NanaApiResponse<T> {
  code: string
  message: string
  data: T
  traceId: string
}

export interface NanaConversationSummary {
  conversationId: string
  title: string
  lastMessagePreview: string | null
  createdAt: string
  updatedAt: string
  lastMessageAt: string
}

export interface NanaStoredMessage {
  messageId: string
  role: 'user' | 'assistant'
  content: string
  reasoning: string
  status: 'STREAMING' | 'COMPLETE' | 'CANCELLED' | 'ERROR'
  traceId: string | null
  toolResults?: NanaToolResult[]
  suggestions?: NanaToolSuggestion[]
  workflow?: NanaWorkflowSnapshot | null
  createdAt: string
  updatedAt: string
}

export interface NanaConversationMessages {
  conversationId: string
  title: string
  items: NanaStoredMessage[]
}

export interface NanaStatusEvent {
  stage:
    | 'queued'
    | 'connecting'
    | 'memory'
    | 'understanding'
    | 'planning'
    | 'replanning'
    | 'structuring_plan'
    | 'selecting_action'
    | 'recovering'
    | 'tool_execution'
    | 'step_limit'
    | 'synthesizing'
  description: string
  step?: number
  maxSteps?: number
  traceNodeId?: string
  taskId: string
  traceId: string
}

export interface NanaContentEvent {
  delta: string
  taskId: string
  traceId: string
}

export interface NanaReasoningEvent {
  delta: string
  taskId: string
  traceId: string
}

export interface NanaToolCallEvent {
  toolName: string
  summary: string
  traceNodeId?: string | null
  taskId: string
  traceId: string
}

export interface NanaPlanConstraint {
  name: string
  value: string
  source: string
  strength?: 'HARD' | 'PREFERENCE' | 'CONTEXT'
  operation?: 'SET' | 'CLEAR' | 'KEEP'
}

export interface NanaIntentSlot {
  key: string
  values: string[]
  operation: 'SET' | 'CLEAR' | 'KEEP'
  source:
    | 'USER_EXPLICIT'
    | 'CONVERSATION'
    | 'PROFILE'
    | 'TOOL'
    | 'MODEL_INFERENCE'
  strength: 'HARD' | 'PREFERENCE' | 'CONTEXT'
  evidence: string
}

export interface NanaIntentEvent {
  intent: 'JOB_SEARCH' | 'RESUME_DIAGNOSIS' | 'GENERAL_CHAT' | 'UNKNOWN'
  confidence: number
  ambiguous: boolean
  normalizedGoal: string
  slots: NanaIntentSlot[]
  taskId: string
  traceId: string
}

export interface NanaPlanStep {
  stepId: string
  revision: number
  stepKey: string
  ordinal: number
  title: string
  action: 'DECIDE' | 'TOOL' | 'CLARIFY' | 'RESPOND'
  toolName?: string | null
  successCriteria: string
  status: 'PENDING' | 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'SKIPPED'
  attempt: number
  traceNodeId?: string | null
  resultSummary?: string | null
  errorCode?: string | null
}

export interface NanaWorkflowSnapshot {
  workflowId: string
  status: 'RUNNING' | 'COMPLETED' | 'FAILED' | 'CANCELLED' | 'STEP_LIMIT'
  revision: number
  goal: string
  constraints: NanaPlanConstraint[]
  steps: NanaPlanStep[]
  failureCode?: string | null
}

export interface NanaPlanEvent extends NanaWorkflowSnapshot {
  taskId: string
  traceId: string
}

export interface NanaPlanStepEvent {
  workflowId: string
  revision: number
  step: NanaPlanStep
  taskId: string
  traceId: string
}

export interface NanaToolResultEvent {
  toolName: string
  status: string
  summary: string
  data: unknown
  safeForModel: boolean
  traceNodeId?: string | null
  errorCode?: string | null
  taskId: string
  traceId: string
}

export interface NanaToolResult {
  toolName: string
  status: string
  summary: string
  data: unknown
  safeForModel: boolean
  traceNodeId?: string | null
  errorCode?: string | null
}

export interface NanaToolSuggestion {
  id: string
  label: string
  description: string
  action: 'SEND_MESSAGE' | 'NAVIGATE'
  prompt?: string | null
  route?: string | null
}

export interface NanaSuggestionsEvent {
  items: NanaToolSuggestion[]
  taskId: string
  traceId: string
}

export interface NanaJobSearchData {
  filters: Record<string, unknown>
  items: NanaMatchedJob[]
  page: number
  size: number
  total: number
  interpretation?: {
    summary: string
    hardConstraints: string[]
    preferences: string[]
    skillMode: 'ANY_PREFERENCE' | 'ALL_REQUIRED'
  }
  relaxation?: {
    applied: boolean
    details: string[]
  }
}

export interface NanaMatchedJob extends PublicJobSummary {
  matchScore?: number
  matchReasons?: string[]
  matchedSkills?: string[]
  missingPreferredSkills?: string[]
  requirementsExcerpt?: string | null
  responsibilitiesExcerpt?: string | null
}

export interface NanaResumeDiagnosisData {
  resumeId: number | null
  resumeTitle: string | null
  markdown: string | null
  selectionRequired: boolean
  options: Array<{
    resumeId: number
    title: string
    defaultResume: boolean
    completeness: number
  }>
}

export interface NanaDoneEvent {
  conversationId: string
  messageId: string
  taskId: string
  traceId: string
  finishReason: 'stop' | 'cancelled'
}

export interface NanaErrorEvent {
  code: string
  message: string
  traceId: string
  taskId: string
  retryable: boolean
}

export interface NanaStreamCallbacks {
  onStatus: (event: NanaStatusEvent) => void
  onIntent?: (event: NanaIntentEvent) => void
  onPlan: (event: NanaPlanEvent) => void
  onPlanStep: (event: NanaPlanStepEvent) => void
  onPlanRevision: (event: NanaPlanEvent) => void
  onReasoning: (event: NanaReasoningEvent) => void
  onContent: (event: NanaContentEvent) => void
  onToolCall: (event: NanaToolCallEvent) => void
  onToolResult: (event: NanaToolResultEvent) => void
  onSuggestions: (event: NanaSuggestionsEvent) => void
  onDone: (event: NanaDoneEvent) => void
  onError: (event: NanaErrorEvent) => void
}

export async function streamNanaMessage(
  payload: {
    message: string
    conversationId?: string | null
    deepThinking: boolean
  },
  callbacks: NanaStreamCallbacks,
  signal: AbortSignal,
  telemetry?: SseTelemetry,
): Promise<void> {
  const response = await authenticatedFetch('/nana/chat/stream', {
    method: 'POST',
    headers: {
      Accept: 'text/event-stream, application/json',
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      message: payload.message,
      conversationId: payload.conversationId || null,
      deepThinking: payload.deepThinking,
    }),
    signal,
  })
  if (!response.body) {
    throw new Error('NaNa stream response has no body')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  const telemetryState = { sequence: 0 }
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    buffer = buffer.replace(/\r\n/g, '\n')
    buffer = dispatchCompleteEvents(
      buffer,
      callbacks,
      telemetry,
      telemetryState,
    )
  }
  buffer += decoder.decode()
  if (buffer.trim()) {
    dispatchEventBlock(buffer, callbacks, telemetry, telemetryState)
  }
}

export async function cancelNanaTask(
  taskId: string,
  signal?: AbortSignal,
): Promise<void> {
  await authenticatedFetch(
    `/nana/chat/tasks/${encodeURIComponent(taskId)}`,
    {
      method: 'DELETE',
      signal,
    },
  )
}

export async function listNanaConversations(
  signal?: AbortSignal,
): Promise<NanaConversationSummary[]> {
  const response = await authenticatedFetch('/nana/conversations?limit=30', {
    method: 'GET',
    headers: { Accept: 'application/json' },
    signal,
  })
  const payload = (await response.json()) as NanaApiResponse<{
    items: NanaConversationSummary[]
  }>
  return payload.data.items
}

export async function getNanaOpeningSuggestions(
  signal?: AbortSignal,
): Promise<NanaToolSuggestion[]> {
  const response = await authenticatedFetch('/nana/suggestions', {
    method: 'GET',
    headers: { Accept: 'application/json' },
    signal,
  })
  const payload = (await response.json()) as NanaApiResponse<{
    items: NanaToolSuggestion[]
  }>
  return payload.data.items
}

export async function getNanaConversationMessages(
  conversationId: string,
  signal?: AbortSignal,
): Promise<NanaConversationMessages> {
  const response = await authenticatedFetch(
    `/nana/conversations/${encodeURIComponent(conversationId)}/messages?limit=200`,
    {
      method: 'GET',
      headers: { Accept: 'application/json' },
      signal,
    },
  )
  const payload =
    (await response.json()) as NanaApiResponse<NanaConversationMessages>
  return payload.data
}

export async function deleteNanaConversation(
  conversationId: string,
  signal?: AbortSignal,
): Promise<void> {
  await authenticatedFetch(
    `/nana/conversations/${encodeURIComponent(conversationId)}`,
    {
      method: 'DELETE',
      signal,
    },
  )
}

function dispatchCompleteEvents(
  buffer: string,
  callbacks: NanaStreamCallbacks,
  telemetry: SseTelemetry | undefined,
  telemetryState: { sequence: number },
): string {
  let remaining = buffer
  let boundary = remaining.indexOf('\n\n')
  while (boundary >= 0) {
    dispatchEventBlock(
      remaining.slice(0, boundary),
      callbacks,
      telemetry,
      telemetryState,
    )
    remaining = remaining.slice(boundary + 2)
    boundary = remaining.indexOf('\n\n')
  }
  return remaining
}

function dispatchEventBlock(
  block: string,
  callbacks: NanaStreamCallbacks,
  telemetry: SseTelemetry | undefined,
  telemetryState: { sequence: number },
): void {
  let eventName = ''
  const dataLines: string[] = []
  for (const line of block.split('\n')) {
    if (line.startsWith('event:')) {
      eventName = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).trimStart())
    }
  }
  if (!eventName || dataLines.length === 0) return
  const data = JSON.parse(dataLines.join('\n')) as unknown
  telemetryState.sequence += 1
  telemetry?.received(
    eventName,
    telemetryState.sequence,
    eventCharacterCount(eventName, data),
  )
  switch (eventName) {
    case 'status':
      callbacks.onStatus(data as NanaStatusEvent)
      break
    case 'intent':
      callbacks.onIntent?.(data as NanaIntentEvent)
      break
    case 'plan':
      callbacks.onPlan(data as NanaPlanEvent)
      break
    case 'plan_step':
      callbacks.onPlanStep(data as NanaPlanStepEvent)
      break
    case 'plan_revision':
      callbacks.onPlanRevision(data as NanaPlanEvent)
      break
    case 'content':
      callbacks.onContent(data as NanaContentEvent)
      break
    case 'reasoning':
      callbacks.onReasoning(data as NanaReasoningEvent)
      break
    case 'tool_call':
      callbacks.onToolCall(data as NanaToolCallEvent)
      break
    case 'tool_result':
      callbacks.onToolResult(data as NanaToolResultEvent)
      break
    case 'suggestions':
      callbacks.onSuggestions(data as NanaSuggestionsEvent)
      break
    case 'done':
      callbacks.onDone(data as NanaDoneEvent)
      break
    case 'error':
      callbacks.onError(data as NanaErrorEvent)
      break
  }
}

function eventCharacterCount(eventName: string, data: unknown): number {
  if (
    eventName !== 'content'
    && eventName !== 'reasoning'
  ) {
    return 0
  }
  if (
    !data
    || typeof data !== 'object'
    || !('delta' in data)
    || typeof data.delta !== 'string'
  ) {
    return 0
  }
  return Array.from(data.delta).length
}
