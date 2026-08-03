import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import AdminKnowledgePage from './AdminKnowledgePage.vue'
import {
  getKnowledgeBase,
  listKnowledgeBases,
  queryKnowledge,
} from './knowledgeApi'

vi.mock('./knowledgeApi', () => ({
  createKnowledgeBase: vi.fn(),
  deleteKnowledgeDocument: vi.fn(),
  getKnowledgeBase: vi.fn(),
  getKnowledgeTask: vi.fn(),
  listKnowledgeBases: vi.fn(),
  queryKnowledge: vi.fn(),
  reindexKnowledgeDocument: vi.fn(),
  uploadKnowledgeDocument: vi.fn(),
}))

const base = {
  id: 1,
  name: '平台公共帮助',
  description: '所有登录用户可见',
  collectionName: 'career_knowledge_chunks',
  visibility: 'AUTHENTICATED' as const,
  createdAt: '2026-07-29T12:00:00Z',
  updatedAt: '2026-07-29T12:00:00Z',
}

describe('AdminKnowledgePage', () => {
  beforeEach(() => {
    vi.mocked(listKnowledgeBases).mockResolvedValue([base])
    vi.mocked(getKnowledgeBase).mockResolvedValue({
      knowledgeBase: base,
      documents: [
        {
          id: 9,
          knowledgeBaseId: 1,
          name: '用户协议演示版.md',
          sourceUrl: 'https://career.test/legal/terms',
          currentVersionId: 3,
          status: 'INDEXED',
          createdAt: '2026-07-29T12:00:00Z',
          updatedAt: '2026-07-29T12:00:00Z',
        },
      ],
    })
    vi.mocked(queryKnowledge).mockResolvedValue({
      answer: '职位信息必须真实、完整并可验证。[1]',
      queryPlan: {
        originalQuery: '职位发布规则',
        standaloneQuery: '企业职位发布规则',
        subQuestions: ['企业职位发布规则'],
        keywords: ['企业', '职位', '规则'],
        contextCompleted: true,
        reasoning: '补全企业场景',
      },
      citations: [
        {
          citationNumber: 1,
          chunkId: 'chunk-1',
          score: 0.92,
          snippet: '职位名称、职责和任职要求必须真实。',
          knowledgeBaseId: 1,
          knowledgeBaseName: '平台公共帮助',
          documentId: 9,
          documentVersionId: 3,
          chunkIndex: 0,
          documentName: '职位发布规范.md',
          sourceUrl: 'https://career.test/rules/jobs',
          channelScores: { KEYWORD: 1 },
        },
      ],
      channels: [
        {
          channel: 'KEYWORD',
          status: 'SUCCEEDED',
          hitCount: 1,
          elapsedMs: 12,
          error: null,
        },
      ],
      elapsedMs: 80,
    })
  })

  it('shows persisted documents and observable retrieval evidence', async () => {
    const wrapper = mount(AdminKnowledgePage)
    await flushPromises()

    expect(wrapper.text()).toContain('用户协议演示版.md')
    await wrapper.get('textarea[name="knowledgeQuery"]').setValue(
      '职位发布规则',
    )
    await wrapper.get('form[data-testid="knowledge-query"]').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('企业职位发布规则')
    expect(wrapper.text()).toContain('KEYWORD')
    expect(wrapper.text()).toContain('职位发布规范.md')
    expect(wrapper.text()).toContain('职位信息必须真实')
    wrapper.unmount()
  })
})
