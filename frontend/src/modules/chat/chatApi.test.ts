import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  deleteChatMessage,
  listChatMessages,
  readChatConversation,
  sendChatMessage,
} from './chatApi'

const { get, post, put, remove } = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  remove: vi.fn(),
}))

vi.mock('../../services/httpClient', () => ({
  httpClient: { get, post, put, delete: remove },
}))

describe('chat API contracts', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
    put.mockReset()
    remove.mockReset()
    get.mockResolvedValue({
      data: {
        code: 'OK',
        message: 'Success',
        data: { items: [], page: 1, size: 100, total: 0 },
        traceId: 'chat-test',
      },
    })
    post.mockResolvedValue({
      data: {
        code: 'OK',
        message: 'Success',
        data: { id: 1 },
        traceId: 'chat-test',
      },
    })
  })

  it('uses one shared applicant-enterprise conversation contract', async () => {
    await listChatMessages('ENTERPRISE', 202)
    await sendChatMessage({
      clientMessageId: 'client-001',
      receiverType: 'ENTERPRISE',
      receiverId: 202,
      content: 'hello',
    })
    await readChatConversation('ENTERPRISE', 202)
    await deleteChatMessage(301)

    expect(get).toHaveBeenCalledWith(
      '/chat/conversations/ENTERPRISE/202/messages',
      { params: { page: 1, size: 100 } },
    )
    expect(post).toHaveBeenCalledWith('/chat/messages', {
      clientMessageId: 'client-001',
      receiverType: 'ENTERPRISE',
      receiverId: 202,
      content: 'hello',
    })
    expect(put).toHaveBeenCalledWith(
      '/chat/conversations/ENTERPRISE/202/read',
    )
    expect(remove).toHaveBeenCalledWith('/chat/messages/301')
  })
})
