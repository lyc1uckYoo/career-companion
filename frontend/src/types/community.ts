export type CommunityPostStatus = 'DRAFT' | 'PUBLISHED'
export type CommunitySort = 'RELEVANCE' | 'NEWEST' | 'HOT' | 'FEATURED'

export interface CommunityPage<T> {
  items: T[]
  page: number
  size: number
  total: number
}

export interface CommunityPostSummary {
  id: number
  authorId: number
  authorName: string
  authorAvatarUrl: string | null
  categoryId: number
  title: string
  summary: string | null
  tags: string | null
  viewCount: number
  likeCount: number
  commentCount: number
  favoriteCount: number
  hot: boolean
  featured: boolean
  liked: boolean
  favorited: boolean
  followingAuthor: boolean
  publishedAt: string
  updatedAt: string
}

export interface CommunityPostDetail extends CommunityPostSummary {
  content: string
}

export interface CommunityEditablePost {
  id: number
  categoryId: number
  title: string
  summary: string | null
  tags: string | null
  content: string
  status: CommunityPostStatus
  publishedAt: string | null
  updatedAt: string
}

export interface CommunityComment {
  id: number
  postId: number
  authorId: number
  authorName: string
  authorAvatarUrl: string | null
  parentId: number | null
  content: string
  createdAt: string
}

export interface CommunityCategoryCount {
  categoryId: number
  postCount: number
}

export interface CommunityTagCount {
  tag: string
  postCount: number
}

export interface CommunityStats {
  postCount: number
  interactionCount: number
  activeUserCount: number
}

export interface CommunityCenterStats {
  publishedPosts: number
  drafts: number
  favorites: number
  following: number
  followers: number
  totalLikes: number
  unreadCommunityNotifications: number
}

export interface CommunityUserBrief {
  userId: number
  nickname: string
  avatarUrl: string | null
  publishedPostCount: number
  followerCount: number
  followedByCurrentUser: boolean
  followedAt: string
}

export interface CommunityInteractionState {
  active: boolean
  count: number
}

export interface CommunityPostInput {
  categoryId: number
  title: string
  summary: string
  tags: string
  content: string
  status: CommunityPostStatus
}
