import { beforeEach, describe, expect, it, vi } from 'vitest'
import { httpClient } from '../../services/httpClient'
import {
  createKnowledgeBase,
  listKnowledgeBases,
  queryKnowledge,
  uploadKnowledgeDocument,
} from './knowledgeApi'

vi.mock('../../services/httpClient', async () => {
  const actual = await vi.importActual('../../services/httpClient')
  return {
    ...actual,
    httpClient: {
      get: vi.fn(),
      post: vi.fn(),
    },
  }
})

describe('knowledge administrator API contracts', () => {
  beforeEach(() => vi.clearAllMocks())

  it('uses wrapped administrator and query endpoints', async () => {
    vi.mocked(httpClient.get).mockResolvedValue({
      data: { data: [] },
    })
    vi.mocked(httpClient.post)
      .mockResolvedValueOnce({ data: { data: { id: 1 } } })
      .mockResolvedValueOnce({ data: { data: { id: 'task-1' } } })
      .mockResolvedValueOnce({
        data: { data: { answer: '回答', citations: [], channels: [] } },
      })

    await listKnowledgeBases()
    await createKnowledgeBase({
      name: '求职帮助',
      description: '求职者指南',
      visibility: 'APPLICANT',
    })
    await uploadKnowledgeDocument(
      1,
      new File(['# guide'], 'guide.md', { type: 'text/markdown' }),
      'https://career.test/help/guide',
    )
    await queryKnowledge({
      query: '怎样投递职位',
      knowledgeBaseIds: [1],
      topK: 6,
    })

    expect(httpClient.get).toHaveBeenCalledWith(
      '/admin/knowledge-bases',
      {},
    )
    expect(httpClient.post).toHaveBeenNthCalledWith(
      1,
      '/admin/knowledge-bases',
      {
        name: '求职帮助',
        description: '求职者指南',
        visibility: 'APPLICANT',
      },
      {},
    )
    expect(httpClient.post).toHaveBeenNthCalledWith(
      3,
      '/knowledge/query',
      {
        query: '怎样投递职位',
        knowledgeBaseIds: [1],
        topK: 6,
      },
      {},
    )
  })
})
