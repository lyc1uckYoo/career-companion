<script setup lang="ts">
import {
  computed,
  defineAsyncComponent,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
} from 'vue'
import nanaRobot from '../assets/nana/nana-3d.png'
import { router } from '../app/router'
import { authStore } from '../stores/authStore'
import { getErrorMessage } from '../services/httpClient'
import {
  cancelNanaTask,
  deleteNanaConversation,
  getNanaOpeningSuggestions,
  getNanaConversationMessages,
  listNanaConversations,
  streamNanaMessage,
  type NanaConversationSummary,
  type NanaDoneEvent,
  type NanaErrorEvent,
  type NanaJobSearchData,
  type NanaIntentEvent,
  type NanaResumeDiagnosisData,
  type NanaStoredMessage,
  type NanaToolResult,
  type NanaToolSuggestion,
  type NanaWorkflowSnapshot,
  type NanaPlanStep,
} from '../modules/nana/nanaApi'
import {
  createBrowserSseTelemetry,
  type SseTelemetry,
} from '../modules/nana/sseTelemetry'
import {
  educationLevelLabels,
  experienceLevelLabels,
  type PublicJobSummary,
} from '../types/job'

type DockSide = 'left' | 'right'
type MessageState = 'streaming' | 'complete' | 'error' | 'stopped'

const NanaMarkdown = defineAsyncComponent(() => import('./NanaMarkdown.vue'))

interface ProcessActivity {
  key: string
  kind: 'status' | 'tool' | 'plan'
  label: string
  state: 'pending' | 'running' | 'complete' | 'error' | 'skipped'
}

interface ConversationMessage {
  id: string
  role: 'user' | 'assistant'
  content: string
  state: MessageState
  retryable?: boolean
  reasoning?: string
  activities?: ProcessActivity[]
  toolResults?: NanaToolResult[]
  suggestions?: NanaToolSuggestion[]
  workflow?: NanaWorkflowSnapshot | null
}

interface TypingBuffer {
  messageId: string
  reasoning: string
  content: string
  timer: number
  reasoningStarted: boolean
  reasoningHoldCycles: number
  draining: boolean
  drainResolvers: Array<() => void>
  barriers: TypingBarrier[]
}

interface TypingBarrier {
  remainingReasoning: number
  action: () => void
}

const isOpen = ref(false)
const dockSide = ref<DockSide>('right')
const petTop = ref(0)
const petLeft = ref(0)
const isDragging = ref(false)
const isSnapping = ref(false)
const dragTilt = ref(0)
const dragPitch = ref(0)
const launcher = ref<HTMLButtonElement | null>(null)
const closeButton = ref<HTMLButtonElement | null>(null)
const drawerBody = ref<HTMLElement | null>(null)
const messageInput = ref<HTMLTextAreaElement | null>(null)
const draft = ref('')
const messages = ref<ConversationMessage[]>([])
const conversationId = ref<string | null>(null)
const conversations = ref<NanaConversationSummary[]>([])
const showHistory = ref(false)
const isHistoryLoading = ref(false)
const historyError = ref('')
const historyLoaded = ref(false)
const activeTaskId = ref<string | null>(null)
const isGenerating = ref(false)
const isStopping = ref(false)
const deepThinking = ref(true)
const streamStatus = ref('已准备好')
const lastFailedPrompt = ref('')
const isFollowingStream = ref(true)
const showScrollToBottom = ref(false)
const serverOpeningSuggestions = ref<NanaToolSuggestion[]>([])

let pointerStartX = 0
let pointerStartY = 0
let pointerOffsetX = 0
let pointerOffsetY = 0
let pointerActive = false
let suppressClick = false
let dragTargetLeft = 0
let dragTargetTop = 0
let lastPointerX = 0
let lastPointerY = 0
let dragFrame = 0
let snapTimer = 0
let streamController: AbortController | null = null
let localMessageSequence = 0
let typingBuffer: TypingBuffer | null = null
let autoScrollFrame = 0
let historyController: AbortController | null = null
let benchmarkStreamTelemetry: SseTelemetry | null = null

const canChat = computed(
  () =>
    authStore.isAuthenticated.value &&
    authStore.hasPermission('IDENTITY_SELF_READ'),
)

const isAuthenticated = computed(() => authStore.isAuthenticated.value)

const canSend = computed(
  () => canChat.value && !isGenerating.value && draft.value.trim().length > 0,
)

const currentConversationTitle = computed(() => {
  if (!conversationId.value) return '新对话'
  return (
    conversations.value.find(
      (item) => item.conversationId === conversationId.value,
    )?.title || 'NaNa 对话'
  )
})

const fallbackOpeningSuggestions = computed<NanaToolSuggestion[]>(() => {
  const items: NanaToolSuggestion[] = [
    {
      id: 'opening-job-search',
      label: '查找真实岗位',
      description: '按方向、城市和技能匹配平台在招职位',
      action: 'SEND_MESSAGE',
      prompt: '帮我查找适合我的真实在招岗位',
    },
  ]
  if (authStore.state.session?.principal.principalType === 'USER') {
    items.unshift({
      id: 'opening-resume-diagnosis',
      label: '诊断我的简历',
      description: '读取默认简历并给出专业优化建议',
      action: 'SEND_MESSAGE',
      prompt: '请诊断我的默认简历',
    })
    items.push({
      id: 'opening-resumes',
      label: '管理我的简历',
      description: '查看、编辑或创建一份求职简历',
      action: 'NAVIGATE',
      route: '/app/resumes',
    })
  }
  return items
})

const openingSuggestions = computed(() =>
  serverOpeningSuggestions.value.length
    ? serverOpeningSuggestions.value
    : fallbackOpeningSuggestions.value,
)

const composerPlaceholder = computed(() => {
  if (!authStore.isAuthenticated.value) return '登录后和 NaNa 聊聊…'
  if (!canChat.value) return '当前账号暂时无法使用 NaNa'
  if (isGenerating.value) return 'NaNa 正在回答…'
  return '和 NaNa 说点什么…'
})

const composerHint = computed(() => {
  if (!authStore.isAuthenticated.value) return '登录后即可开启真实 AI 对话'
  if (isGenerating.value) return streamStatus.value
  return 'Enter 发送 · Shift + Enter 换行'
})

const petStyle = computed(() => {
  return {
    top: `${petTop.value}px`,
    left: `${petLeft.value}px`,
    right: 'auto',
    '--nana-drag-tilt': `${dragTilt.value}deg`,
    '--nana-drag-pitch': `${dragPitch.value}deg`,
    '--nana-facing': dockSide.value === 'left' ? 1 : -1,
  }
})

function petWidth(): number {
  return launcher.value?.getBoundingClientRect().width || 150
}

function petHeight(): number {
  return launcher.value?.getBoundingClientRect().height || 188
}

function clampTop(value: number): number {
  return Math.max(12, Math.min(value, window.innerHeight - petHeight() - 12))
}

function placePetInitially(): void {
  if (petTop.value === 0) {
    petTop.value = clampTop(window.innerHeight * 0.58)
  } else {
    petTop.value = clampTop(petTop.value)
  }
  petLeft.value =
    dockSide.value === 'left' ? 0 : window.innerWidth - petWidth()
}

function clearDrawerClasses(): void {
  document.body.classList.remove(
    'nana-drawer-open',
    'nana-drawer-left',
    'nana-drawer-right',
  )
}

async function openConversation(): Promise<void> {
  isOpen.value = true
  clearDrawerClasses()
  document.body.classList.add('nana-drawer-open')
  document.body.classList.add(`nana-drawer-${dockSide.value}`)
  await nextTick()
  closeButton.value?.focus()
  if (canChat.value) {
    await Promise.all([
      restoreConversationHistory(),
      loadOpeningSuggestions(),
    ])
  }
  await scrollConversationToBottom()
}

async function loadOpeningSuggestions(): Promise<void> {
  try {
    serverOpeningSuggestions.value =
      await getNanaOpeningSuggestions()
  } catch {
    // The local fallback mirrors the current built-in tool catalog.
  }
}

async function closeConversation(): Promise<void> {
  isOpen.value = false
  clearDrawerClasses()
  await nextTick()
  launcher.value?.focus()
}

function mapStoredMessage(message: NanaStoredMessage): ConversationMessage {
  const state: MessageState =
    message.status === 'COMPLETE'
      ? 'complete'
      : message.status === 'ERROR'
        ? 'error'
        : 'stopped'
  const activities: ProcessActivity[] = []
  if (message.role === 'assistant' && message.reasoning) {
    activities.push({
      key: `restored-${message.messageId}`,
      kind: 'status',
      label: '已恢复这次对话的思考记录',
      state: 'complete',
    })
  }
  for (const result of message.toolResults || []) {
    activities.push({
      key: `tool-${result.traceNodeId || result.toolName}`,
      kind: 'tool',
      label: result.summary,
      state: result.status === 'SUCCESS' ? 'complete' : 'error',
    })
  }
  if (message.workflow) {
    activities.push(...workflowActivities(message.workflow))
  }
  return {
    id: message.messageId,
    role: message.role,
    content:
      message.content ||
      (message.status === 'ERROR'
        ? '这次回答没有顺利完成，你可以重新提问。'
        : message.role === 'assistant'
          ? '这次回答已停止。'
          : ''),
    reasoning: message.reasoning || '',
    toolResults: message.toolResults || [],
    suggestions: message.suggestions || [],
    workflow: message.workflow || null,
    state,
    retryable: false,
    activities,
  }
}

function workflowActivities(
  workflow: NanaWorkflowSnapshot,
): ProcessActivity[] {
  const activities: ProcessActivity[] = [
    {
      key: `workflow-goal-${workflow.workflowId}`,
      kind: 'plan',
      label: `目标：${workflow.goal}`,
      state: 'complete',
    },
  ]
  if (workflow.revision > 1) {
    activities.push({
      key: `workflow-revision-${workflow.workflowId}-${workflow.revision}`,
      kind: 'plan',
      label: `计划已修订至第 ${workflow.revision} 版`,
      state: 'complete',
    })
  }
  for (const step of workflow.steps) {
    activities.push({
      key: planStepKey(workflow.workflowId, step),
      kind: 'plan',
      label: `计划 ${step.revision}.${step.ordinal} · ${step.title}`,
      state: planStepState(step),
    })
  }
  return activities
}

function intentActivityLabel(event: NanaIntentEvent): string {
  const intentLabels: Record<NanaIntentEvent['intent'], string> = {
    JOB_SEARCH: '岗位查询',
    RESUME_DIAGNOSIS: '简历诊断',
    GENERAL_CHAT: '直接交流',
    UNKNOWN: '待澄清目标',
  }
  const constraints = event.slots
    .filter((slot) => slot.operation !== 'KEEP' || slot.values.length > 0)
    .slice(0, 3)
    .map((slot) => {
      if (slot.operation === 'CLEAR') {
        return `${slot.key}=不限`
      }
      return `${slot.key}=${slot.values.join('/')}`
    })
  const suffix = constraints.length > 0 ? ` · ${constraints.join(' · ')}` : ''
  return `理解为：${intentLabels[event.intent]}${suffix}`
}

function planStepKey(workflowId: string, step: NanaPlanStep): string {
  return `plan-step-${workflowId}-${step.revision}-${step.stepId}`
}

function planStepState(step: NanaPlanStep): ProcessActivity['state'] {
  switch (step.status) {
    case 'PENDING':
      return 'pending'
    case 'RUNNING':
      return 'running'
    case 'SUCCEEDED':
      return 'complete'
    case 'FAILED':
      return 'error'
    case 'SKIPPED':
      return 'skipped'
  }
}

function applyWorkflowSnapshot(
  messageId: string,
  workflow: NanaWorkflowSnapshot,
): void {
  const message = messages.value.find((item) => item.id === messageId)
  if (!message) return
  const unrelated = (message.activities || []).filter(
    (activity) =>
      !activity.key.startsWith('workflow-') &&
      !activity.key.startsWith('plan-step-'),
  )
  updateMessage(messageId, {
    workflow,
    activities: [...workflowActivities(workflow), ...unrelated],
  })
}

async function restoreConversationHistory(): Promise<void> {
  if (!canChat.value || isGenerating.value) return
  historyController?.abort()
  historyController = new AbortController()
  isHistoryLoading.value = true
  historyError.value = ''
  try {
    conversations.value = await listNanaConversations(
      historyController.signal,
    )
    historyLoaded.value = true
    const targetId =
      conversationId.value || conversations.value[0]?.conversationId
    if (targetId) {
      await loadConversation(targetId, false)
    }
  } catch (error) {
    if (!(error instanceof DOMException && error.name === 'AbortError')) {
      historyError.value = getErrorMessage(error)
    }
  } finally {
    isHistoryLoading.value = false
  }
}

async function refreshConversationList(): Promise<void> {
  if (!canChat.value) return
  try {
    conversations.value = await listNanaConversations()
    historyLoaded.value = true
  } catch {
    // A finished answer remains usable even if the sidebar refresh fails.
  }
}

async function cancelStreamForConversationSwitch(): Promise<void> {
  if (!isGenerating.value) return
  const taskId = activeTaskId.value
  if (taskId) {
    try {
      await cancelNanaTask(taskId)
    } catch {
      // Aborting the local stream still prevents stale content crossing chats.
    }
  }
  streamController?.abort()
}

async function loadConversation(
  targetId: string,
  closeHistory = true,
): Promise<void> {
  if (targetId === conversationId.value && messages.value.length > 0) {
    if (closeHistory) showHistory.value = false
    return
  }
  await cancelStreamForConversationSwitch()
  isHistoryLoading.value = true
  historyError.value = ''
  try {
    const result = await getNanaConversationMessages(
      targetId,
      historyController?.signal,
    )
    conversationId.value = result.conversationId
    messages.value = result.items.map(mapStoredMessage)
    lastFailedPrompt.value = ''
    if (closeHistory) showHistory.value = false
    await scrollConversationToBottom()
  } catch (error) {
    if (!(error instanceof DOMException && error.name === 'AbortError')) {
      historyError.value = getErrorMessage(error)
    }
  } finally {
    isHistoryLoading.value = false
  }
}

async function startNewConversation(): Promise<void> {
  await cancelStreamForConversationSwitch()
  conversationId.value = null
  messages.value = []
  lastFailedPrompt.value = ''
  historyError.value = ''
  showHistory.value = false
  await nextTick()
  messageInput.value?.focus()
}

async function removeConversation(
  event: Event,
  targetId: string,
): Promise<void> {
  event.stopPropagation()
  if (isGenerating.value && targetId === conversationId.value) {
    await cancelStreamForConversationSwitch()
  }
  try {
    await deleteNanaConversation(targetId)
    conversations.value = conversations.value.filter(
      (item) => item.conversationId !== targetId,
    )
    if (conversationId.value === targetId) {
      conversationId.value = null
      messages.value = []
      const nextId = conversations.value[0]?.conversationId
      if (nextId) await loadConversation(nextId, false)
    }
  } catch (error) {
    historyError.value = getErrorMessage(error)
  }
}

function formatConversationTime(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
}

async function goToLogin(): Promise<void> {
  const currentPath = router.currentRoute.value.fullPath
  await router.push({
    name: 'login',
    query:
      currentPath && currentPath !== '/login'
        ? { redirect: currentPath }
        : undefined,
  })
}

function handlePointerDown(event: PointerEvent): void {
  if (event.button !== 0 || isOpen.value || !launcher.value) return
  const rect = launcher.value.getBoundingClientRect()
  window.clearTimeout(snapTimer)
  isSnapping.value = false
  pointerActive = true
  suppressClick = false
  pointerStartX = event.clientX
  pointerStartY = event.clientY
  lastPointerX = event.clientX
  lastPointerY = event.clientY
  pointerOffsetX = event.clientX - rect.left
  pointerOffsetY = event.clientY - rect.top
  petLeft.value = rect.left
  petTop.value = rect.top
  dragTargetLeft = rect.left
  dragTargetTop = rect.top
}

function animateDrag(): void {
  const easing = 0.34
  petLeft.value += (dragTargetLeft - petLeft.value) * easing
  petTop.value += (dragTargetTop - petTop.value) * easing
  if (
    pointerActive ||
    Math.abs(dragTargetLeft - petLeft.value) > 0.4 ||
    Math.abs(dragTargetTop - petTop.value) > 0.4
  ) {
    dragFrame = window.requestAnimationFrame(animateDrag)
  } else {
    dragFrame = 0
  }
}

function handlePointerMove(event: PointerEvent): void {
  if (!pointerActive) return
  const moved = Math.hypot(
    event.clientX - pointerStartX,
    event.clientY - pointerStartY,
  )
  if (!isDragging.value && moved < 6) return

  isDragging.value = true
  suppressClick = true
  const width = petWidth()
  dragTargetLeft = Math.max(
    0,
    Math.min(event.clientX - pointerOffsetX, window.innerWidth - width),
  )
  dragTargetTop = clampTop(event.clientY - pointerOffsetY)
  const velocityX = event.clientX - lastPointerX
  const velocityY = event.clientY - lastPointerY
  dragTilt.value = Math.max(-14, Math.min(14, velocityX * 0.75))
  dragPitch.value = Math.max(-8, Math.min(8, velocityY * -0.45))
  lastPointerX = event.clientX
  lastPointerY = event.clientY
  dockSide.value =
    dragTargetLeft + width / 2 < window.innerWidth / 2 ? 'left' : 'right'
  if (!dragFrame) {
    dragFrame = window.requestAnimationFrame(animateDrag)
  }
}

function handlePointerUp(event: PointerEvent): void {
  if (!pointerActive) return
  pointerActive = false
  if (isDragging.value) {
    if (Number.isFinite(event.clientX)) {
      dockSide.value =
        event.clientX < window.innerWidth / 2 ? 'left' : 'right'
    }
    isDragging.value = false
    if (dragFrame) {
      window.cancelAnimationFrame(dragFrame)
      dragFrame = 0
    }
    dragTilt.value = 0
    dragPitch.value = 0
    isSnapping.value = true
    void nextTick().then(() => {
      window.requestAnimationFrame(() => {
        petLeft.value =
          dockSide.value === 'left' ? 0 : window.innerWidth - petWidth()
      })
    })
    snapTimer = window.setTimeout(() => {
      isSnapping.value = false
    }, 520)
    window.setTimeout(() => {
      suppressClick = false
    }, 0)
  }
}

function handleLauncherClick(event: MouseEvent): void {
  if (suppressClick) {
    event.preventDefault()
    return
  }
  void openConversation()
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && isOpen.value) {
    void closeConversation()
  }
}

function handleDrawerWheel(event: WheelEvent): void {
  const body = drawerBody.value
  if (!body) return
  event.preventDefault()
  body.scrollTop += event.deltaY
  if (event.deltaY < 0) {
    isFollowingStream.value = false
  }
  updateScrollFollowing()
}

function updateScrollFollowing(): void {
  const body = drawerBody.value
  if (!body) return
  const distanceToBottom =
    body.scrollHeight - body.scrollTop - body.clientHeight
  const nearBottom = distanceToBottom <= 72
  if (nearBottom) {
    isFollowingStream.value = true
  }
  showScrollToBottom.value =
    isGenerating.value && !isFollowingStream.value && !nearBottom
}

function nextLocalMessageId(): string {
  localMessageSequence += 1
  return `nana-local-${localMessageSequence}`
}

function updateMessage(
  messageId: string,
  update: Partial<ConversationMessage>,
): void {
  const index = messages.value.findIndex((message) => message.id === messageId)
  if (index < 0) return
  messages.value[index] = {
    ...messages.value[index],
    ...update,
  } as ConversationMessage
}

function appendAssistantContent(messageId: string, delta: string): void {
  const message = messages.value.find((item) => item.id === messageId)
  if (!message) return
  updateMessage(messageId, {
    content: `${message.content}${delta}`,
  })
  scheduleStreamFollow()
}

async function scrollConversationToBottom(
  behavior: 'auto' | 'smooth' = 'auto',
): Promise<void> {
  await nextTick()
  const body = drawerBody.value
  if (!body) return
  if (typeof body.scrollTo === 'function') {
    body.scrollTo({
      top: body.scrollHeight,
      behavior,
    })
  } else {
    body.scrollTop = body.scrollHeight
  }
  isFollowingStream.value = true
  showScrollToBottom.value = false
}

function scheduleStreamFollow(): void {
  if (!isFollowingStream.value) return
  if (autoScrollFrame) window.cancelAnimationFrame(autoScrollFrame)
  void nextTick().then(() => {
    const follow = () => {
      const body = drawerBody.value
      if (!body || !isFollowingStream.value) return
      body.scrollTop = body.scrollHeight
      showScrollToBottom.value = false
    }
    if (typeof window.requestAnimationFrame === 'function') {
      autoScrollFrame = window.requestAnimationFrame(() => {
        autoScrollFrame = 0
        follow()
      })
    } else {
      follow()
    }
  })
}

function resumeStreamFollow(): void {
  isFollowingStream.value = true
  void scrollConversationToBottom('smooth')
}

function startTypingBuffer(messageId: string): void {
  clearTypingBuffer()
  typingBuffer = {
    messageId,
    reasoning: '',
    content: '',
    timer: 0,
    reasoningStarted: false,
    reasoningHoldCycles: 0,
    draining: false,
    drainResolvers: [],
    barriers: [],
  }
}

function queueTypingDelta(
  kind: 'reasoning' | 'content',
  delta: string,
): void {
  if (!typingBuffer || !delta) return
  typingBuffer[kind] += delta
  if (kind === 'reasoning') {
    typingBuffer.reasoningHoldCycles = 0
  }
  const initialDelay =
    kind === 'reasoning' && !typingBuffer.reasoningStarted ? 120 : undefined
  if (kind === 'reasoning') {
    typingBuffer.reasoningStarted = true
  }
  scheduleTypingPump(initialDelay)
}

function scheduleTypingPump(delay = 24): void {
  if (!typingBuffer || typingBuffer.timer) return
  typingBuffer.timer = window.setTimeout(pumpTypingBuffer, delay)
}

function queueAfterVisibleReasoning(action: () => void): void {
  const buffer = typingBuffer
  if (!buffer) {
    action()
    return
  }
  const remainingReasoning = Array.from(buffer.reasoning).length
  if (remainingReasoning === 0) {
    action()
    return
  }
  buffer.barriers.push({
    remainingReasoning,
    action,
  })
}

function advanceTypingBarriers(
  buffer: TypingBuffer,
  consumedReasoning: number,
): void {
  if (consumedReasoning <= 0 || buffer.barriers.length === 0) return
  const pending: TypingBarrier[] = []
  for (const barrier of buffer.barriers) {
    const remainingReasoning =
      barrier.remainingReasoning - consumedReasoning
    if (remainingReasoning <= 0) {
      barrier.action()
    } else {
      pending.push({
        ...barrier,
        remainingReasoning,
      })
    }
  }
  buffer.barriers = pending
}

function pumpTypingBuffer(): void {
  const buffer = typingBuffer
  if (!buffer) return
  buffer.timer = 0
  const kind = buffer.reasoning ? 'reasoning' : 'content'
  const pending = Array.from(buffer[kind])
  if (pending.length === 0) {
    resolveTypingDrain(buffer)
    return
  }
  if (
    kind === 'reasoning' &&
    !buffer.draining &&
    !buffer.content &&
    pending.length <= 6 &&
    buffer.reasoningHoldCycles < 3
  ) {
    buffer.reasoningHoldCycles += 1
    scheduleTypingPump(48)
    return
  }
  const chunkSize =
    kind === 'reasoning'
      ? pending.length > 1_200
        ? 4
        : pending.length > 480
          ? 3
          : pending.length > 160
            ? 2
            : 1
      : pending.length > 180
        ? 4
        : pending.length > 72
          ? 3
          : pending.length > 24
            ? 2
            : 1
  const chunk = pending.slice(0, chunkSize).join('')
  buffer[kind] = pending.slice(chunkSize).join('')
  if (kind === 'reasoning') {
    buffer.reasoningHoldCycles = 0
    appendAssistantReasoning(buffer.messageId, chunk)
    advanceTypingBarriers(buffer, Array.from(chunk).length)
  } else {
    appendAssistantContent(buffer.messageId, chunk)
  }
  benchmarkStreamTelemetry?.rendered(
    kind,
    Array.from(chunk).length,
  )
  if (buffer.reasoning || buffer.content) {
    scheduleTypingPump(kind === 'reasoning' ? 30 : 24)
  } else {
    resolveTypingDrain(buffer)
  }
}

function resolveTypingDrain(buffer: TypingBuffer): void {
  const resolvers = buffer.drainResolvers.splice(0)
  for (const resolve of resolvers) resolve()
}

function drainTypingBuffer(): Promise<void> {
  const buffer = typingBuffer
  if (!buffer || (!buffer.reasoning && !buffer.content && !buffer.timer)) {
    return Promise.resolve()
  }
  return new Promise((resolve) => {
    buffer.draining = true
    buffer.drainResolvers.push(resolve)
    scheduleTypingPump()
  })
}

function clearTypingBuffer(): void {
  if (!typingBuffer) return
  if (typingBuffer.timer) window.clearTimeout(typingBuffer.timer)
  resolveTypingDrain(typingBuffer)
  typingBuffer = null
}

async function sendMessage(messageValue = draft.value): Promise<void> {
  const prompt = messageValue.trim()
  if (
    !canChat.value ||
    isGenerating.value ||
    !prompt ||
    Array.from(prompt).length > 4000
  ) {
    return
  }

  const assistantMessageId = nextLocalMessageId()
  messages.value.push(
    {
      id: nextLocalMessageId(),
      role: 'user',
      content: prompt,
      state: 'complete',
    },
    {
      id: assistantMessageId,
      role: 'assistant',
      content: '',
      state: 'streaming',
      reasoning: '',
      activities: [],
    },
  )
  draft.value = ''
  lastFailedPrompt.value = ''
  isGenerating.value = true
  isStopping.value = false
  streamStatus.value = '正在连接 NaNa'
  activeTaskId.value = null
  streamController = new AbortController()
  isFollowingStream.value = true
  showScrollToBottom.value = false
  startTypingBuffer(assistantMessageId)
  benchmarkStreamTelemetry = createBrowserSseTelemetry()
  let terminalEventReceived = false
  const terminalResult: {
    done?: NanaDoneEvent
    error?: NanaErrorEvent
    suggestions?: NanaToolSuggestion[]
  } = {}
  await scrollConversationToBottom()

  try {
    await streamNanaMessage(
      {
        message: prompt,
        conversationId: conversationId.value,
        deepThinking: deepThinking.value,
      },
      {
        onStatus(event) {
          activeTaskId.value = event.taskId
          streamStatus.value = event.description
          if (event.stage === 'tool_execution') return
          appendActivity(assistantMessageId, {
            key: `status-${event.stage}-${event.step || 0}-${event.traceNodeId || ''}`,
            kind: 'status',
            label: event.description,
            state:
              event.stage === 'synthesizing' ||
              event.stage === 'planning' ||
              event.stage === 'replanning' ||
              event.stage === 'structuring_plan' ||
              event.stage === 'selecting_action' ||
              event.stage === 'recovering'
                ? 'running'
                : 'complete',
          })
        },
        onIntent(event) {
          activeTaskId.value = event.taskId
          appendActivity(assistantMessageId, {
            key: `intent-${event.traceId}`,
            kind: 'status',
            label: intentActivityLabel(event),
            state: event.ambiguous ? 'running' : 'complete',
          })
        },
        onPlan(event) {
          activeTaskId.value = event.taskId
          applyWorkflowSnapshot(assistantMessageId, event)
        },
        onPlanStep(event) {
          activeTaskId.value = event.taskId
          const message = messages.value.find(
            (item) => item.id === assistantMessageId,
          )
          if (!message?.workflow) return
          const steps = [...message.workflow.steps]
          const index = steps.findIndex(
            (step) => step.stepId === event.step.stepId,
          )
          if (index >= 0) {
            steps[index] = event.step
          } else {
            steps.push(event.step)
          }
          applyWorkflowSnapshot(assistantMessageId, {
            ...message.workflow,
            revision: event.revision,
            steps,
          })
        },
        onPlanRevision(event) {
          activeTaskId.value = event.taskId
          applyWorkflowSnapshot(assistantMessageId, event)
        },
        onReasoning(event) {
          activeTaskId.value = event.taskId
          queueTypingDelta('reasoning', event.delta)
        },
        onContent(event) {
          activeTaskId.value = event.taskId
          queueTypingDelta('content', event.delta)
        },
        onToolCall(event) {
          activeTaskId.value = event.taskId
          queueAfterVisibleReasoning(() => {
            appendActivity(assistantMessageId, {
              key: `tool-${event.traceNodeId || event.toolName}`,
              kind: 'tool',
              label: event.summary || `正在调用 ${event.toolName}`,
              state: 'running',
            })
          })
        },
        onToolResult(event) {
          activeTaskId.value = event.taskId
          queueAfterVisibleReasoning(() => {
            appendActivity(assistantMessageId, {
              key: `tool-${event.traceNodeId || event.toolName}`,
              kind: 'tool',
              label: event.summary || `${event.toolName} 已完成`,
              state:
                event.status === 'SUCCESS' ? 'complete' : 'error',
            })
            appendToolResult(assistantMessageId, event)
          })
        },
        onSuggestions(event) {
          activeTaskId.value = event.taskId
          terminalResult.suggestions = event.items
        },
        onDone(event) {
          terminalEventReceived = true
          terminalResult.done = event
          conversationId.value = event.conversationId
          activeTaskId.value = null
          streamStatus.value =
            event.finishReason === 'cancelled' ? '正在停止' : '正在整理回答'
        },
        onError(event) {
          terminalEventReceived = true
          terminalResult.error = event
        },
      },
      streamController.signal,
      benchmarkStreamTelemetry,
    )
    if (!terminalEventReceived) {
      throw new Error('NaNa stream ended without a terminal event')
    }
    await drainTypingBuffer()
    if (terminalResult.done) {
      const stopped = terminalResult.done.finishReason === 'cancelled'
      finalizeActivities(assistantMessageId, 'complete')
      const current = messages.value.find(
        (message) => message.id === assistantMessageId,
      )
      updateMessage(assistantMessageId, {
        content:
          current?.content ||
          (stopped ? '已停止本次回答。' : 'NaNa 暂时没有生成内容。'),
        state: stopped ? 'stopped' : 'complete',
        suggestions: stopped
          ? []
          : terminalResult.suggestions || [],
      })
      streamStatus.value = stopped ? '已停止生成' : '回答完成'
    } else if (terminalResult.error) {
      handleStreamError(assistantMessageId, prompt, terminalResult.error)
    }
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      clearTypingBuffer()
      const current = messages.value.find(
        (message) => message.id === assistantMessageId,
      )
      if (current?.state === 'streaming') {
        updateMessage(assistantMessageId, {
          content: current.content || '已停止本次回答。',
          state: 'stopped',
        })
      }
      streamStatus.value = '已停止生成'
    } else if (!terminalEventReceived) {
      clearTypingBuffer()
      lastFailedPrompt.value = prompt
      updateMessage(assistantMessageId, {
        content: getErrorMessage(error),
        state: 'error',
        retryable: true,
      })
      streamStatus.value = '连接失败'
    }
  } finally {
    isGenerating.value = false
    isStopping.value = false
    activeTaskId.value = null
    streamController = null
    clearTypingBuffer()
    if (terminalResult.done) {
      await refreshConversationList()
    }
    await scrollConversationToBottom()
    await nextTick()
    benchmarkStreamTelemetry?.renderComplete()
    benchmarkStreamTelemetry = null
    messageInput.value?.focus()
  }
}

function appendAssistantReasoning(messageId: string, delta: string): void {
  const message = messages.value.find((item) => item.id === messageId)
  if (!message) return
  updateMessage(messageId, {
    reasoning: `${message.reasoning || ''}${delta}`,
  })
  scheduleStreamFollow()
}

function appendActivity(
  messageId: string,
  activity: ProcessActivity,
): void {
  const message = messages.value.find((item) => item.id === messageId)
  if (!message) return
  const activities = [...(message.activities || [])]
  const index = activities.findIndex((item) => item.key === activity.key)
  if (index >= 0) {
    activities[index] = activity
  } else {
    activities.push(activity)
  }
  updateMessage(messageId, { activities })
  scheduleStreamFollow()
}

function appendToolResult(
  messageId: string,
  result: NanaToolResult,
): void {
  const message = messages.value.find((item) => item.id === messageId)
  if (!message) return
  const toolResults = [...(message.toolResults || [])]
  const index = toolResults.findIndex(
    (item) => item.traceNodeId === result.traceNodeId,
  )
  if (index >= 0) {
    toolResults[index] = result
  } else {
    toolResults.push(result)
  }
  updateMessage(messageId, { toolResults })
  scheduleStreamFollow()
}

function isJobSearchData(data: unknown): data is NanaJobSearchData {
  if (!data || typeof data !== 'object') return false
  const candidate = data as Partial<NanaJobSearchData>
  return (
    Array.isArray(candidate.items) &&
    typeof candidate.total === 'number' &&
    typeof candidate.page === 'number' &&
    typeof candidate.size === 'number' &&
    !!candidate.filters &&
    typeof candidate.filters === 'object'
  )
}

function jobSearchResults(
  message: ConversationMessage,
): NanaJobSearchData[] {
  return (message.toolResults || [])
    .filter(
      (result) =>
        result.toolName === 'job_search' &&
        result.status === 'SUCCESS' &&
        isJobSearchData(result.data),
    )
    .map((result) => result.data as NanaJobSearchData)
}

function isResumeDiagnosisData(
  data: unknown,
): data is NanaResumeDiagnosisData {
  if (!data || typeof data !== 'object') return false
  const candidate = data as Partial<NanaResumeDiagnosisData>
  return (
    typeof candidate.selectionRequired === 'boolean' &&
    Array.isArray(candidate.options)
  )
}

function resumeDiagnosisResults(
  message: ConversationMessage,
): NanaResumeDiagnosisData[] {
  return (message.toolResults || [])
    .filter(
      (result) =>
        result.toolName === 'resume_diagnosis' &&
        result.status === 'SUCCESS' &&
        isResumeDiagnosisData(result.data),
    )
    .map((result) => result.data as NanaResumeDiagnosisData)
}

async function activateSuggestion(
  suggestion: NanaToolSuggestion,
): Promise<void> {
  if (isGenerating.value) return
  if (suggestion.action === 'NAVIGATE' && suggestion.route) {
    await router.push(suggestion.route)
    return
  }
  if (
    suggestion.action === 'SEND_MESSAGE' &&
    suggestion.prompt &&
    canChat.value
  ) {
    await sendMessage(suggestion.prompt)
  }
}

function formatJobSalary(job: PublicJobSummary): string {
  if (job.salaryMin !== null && job.salaryMax !== null) {
    return `${job.salaryMin}-${job.salaryMax} 元/月`
  }
  return job.salaryDescription || '薪资面议'
}

async function openJobFromNana(jobId: number): Promise<void> {
  await router.push({
    name: 'public-job-detail',
    params: { jobId },
  })
}

async function openJobSearchFromNana(
  result: NanaJobSearchData,
): Promise<void> {
  const query: Record<string, string | string[]> = {
    page: '1',
    sort: 'NEWEST',
  }
  for (const key of [
    'keywords',
    'city',
    'salaryMin',
    'salaryMax',
    'company',
    'experience',
  ]) {
    const value = result.filters[key]
    if (typeof value === 'string' || typeof value === 'number') {
      query[key] = String(value)
    }
  }
  const education = result.filters.education
  if (
    result.filters.educationMode !== 'QUALIFIED' &&
    typeof education === 'string'
  ) {
    query.education = education
  }
  const requiredSkills = result.filters.requiredSkills
  if (Array.isArray(requiredSkills)) {
    query.skills = requiredSkills.filter(
      (item): item is string => typeof item === 'string',
    )
  }
  const preferredSkills = result.filters.preferredSkills
  if (
    !query.keywords &&
    Array.isArray(preferredSkills) &&
    typeof preferredSkills[0] === 'string'
  ) {
    query.keywords = preferredSkills[0]
  }
  const employmentTypes = result.filters.employmentTypes
  if (Array.isArray(employmentTypes)) {
    query.employmentType = employmentTypes.filter(
      (item): item is string => typeof item === 'string',
    )
  }
  await router.push({ name: 'public-jobs', query })
}

function finalizeActivities(
  messageId: string,
  state: 'complete' | 'error',
): void {
  const message = messages.value.find((item) => item.id === messageId)
  if (!message?.activities) return
  updateMessage(messageId, {
    activities: message.activities.map((activity) =>
      activity.state === 'running'
        ? { ...activity, state }
        : activity,
    ),
  })
  scheduleStreamFollow()
}

function handleStreamError(
  assistantMessageId: string,
  prompt: string,
  event: NanaErrorEvent,
): void {
  lastFailedPrompt.value = event.retryable ? prompt : ''
  finalizeActivities(assistantMessageId, 'error')
  updateMessage(assistantMessageId, {
    content: event.traceId
      ? `${event.message}（追踪号：${event.traceId}）`
      : event.message,
    state: 'error',
    retryable: event.retryable,
  })
  streamStatus.value = '回答未完成'
}

async function stopGeneration(): Promise<void> {
  if (!isGenerating.value || isStopping.value) return
  isStopping.value = true
  streamStatus.value = '正在停止'
  const taskId = activeTaskId.value
  try {
    if (taskId) {
      await cancelNanaTask(taskId)
    }
  } finally {
    streamController?.abort()
  }
}

function retryLastMessage(): void {
  if (!lastFailedPrompt.value || isGenerating.value) return
  void sendMessage(lastFailedPrompt.value)
}

function handleComposerKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Enter' || event.shiftKey) return
  event.preventDefault()
  if (canSend.value) {
    void sendMessage()
  }
}

onMounted(() => {
  placePetInitially()
  window.addEventListener('keydown', handleKeydown)
  window.addEventListener('pointermove', handlePointerMove)
  window.addEventListener('pointerup', handlePointerUp)
  window.addEventListener('pointercancel', handlePointerUp)
  window.addEventListener('resize', placePetInitially)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
  window.removeEventListener('pointermove', handlePointerMove)
  window.removeEventListener('pointerup', handlePointerUp)
  window.removeEventListener('pointercancel', handlePointerUp)
  window.removeEventListener('resize', placePetInitially)
  if (dragFrame) window.cancelAnimationFrame(dragFrame)
  if (autoScrollFrame) window.cancelAnimationFrame(autoScrollFrame)
  window.clearTimeout(snapTimer)
  clearTypingBuffer()
  if (activeTaskId.value) {
    void cancelNanaTask(activeTaskId.value)
  }
  streamController?.abort()
  historyController?.abort()
  clearDrawerClasses()
})
</script>

<template>
  <div class="nana-assistant">
    <button
      v-show="!isOpen"
      ref="launcher"
      class="nana-pet"
      :class="[
        `nana-pet--${dockSide}`,
        {
          'nana-pet--dragging': isDragging,
          'nana-pet--snapping': isSnapping,
        },
      ]"
      :style="petStyle"
      type="button"
      aria-label="和 NaNa 聊聊"
      aria-controls="nana-conversation"
      :aria-expanded="isOpen"
      @click="handleLauncherClick"
      @pointerdown="handlePointerDown"
    >
      <span
        class="nana-pet__message"
        aria-hidden="true"
      >
        <strong>Hi，我是 NaNa</strong>
        <small>有问题就来找我吧</small>
      </span>
      <span
        class="nana-pet__aura"
        aria-hidden="true"
      />
      <span
        class="nana-pet__model"
        aria-hidden="true"
      >
        <img
          :src="nanaRobot"
          alt=""
        >
      </span>
      <span
        class="nana-pet__thruster"
        aria-hidden="true"
      />
      <span
        class="nana-pet__online"
        aria-hidden="true"
      />
      <span
        class="nana-pet__shadow"
        aria-hidden="true"
      />
    </button>

    <Transition name="nana-drawer">
      <aside
        v-if="isOpen"
        id="nana-conversation"
        class="nana-drawer"
        :class="`nana-drawer--${dockSide}`"
        role="dialog"
        aria-modal="false"
        aria-labelledby="nana-title"
        @wheel="handleDrawerWheel"
      >
        <button
          class="nana-drawer__edge-close"
          type="button"
          aria-label="收起 NaNa 对话"
          title="收起 NaNa"
          @click="closeConversation"
        >
          <svg
            viewBox="0 0 24 24"
            aria-hidden="true"
          >
            <path d="m9 6 6 6-6 6" />
          </svg>
        </button>

        <header class="nana-drawer__header">
          <div class="nana-drawer__glow nana-drawer__glow--one" />
          <div class="nana-drawer__glow nana-drawer__glow--two" />
          <button
            ref="closeButton"
            class="nana-drawer__close"
            type="button"
            aria-label="关闭 NaNa 对话"
            @click="closeConversation"
          >
            <svg
              viewBox="0 0 24 24"
              aria-hidden="true"
            >
              <path d="m7 7 10 10M17 7 7 17" />
            </svg>
          </button>

          <div class="nana-drawer__brand">
            <span class="nana-drawer__avatar">
              <img
                :src="nanaRobot"
                alt=""
                aria-hidden="true"
              >
            </span>
            <div>
              <div class="nana-drawer__name">
                <h2 id="nana-title">
                  NaNa
                </h2>
                <span>AI 职业伙伴</span>
              </div>
              <p><i aria-hidden="true" /> 在线 · 随时陪你聊聊</p>
            </div>
          </div>

          <div class="nana-drawer__intro">
            <p>YOUR CAREER COPILOT</p>
            <h3>一起找到，更适合你的答案。</h3>
            <span>
              从职业方向到每一次重要选择，NaNa 会慢慢认识你，也会一直站在你这一边。
            </span>
          </div>
        </header>

        <main
          ref="drawerBody"
          class="nana-drawer__body"
          @scroll.passive="updateScrollFollowing"
        >
          <div
            v-if="canChat"
            class="nana-conversation-bar"
          >
            <button
              class="nana-conversation-bar__history"
              type="button"
              :aria-expanded="showHistory"
              aria-controls="nana-history-panel"
              @click="showHistory = !showHistory"
            >
              <svg
                viewBox="0 0 24 24"
                aria-hidden="true"
              >
                <path d="M4 12a8 8 0 1 0 2.3-5.7L4 8.6" />
                <path d="M4 4v4.6h4.6M12 8v4l2.8 1.7" />
              </svg>
              <span>
                <small>当前对话</small>
                <strong>{{ currentConversationTitle }}</strong>
              </span>
              <i aria-hidden="true">⌄</i>
            </button>
            <button
              class="nana-conversation-bar__new"
              type="button"
              :disabled="isHistoryLoading"
              @click="startNewConversation"
            >
              <span aria-hidden="true">＋</span>
              新对话
            </button>
          </div>

          <section
            v-if="canChat && showHistory"
            id="nana-history-panel"
            class="nana-history"
            aria-label="NaNa 历史对话"
          >
            <div class="nana-history__heading">
              <div>
                <strong>历史对话</strong>
                <small>刷新页面也能从这里接着聊</small>
              </div>
              <span>{{ conversations.length }} 条</span>
            </div>
            <p
              v-if="historyError"
              class="nana-history__error"
            >
              {{ historyError }}
            </p>
            <p
              v-else-if="isHistoryLoading && !historyLoaded"
              class="nana-history__empty"
            >
              正在找回你的对话…
            </p>
            <p
              v-else-if="conversations.length === 0"
              class="nana-history__empty"
            >
              还没有历史对话，从一个新问题开始吧。
            </p>
            <div
              v-else
              class="nana-history__list"
            >
              <div
                v-for="item in conversations"
                :key="item.conversationId"
                class="nana-history__item"
                :class="{
                  'is-active': item.conversationId === conversationId,
                }"
              >
                <button
                  class="nana-history__select"
                  type="button"
                  @click="loadConversation(item.conversationId)"
                >
                  <span>
                    <strong>{{ item.title }}</strong>
                    <small>
                      {{ item.lastMessagePreview || '等待继续对话' }}
                    </small>
                  </span>
                  <time :datetime="item.lastMessageAt">
                    {{ formatConversationTime(item.lastMessageAt) }}
                  </time>
                </button>
                <button
                  class="nana-history__delete"
                  type="button"
                  aria-label="删除这条对话"
                  @click="removeConversation($event, item.conversationId)"
                >
                  ×
                </button>
              </div>
            </div>
          </section>

          <div class="nana-drawer__day">
            <span>今天</span>
          </div>

          <div class="nana-message">
            <span class="nana-message__avatar">
              <img
                :src="nanaRobot"
                alt=""
                aria-hidden="true"
              >
            </span>
            <div>
              <small>NaNa</small>
              <div class="nana-message__bubble">
                <strong>你好呀，很高兴认识你 👋</strong>
                <p>
                  我的对话能力已经接通了。你可以先聊聊职业方向、求职困惑或面试准备。
                </p>
              </div>
            </div>
          </div>

          <div
            v-for="message in messages"
            :key="message.id"
            class="nana-message"
            :class="`nana-message--${message.role}`"
          >
            <span
              v-if="message.role === 'assistant'"
              class="nana-message__avatar"
            >
              <img
                :src="nanaRobot"
                alt=""
                aria-hidden="true"
              >
            </span>
            <div>
              <small>{{ message.role === 'assistant' ? 'NaNa' : '你' }}</small>
              <div
                class="nana-message__bubble"
                :class="{
                  'nana-message__bubble--error': message.state === 'error',
                  'nana-message__bubble--stopped': message.state === 'stopped',
                }"
              >
                <details
                  v-if="
                    message.role === 'assistant' &&
                      ((message.reasoning && message.reasoning.length > 0) ||
                        (message.activities && message.activities.length > 0))
                  "
                  class="nana-message__process"
                  :open="message.state === 'streaming'"
                >
                  <summary>
                    <span aria-hidden="true">✦</span>
                    执行过程
                    <small>
                      {{
                        message.state === 'streaming'
                          ? streamStatus
                          : '已完成'
                      }}
                    </small>
                  </summary>
                  <ol v-if="message.activities?.length">
                    <li
                      v-for="activity in message.activities"
                      :key="activity.key"
                      :class="`is-${activity.state}`"
                    >
                      <i aria-hidden="true" />
                      {{ activity.label }}
                    </li>
                  </ol>
                  <div
                    v-if="message.reasoning"
                    class="nana-message__reasoning"
                  >
                    <strong>深度思考</strong>
                    <NanaMarkdown :content="message.reasoning" />
                  </div>
                </details>
                <div
                  v-for="(result, resultIndex) in jobSearchResults(message)"
                  :key="`job-search-${message.id}-${resultIndex}`"
                  class="nana-job-results"
                >
                  <div class="nana-job-results__heading">
                    <span>
                      <i aria-hidden="true">⌕</i>
                      真实在招职位
                    </span>
                    <small>
                      共 {{ result.total }} 个匹配
                    </small>
                  </div>
                  <p
                    v-if="result.interpretation?.summary"
                    class="nana-job-results__interpretation"
                  >
                    {{ result.interpretation.summary }}
                  </p>
                  <div
                    v-if="result.items.length"
                    class="nana-job-results__list"
                  >
                    <button
                      v-for="job in result.items"
                      :key="job.jobId"
                      class="nana-job-card"
                      type="button"
                      @click="openJobFromNana(job.jobId)"
                    >
                      <span class="nana-job-card__topline">
                        <strong>{{ job.title }}</strong>
                        <span class="nana-job-card__signals">
                          <i v-if="typeof job.matchScore === 'number'">
                            匹配 {{ job.matchScore }}
                          </i>
                          <em>{{ formatJobSalary(job) }}</em>
                        </span>
                      </span>
                      <span class="nana-job-card__company">
                        {{ job.companyName }}
                      </span>
                      <span class="nana-job-card__meta">
                        <i>{{ job.city }}</i>
                        <i>
                          {{ experienceLevelLabels[job.experienceLevel] }}
                        </i>
                        <i>
                          {{ educationLevelLabels[job.educationLevel] }}
                        </i>
                      </span>
                      <span
                        v-if="job.tags.length"
                        class="nana-job-card__tags"
                      >
                        <i
                          v-for="tag in job.tags.slice(0, 3)"
                          :key="tag"
                        >
                          {{ tag }}
                        </i>
                      </span>
                      <span
                        v-if="job.matchReasons?.length"
                        class="nana-job-card__reasons"
                      >
                        <i
                          v-for="reason in job.matchReasons.slice(0, 3)"
                          :key="reason"
                        >
                          {{ reason }}
                        </i>
                      </span>
                      <span class="nana-job-card__action">
                        在左侧查看职位详情
                        <i aria-hidden="true">→</i>
                      </span>
                    </button>
                  </div>
                  <p
                    v-else
                    class="nana-job-results__empty"
                  >
                    当前条件下没有可见职位，可以换个城市或放宽技能条件。
                  </p>
                  <button
                    class="nana-job-results__all"
                    type="button"
                    @click="openJobSearchFromNana(result)"
                  >
                    在左侧职位大厅继续筛选
                    <span aria-hidden="true">↗</span>
                  </button>
                </div>
                <section
                  v-for="(result, resultIndex) in resumeDiagnosisResults(message)"
                  :key="`resume-diagnosis-${message.id}-${resultIndex}`"
                  class="nana-resume-diagnosis"
                >
                  <div class="nana-resume-diagnosis__heading">
                    <span aria-hidden="true">◈</span>
                    <div>
                      <strong>
                        {{
                          result.resumeTitle
                            ? `「${result.resumeTitle}」诊断报告`
                            : '选择要诊断的简历'
                        }}
                      </strong>
                      <small>
                        {{
                          result.selectionRequired
                            ? '确认版本后再开始，避免分析错误简历'
                            : '基于你已保存的真实简历生成'
                        }}
                      </small>
                    </div>
                  </div>
                  <div
                    v-if="result.markdown"
                    class="nana-resume-diagnosis__report"
                  >
                    <NanaMarkdown :content="result.markdown" />
                  </div>
                  <p
                    v-else-if="result.selectionRequired"
                    class="nana-resume-diagnosis__selection"
                  >
                    {{
                      result.options.length
                        ? `找到 ${result.options.length} 份可用简历，请从下方推荐中选择。`
                        : '还没有可诊断的简历，请先创建并完善一份。'
                    }}
                  </p>
                </section>
                <div class="nana-message__content">
                  <NanaMarkdown :content="message.content" />
                  <i
                    v-if="message.state === 'streaming'"
                    class="nana-message__cursor"
                    aria-label="正在生成"
                  />
                </div>
                <section
                  v-if="
                    message.role === 'assistant' &&
                      message.state === 'complete' &&
                      message.suggestions?.length
                  "
                  class="nana-suggestions nana-suggestions--followup"
                  aria-label="接下来可以做"
                >
                  <strong>接下来可以</strong>
                  <div>
                    <button
                      v-for="suggestion in message.suggestions"
                      :key="suggestion.id"
                      type="button"
                      :disabled="isGenerating"
                      @click="activateSuggestion(suggestion)"
                    >
                      <span>{{ suggestion.label }}</span>
                      <small>{{ suggestion.description }}</small>
                      <i aria-hidden="true">→</i>
                    </button>
                  </div>
                </section>
                <button
                  v-if="
                    message.state === 'error' &&
                      message.retryable &&
                      lastFailedPrompt
                  "
                  class="nana-message__retry"
                  type="button"
                  @click="retryLastMessage"
                >
                  重新生成
                </button>
              </div>
            </div>
          </div>

          <div
            v-if="messages.length === 0"
            class="nana-promise"
          >
            <div class="nana-promise__icon">
              <svg
                viewBox="0 0 24 24"
                aria-hidden="true"
              >
                <path d="M12 3.5 14.1 9l5.4 2.1-5.4 2.1-2.1 5.3-2.1-5.3-5.4-2.1L9.9 9 12 3.5Z" />
                <path d="m18.3 3 .7 1.8 1.8.7-1.8.7-.7 1.8-.7-1.8-1.8-.7 1.8-.7.7-1.8Z" />
              </svg>
            </div>
            <div>
              <strong>
                {{ canChat ? 'NaNa 已准备好' : '登录后开启对话' }}
              </strong>
              <p>
                {{
                  canChat
                    ? '现在可以进行真实的流式 AI 对话。'
                    : '登录研途伴侣账号后，NaNa 就能陪你聊聊。'
                }}
              </p>
            </div>
            <button
              v-if="!isAuthenticated"
              class="nana-promise__login"
              type="button"
              @click="goToLogin"
            >
              去登录
              <span aria-hidden="true">→</span>
            </button>
            <span v-else>{{ canChat ? '在线' : '暂不可用' }}</span>
          </div>

          <section
            v-if="messages.length === 0 && canChat"
            class="nana-suggestions nana-suggestions--opening"
            aria-label="NaNa 推荐工具"
          >
            <div class="nana-suggestions__heading">
              <span aria-hidden="true">✦</span>
              <div>
                <strong>试试 NaNa 的能力</strong>
                <small>直接点击，NaNa 会替你完成下一步</small>
              </div>
            </div>
            <div>
              <button
                v-for="suggestion in openingSuggestions"
                :key="suggestion.id"
                type="button"
                @click="activateSuggestion(suggestion)"
              >
                <span>{{ suggestion.label }}</span>
                <small>{{ suggestion.description }}</small>
                <i aria-hidden="true">→</i>
              </button>
            </div>
          </section>

          <button
            v-if="showScrollToBottom"
            class="nana-scroll-follow"
            type="button"
            @click="resumeStreamFollow"
          >
            回到最新消息
            <span aria-hidden="true">↓</span>
          </button>
        </main>

        <footer class="nana-composer">
          <button
            class="nana-composer__thinking"
            type="button"
            :class="{ 'is-active': deepThinking }"
            :aria-pressed="deepThinking"
            title="开启后展示模型返回的真实思考内容"
            :disabled="isGenerating || !canChat"
            @click="deepThinking = !deepThinking"
          >
            <span aria-hidden="true">✦</span>
            深度思考
          </button>
          <div class="nana-composer__field">
            <label
              class="sr-only"
              for="nana-message-input"
            >
              给 NaNa 发送消息
            </label>
            <textarea
              id="nana-message-input"
              ref="messageInput"
              v-model="draft"
              rows="1"
              maxlength="4000"
              :disabled="!canChat || isGenerating"
              :placeholder="composerPlaceholder"
              @keydown="handleComposerKeydown"
            />
            <button
              v-if="isGenerating"
              class="nana-composer__stop"
              type="button"
              :disabled="isStopping"
              aria-label="停止生成"
              @click="stopGeneration"
            >
              <svg
                viewBox="0 0 24 24"
                aria-hidden="true"
              >
                <rect
                  x="7"
                  y="7"
                  width="10"
                  height="10"
                  rx="2"
                />
              </svg>
            </button>
            <button
              v-else
              type="button"
              :disabled="!canSend"
              aria-label="发送消息"
              @click="sendMessage()"
            >
              <svg
                viewBox="0 0 24 24"
                aria-hidden="true"
              >
                <path d="m5 12 14-7-4 14-3-6-7-1Z" />
                <path d="m12 13 7-8" />
              </svg>
            </button>
          </div>
          <p>
            <span aria-hidden="true">✦</span>
            {{ composerHint }}
          </p>
        </footer>
      </aside>
    </Transition>
  </div>
</template>
