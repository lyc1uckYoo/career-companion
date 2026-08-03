import type { PrincipalType } from './auth'

export type ChatPrincipalType = Exclude<PrincipalType, 'ADMIN'>

export interface ChatContact {
  targetType: ChatPrincipalType
  targetId: number
  displayName: string
}

export interface ChatThread extends ChatContact {
  lastContent: string
  lastMessageAt: string
  unreadCount: number
}

export interface ChatMessage {
  id: number
  clientMessageId: string
  senderType: ChatPrincipalType
  senderId: number
  receiverType: ChatPrincipalType
  receiverId: number
  content: string
  readAt: string | null
  createdAt: string
}

export interface ChatPage<T> {
  items: T[]
  page: number
  size: number
  total: number
}

export interface ChatSendRequest {
  clientMessageId: string
  receiverType: ChatPrincipalType
  receiverId: number
  content: string
}
