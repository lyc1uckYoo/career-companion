import { Client } from '@stomp/stompjs'
import { readAccessToken } from '../../services/sessionStorage'
import type { ChatMessage, ChatSendRequest } from '../../types/chat'

export function connectChatSocket(
  onMessage: (message: ChatMessage) => void,
  onConnectionChange: (connected: boolean) => void,
): Client | null {
  const token = readAccessToken()
  if (!token) return null

  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  const client = new Client({
    brokerURL: `${protocol}//${window.location.host}/ws/chat`,
    connectHeaders: { Authorization: `Bearer ${token}` },
    reconnectDelay: 2_000,
    heartbeatIncoming: 10_000,
    heartbeatOutgoing: 10_000,
    onConnect: () => {
      onConnectionChange(true)
      client.subscribe('/user/queue/chat', (frame) => {
        onMessage(JSON.parse(frame.body) as ChatMessage)
      })
    },
    onDisconnect: () => onConnectionChange(false),
    onWebSocketClose: () => onConnectionChange(false),
  })
  client.activate()
  return client
}

export function publishChatMessage(
  client: Client,
  request: ChatSendRequest,
): boolean {
  if (!client.connected) return false
  client.publish({
    destination: '/app/chat.send',
    body: JSON.stringify(request),
  })
  return true
}
