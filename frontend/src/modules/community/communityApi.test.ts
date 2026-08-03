import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  createCommunityComment,
  createCommunityPost,
  listCommunityPosts,
  listOwnedCommunityPosts,
  setCommunityPostFavorited,
  setCommunityPostLiked,
  setCommunityUserFollowed,
} from './communityApi'

const { get, post, put, remove } = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  remove: vi.fn(),
}))

vi.mock('../../services/httpClient', () => ({
  httpClient: { get, post, put, delete: remove },
  requestConfig: () => ({}),
}))

describe('community API contracts', () => {
  beforeEach(() => {
    for (const method of [get, post, put, remove]) {
      method.mockReset()
      method.mockResolvedValue({
        data: {
          code: 'OK',
          message: 'Success',
          data: { items: [], page: 1, size: 10, total: 0 },
          traceId: 'community-test',
        },
      })
    }
  })

  it('uses the public and applicant community endpoints', async () => {
    const input = {
      categoryId: 1,
      title: '社区合同测试',
      summary: '摘要',
      tags: '校招,Java',
      content: '正文',
      status: 'PUBLISHED' as const,
    }

    await listCommunityPosts({ page: 1, size: 12, sort: 'HOT' })
    await createCommunityPost(input)
    await createCommunityComment(31, { content: '评论' })
    await setCommunityPostLiked(31, true)
    await setCommunityPostFavorited(31, false)
    await setCommunityUserFollowed(41, true)
    await listOwnedCommunityPosts('DRAFT')

    expect(get).toHaveBeenCalledWith('/community/posts', {
      params: { page: 1, size: 12, sort: 'HOT' },
    })
    expect(post).toHaveBeenCalledWith('/applicant/community/posts', input)
    expect(post).toHaveBeenCalledWith(
      '/applicant/community/posts/31/comments',
      { content: '评论' },
    )
    expect(put).toHaveBeenCalledWith('/applicant/community/posts/31/like')
    expect(remove).toHaveBeenCalledWith(
      '/applicant/community/posts/31/favorite',
    )
    expect(put).toHaveBeenCalledWith('/applicant/community/follows/41')
    expect(get).toHaveBeenCalledWith('/applicant/community/center/posts', {
      params: { page: 1, size: 50, status: 'DRAFT' },
    })
  })
})
