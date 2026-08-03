import { httpClient, requestConfig } from '../../services/httpClient'
import type { ApiSuccessPayload } from '../../types/api'
import type {
  CommunityCategoryCount,
  CommunityCenterStats,
  CommunityComment,
  CommunityEditablePost,
  CommunityInteractionState,
  CommunityPage,
  CommunityPostDetail,
  CommunityPostInput,
  CommunityPostSummary,
  CommunitySort,
  CommunityStats,
  CommunityTagCount,
  CommunityUserBrief,
} from '../../types/community'

async function data<T>(promise: Promise<{ data: ApiSuccessPayload<T> }>): Promise<T> {
  return (await promise).data.data
}

export function listCommunityPosts(
  params: {
    page: number
    size: number
    categoryId?: number
    keyword?: string
    tag?: string
    sort?: CommunitySort
  },
  signal?: AbortSignal,
): Promise<CommunityPage<CommunityPostSummary>> {
  return data(
    httpClient.get('/community/posts', {
      ...requestConfig(signal),
      params,
    }),
  )
}

export function getCommunityPost(
  postId: number,
  signal?: AbortSignal,
): Promise<CommunityPostDetail> {
  return data(
    httpClient.get(`/community/posts/${postId}`, requestConfig(signal)),
  )
}

export function listCommunityComments(
  postId: number,
  signal?: AbortSignal,
): Promise<CommunityPage<CommunityComment>> {
  return data(
    httpClient.get(`/community/posts/${postId}/comments`, {
      ...requestConfig(signal),
      params: { page: 1, size: 50 },
    }),
  )
}

export function getCommunityCategories(
  signal?: AbortSignal,
): Promise<CommunityCategoryCount[]> {
  return data(
    httpClient.get('/community/categories', requestConfig(signal)),
  )
}

export function getCommunityHotTags(
  signal?: AbortSignal,
): Promise<CommunityTagCount[]> {
  return data(httpClient.get('/community/hot-tags', requestConfig(signal)))
}

export function getCommunityStats(
  signal?: AbortSignal,
): Promise<CommunityStats> {
  return data(httpClient.get('/community/stats', requestConfig(signal)))
}

export function createCommunityPost(input: CommunityPostInput): Promise<number> {
  return data(httpClient.post('/applicant/community/posts', input))
}

export function getOwnedCommunityPost(
  postId: number,
): Promise<CommunityEditablePost> {
  return data(httpClient.get(`/applicant/community/posts/${postId}`))
}

export function updateCommunityPost(
  postId: number,
  input: CommunityPostInput,
): Promise<void> {
  return data(httpClient.put(`/applicant/community/posts/${postId}`, input))
}

export function deleteCommunityPost(postId: number): Promise<void> {
  return data(httpClient.delete(`/applicant/community/posts/${postId}`))
}

export function createCommunityComment(
  postId: number,
  input: { content: string; parentId?: number },
): Promise<number> {
  return data(
    httpClient.post(`/applicant/community/posts/${postId}/comments`, input),
  )
}

export function setCommunityPostLiked(
  postId: number,
  active: boolean,
): Promise<CommunityInteractionState> {
  return data(
    active
      ? httpClient.put(`/applicant/community/posts/${postId}/like`)
      : httpClient.delete(`/applicant/community/posts/${postId}/like`),
  )
}

export function setCommunityPostFavorited(
  postId: number,
  active: boolean,
): Promise<CommunityInteractionState> {
  return data(
    active
      ? httpClient.put(`/applicant/community/posts/${postId}/favorite`)
      : httpClient.delete(`/applicant/community/posts/${postId}/favorite`),
  )
}

export function setCommunityUserFollowed(
  userId: number,
  active: boolean,
): Promise<CommunityInteractionState> {
  return data(
    active
      ? httpClient.put(`/applicant/community/follows/${userId}`)
      : httpClient.delete(`/applicant/community/follows/${userId}`),
  )
}

export function getCommunityCenterStats(): Promise<CommunityCenterStats> {
  return data(httpClient.get('/applicant/community/center/stats'))
}

export function listOwnedCommunityPosts(
  status?: 'DRAFT' | 'PUBLISHED',
): Promise<CommunityPage<CommunityEditablePost>> {
  return data(
    httpClient.get('/applicant/community/center/posts', {
      params: { page: 1, size: 50, status },
    }),
  )
}

export function listFavoriteCommunityPosts(): Promise<
  CommunityPage<CommunityPostSummary>
> {
  return data(
    httpClient.get('/applicant/community/center/favorites', {
      params: { page: 1, size: 50 },
    }),
  )
}

export function listCommunityHistory(): Promise<
  CommunityPage<CommunityPostSummary>
> {
  return data(
    httpClient.get('/applicant/community/center/history', {
      params: { page: 1, size: 50 },
    }),
  )
}

export function clearCommunityHistory(): Promise<void> {
  return data(httpClient.delete('/applicant/community/center/history'))
}

export function listCommunityFollowing(): Promise<
  CommunityPage<CommunityUserBrief>
> {
  return data(
    httpClient.get('/applicant/community/center/following', {
      params: { page: 1, size: 50 },
    }),
  )
}

export function listCommunityFollowers(): Promise<
  CommunityPage<CommunityUserBrief>
> {
  return data(
    httpClient.get('/applicant/community/center/followers', {
      params: { page: 1, size: 50 },
    }),
  )
}
