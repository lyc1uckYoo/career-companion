<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import type { Client } from '@stomp/stompjs'
import { authStore } from '../../stores/authStore'
import { getErrorMessage } from '../../services/httpClient'
import type { ChatContact, ChatMessage, ChatPrincipalType, ChatSendRequest, ChatThread } from '../../types/chat'
import { deleteChatMessage, listChatContacts, listChatMessages, listChatThreads, readChatConversation, sendChatMessage } from './chatApi'
import { connectChatSocket, publishChatMessage } from './chatSocket'

const contacts = ref<ChatContact[]>([])
const threads = ref<ChatThread[]>([])
const selected = ref<ChatContact | null>(null)
const messages = ref<ChatMessage[]>([])
const content = ref('')
const loading = ref(true)
const error = ref('')
const connected = ref(false)
let socket: Client | null = null

const principal = computed(() => authStore.state.session?.principal)
const people = computed(() => {
  const items = new Map<string, ChatContact & Partial<ChatThread>>()
  contacts.value.forEach((item) => items.set(key(item.targetType, item.targetId), item))
  threads.value.forEach((item) => items.set(key(item.targetType, item.targetId), item))
  return [...items.values()]
})

function key(type: ChatPrincipalType, id: number): string {
  return `${type}:${id}`
}

function otherSide(message: ChatMessage): { type: ChatPrincipalType; id: number } {
  const own = principal.value
  const sent = own && message.senderType === own.principalType && message.senderId === own.principalId
  return sent
    ? { type: message.receiverType, id: message.receiverId }
    : { type: message.senderType, id: message.senderId }
}

async function mergeMessage(message: ChatMessage): Promise<void> {
  const other = otherSide(message)
  if (selected.value?.targetType === other.type && selected.value.targetId === other.id) {
    if (!messages.value.some((item) => item.id === message.id)) {
      messages.value.push(message)
      messages.value.sort((left, right) => left.id - right.id)
    }
    if (message.receiverId === principal.value?.principalId) {
      await readChatConversation(other.type, other.id)
    }
  }
  await refreshThreads()
}

async function refreshThreads(): Promise<void> {
  threads.value = (await listChatThreads()).items
}

async function choose(contact: ChatContact): Promise<void> {
  selected.value = contact
  error.value = ''
  try {
    messages.value = [...(await listChatMessages(contact.targetType, contact.targetId)).items].reverse()
    await readChatConversation(contact.targetType, contact.targetId)
    await refreshThreads()
  } catch (reason) {
    error.value = getErrorMessage(reason)
  }
}

async function send(): Promise<void> {
  if (!selected.value || !content.value.trim()) return
  const request: ChatSendRequest = {
    clientMessageId: crypto.randomUUID(),
    receiverType: selected.value.targetType,
    receiverId: selected.value.targetId,
    content: content.value.trim(),
  }
  content.value = ''
  try {
    if (!socket || !publishChatMessage(socket, request)) {
      await mergeMessage(await sendChatMessage(request))
    }
  } catch (reason) {
    content.value = request.content
    error.value = getErrorMessage(reason)
  }
}

async function remove(messageId: number): Promise<void> {
  try {
    await deleteChatMessage(messageId)
    messages.value = messages.value.filter((item) => item.id !== messageId)
    await refreshThreads()
  } catch (reason) {
    error.value = getErrorMessage(reason)
  }
}

function mine(message: ChatMessage): boolean {
  return message.senderType === principal.value?.principalType &&
    message.senderId === principal.value?.principalId
}

onMounted(async () => {
  try {
    const [loadedContacts, loadedThreads] = await Promise.all([
      listChatContacts(),
      listChatThreads().then((page) => page.items),
    ])
    contacts.value = loadedContacts
    threads.value = loadedThreads
    socket = connectChatSocket(mergeMessage, (value) => { connected.value = value })
    if (people.value[0]) await choose(people.value[0])
  } catch (reason) {
    error.value = getErrorMessage(reason)
  } finally {
    loading.value = false
  }
})

onUnmounted(() => { void socket?.deactivate() })
</script>

<template>
  <section class="chat-page">
    <header class="chat-heading">
      <div>
        <p class="eyebrow">
          PRIVATE CHAT
        </p>
        <h1>招聘沟通</h1>
        <p>与招聘双方实时沟通，离线期间的消息也会为你保留。</p>
      </div>
      <span :class="['connection', { online: connected }]">
        {{ connected ? '实时连接' : '离线模式' }}
      </span>
    </header>
    <p
      v-if="error"
      class="form-message form-message--error"
    >
      {{ error }}
    </p>
    <div
      v-if="loading"
      class="empty"
    >
      正在加载会话…
    </div>
    <div
      v-else
      class="chat-layout"
    >
      <aside class="contacts">
        <button
          v-for="person in people"
          :key="key(person.targetType, person.targetId)"
          :class="{ active: selected?.targetType === person.targetType && selected?.targetId === person.targetId }"
          type="button"
          @click="choose(person)"
        >
          <strong>{{ person.displayName }}</strong>
          <small v-if="person.lastContent">{{ person.lastContent }}</small>
          <b v-if="Number(person.unreadCount)">{{ person.unreadCount }}</b>
        </button>
        <p v-if="people.length === 0">
          产生真实投递关系后即可开始沟通。
        </p>
      </aside>
      <article class="conversation">
        <template v-if="selected">
          <header><strong>{{ selected.displayName }}</strong></header>
          <div class="messages">
            <p v-if="messages.length === 0">
              暂无消息，可以开始沟通。
            </p>
            <div
              v-for="message in messages"
              :key="message.id"
              :class="['message', { mine: mine(message) }]"
            >
              <div>
                <p>{{ message.content }}</p>
                <small>{{ new Date(message.createdAt).toLocaleString() }}</small>
                <button
                  type="button"
                  @click="remove(message.id)"
                >
                  删除
                </button>
              </div>
            </div>
          </div>
          <form
            class="composer"
            @submit.prevent="send"
          >
            <textarea
              v-model="content"
              maxlength="2000"
              rows="3"
              placeholder="输入消息"
              @keydown.ctrl.enter.prevent="send"
            />
            <button
              class="button button--primary"
              type="submit"
              :disabled="!content.trim()"
            >
              发送
            </button>
          </form>
        </template>
        <div
          v-else
          class="empty"
        >
          请选择沟通对象。
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.chat-page{display:grid;gap:20px}.chat-heading{display:flex;align-items:center;justify-content:space-between}.chat-heading h1{margin:4px 0}.chat-heading p{margin:0;color:#64748b}.eyebrow{color:#3563e9!important;font-size:12px;font-weight:800;letter-spacing:.12em}.connection{padding:8px 12px;border-radius:999px;background:#f1f5f9;color:#64748b}.connection.online{background:#dcfce7;color:#166534}.chat-layout{display:grid;grid-template-columns:minmax(220px,300px) 1fr;min-height:620px;border:1px solid #dbe4ef;border-radius:18px;overflow:hidden;background:#fff}.contacts{padding:14px;border-right:1px solid #e2e8f0;background:#f8fafc;overflow:auto}.contacts button{position:relative;display:grid;width:100%;gap:5px;padding:14px;border:0;border-radius:12px;text-align:left;background:transparent;cursor:pointer}.contacts button:hover,.contacts button.active{background:#e8efff}.contacts small{overflow:hidden;color:#64748b;text-overflow:ellipsis;white-space:nowrap}.contacts b{position:absolute;top:10px;right:10px;padding:2px 6px;border-radius:10px;color:#fff;background:#dc2626}.conversation{display:grid;grid-template-rows:auto 1fr auto;min-width:0}.conversation>header{padding:18px 22px;border-bottom:1px solid #e2e8f0}.messages{padding:22px;overflow:auto;background:#f8fafc}.message{display:flex;margin-bottom:14px}.message.mine{justify-content:flex-end}.message>div{max-width:75%;padding:12px 14px;border-radius:14px;background:#fff;box-shadow:0 2px 10px #0f172a14}.message.mine>div{color:#fff;background:#3563e9}.message p{margin:0 0 5px;white-space:pre-wrap;overflow-wrap:anywhere}.message button{margin-left:10px;border:0;color:inherit;background:transparent;cursor:pointer}.composer{display:flex;align-items:flex-end;gap:12px;padding:18px;border-top:1px solid #e2e8f0}.composer textarea{flex:1;padding:12px;border:1px solid #cbd5e1;border-radius:12px}.empty{display:grid;min-height:180px;place-items:center;color:#64748b}@media(max-width:760px){.chat-layout{grid-template-columns:1fr}.contacts{max-height:220px;border-right:0;border-bottom:1px solid #e2e8f0}.conversation{min-height:520px}}
</style>
