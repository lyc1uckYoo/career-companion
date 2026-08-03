import { httpClient } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  ChatContact,
  ChatMessage,
  ChatPage,
  ChatPrincipalType,
  ChatSendRequest,
  ChatThread,
} from '../../types/chat'

async function data<T>(request: Promise<{ data: ApiSuccessPayload<T> }>): Promise<T> {
  return (await request).data.data
}

export function listChatContacts(): Promise<ChatContact[]> {
  return data(httpClient.get('/chat/contacts'))
}

export function listChatThreads(): Promise<ChatPage<ChatThread>> {
  return data(httpClient.get('/chat/threads', { params: { page: 1, size: 100 } }))
}

export function listChatMessages(
  targetType: ChatPrincipalType,
  targetId: number,
): Promise<ChatPage<ChatMessage>> {
  return data(
    httpClient.get(`/chat/conversations/${targetType}/${targetId}/messages`, {
      params: { page: 1, size: 100 },
    }),
  )
}

export function sendChatMessage(request: ChatSendRequest): Promise<ChatMessage> {
  return data(httpClient.post('/chat/messages', request))
}

export async function readChatConversation(
  targetType: ChatPrincipalType,
  targetId: number,
): Promise<void> {
  await httpClient.put(`/chat/conversations/${targetType}/${targetId}/read`)
}

export async function deleteChatMessage(messageId: number): Promise<void> {
  await httpClient.delete(`/chat/messages/${messageId}`)
}
