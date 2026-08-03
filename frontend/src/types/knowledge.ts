export type KnowledgeBaseVisibility =
  | 'AUTHENTICATED'
  | 'APPLICANT'
  | 'ENTERPRISE'
  | 'ADMIN'
  | 'RESTRICTED'

export interface KnowledgeBase {
  id: number
  name: string
  description: string | null
  collectionName: string
  visibility: KnowledgeBaseVisibility
  createdAt: string
  updatedAt: string
}

export interface KnowledgeDocument {
  id: number
  knowledgeBaseId: number
  name: string
  sourceUrl: string | null
  currentVersionId: number | null
  status: 'UPLOADED' | 'PROCESSING' | 'INDEXED' | 'FAILED'
  createdAt: string
  updatedAt: string
}

export interface KnowledgeBaseDetail {
  knowledgeBase: KnowledgeBase
  documents: KnowledgeDocument[]
}

export interface KnowledgeTask {
  id: string
  knowledgeBaseId: number
  documentId: number
  documentVersionId: number
  operationType: 'ADD' | 'UPDATE' | 'REINDEX'
  status: 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'SKIPPED'
  errorCode: string | null
  errorMessage: string | null
  startedAt: string
  completedAt: string | null
}

export interface KnowledgeQueryPlan {
  originalQuery: string
  standaloneQuery: string
  subQuestions: string[]
  keywords: string[]
  contextCompleted: boolean
  reasoning: string
}

export interface KnowledgeCitation {
  citationNumber: number
  chunkId: string
  score: number
  snippet: string
  knowledgeBaseId: number
  knowledgeBaseName: string
  documentId: number
  documentVersionId: number
  chunkIndex: number
  documentName: string
  sourceUrl: string | null
  channelScores: Record<string, number>
}

export interface KnowledgeChannelTrace {
  channel: string
  status: string
  hitCount: number
  elapsedMs: number
  error: string | null
}

export interface KnowledgeQueryResponse {
  answer: string
  queryPlan: KnowledgeQueryPlan
  citations: KnowledgeCitation[]
  channels: KnowledgeChannelTrace[]
  elapsedMs: number
}
