import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  KnowledgeBase,
  KnowledgeBaseDetail,
  KnowledgeBaseVisibility,
  KnowledgeQueryResponse,
  KnowledgeTask,
} from '../../types/knowledge'

export async function listKnowledgeBases(
  signal?: AbortSignal,
): Promise<KnowledgeBase[]> {
  const response = await httpClient.get<ApiSuccessPayload<KnowledgeBase[]>>(
    '/admin/knowledge-bases',
    requestConfig(signal),
  )
  return response.data.data
}

export async function getKnowledgeBase(
  baseId: number,
  signal?: AbortSignal,
): Promise<KnowledgeBaseDetail> {
  const response = await httpClient.get<
    ApiSuccessPayload<KnowledgeBaseDetail>
  >(`/admin/knowledge-bases/${baseId}`, requestConfig(signal))
  return response.data.data
}

export async function createKnowledgeBase(
  payload: {
    name: string
    description: string | null
    visibility: KnowledgeBaseVisibility
  },
  signal?: AbortSignal,
): Promise<KnowledgeBase> {
  const response = await httpClient.post<ApiSuccessPayload<KnowledgeBase>>(
    '/admin/knowledge-bases',
    payload,
    requestConfig(signal),
  )
  return response.data.data
}

export async function uploadKnowledgeDocument(
  baseId: number,
  file: File,
  sourceUrl?: string,
  signal?: AbortSignal,
): Promise<KnowledgeTask> {
  const form = new FormData()
  form.append('file', file)
  if (sourceUrl?.trim()) form.append('sourceUrl', sourceUrl.trim())
  const response = await httpClient.post<ApiSuccessPayload<KnowledgeTask>>(
    `/admin/knowledge-bases/${baseId}/documents`,
    form,
    requestConfig(signal),
  )
  return response.data.data
}

export async function reindexKnowledgeDocument(
  baseId: number,
  documentId: number,
  signal?: AbortSignal,
): Promise<KnowledgeTask> {
  const response = await httpClient.post<ApiSuccessPayload<KnowledgeTask>>(
    `/admin/knowledge-bases/${baseId}/documents/${documentId}/reindex`,
    null,
    requestConfig(signal),
  )
  return response.data.data
}

export async function deleteKnowledgeDocument(
  baseId: number,
  documentId: number,
  signal?: AbortSignal,
): Promise<void> {
  await httpClient.delete(
    `/admin/knowledge-bases/${baseId}/documents/${documentId}`,
    requestConfig(signal),
  )
}

export async function getKnowledgeTask(
  taskId: string,
  signal?: AbortSignal,
): Promise<KnowledgeTask> {
  const response = await httpClient.get<ApiSuccessPayload<KnowledgeTask>>(
    `/admin/knowledge-bases/tasks/${taskId}`,
    requestConfig(signal),
  )
  return response.data.data
}

export async function queryKnowledge(
  payload: {
    query: string
    knowledgeBaseIds?: number[]
    topK?: number
  },
  signal?: AbortSignal,
): Promise<KnowledgeQueryResponse> {
  const response = await httpClient.post<
    ApiSuccessPayload<KnowledgeQueryResponse>
  >('/knowledge/query', payload, requestConfig(signal))
  return response.data.data
}
