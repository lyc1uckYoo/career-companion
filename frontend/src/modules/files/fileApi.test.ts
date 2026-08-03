import { beforeEach, describe, expect, it, vi } from 'vitest'
import { httpClient } from '../../services/httpClient'
import { uploadImage } from './fileApi'

vi.mock('../../services/httpClient', async () => {
  const actual = await vi.importActual('../../services/httpClient')
  return {
    ...actual,
    httpClient: {
      post: vi.fn(),
    },
  }
})

describe('image upload API contract', () => {
  beforeEach(() => vi.clearAllMocks())

  it('uploads the selected image as multipart data', async () => {
    vi.mocked(httpClient.post).mockResolvedValue({
      data: { url: '/api/public/files/example.png', size: 3 },
    })
    const file = new File(['png'], 'avatar.png', { type: 'image/png' })

    const result = await uploadImage(file)

    expect(result.url).toBe('/api/public/files/example.png')
    expect(httpClient.post).toHaveBeenCalledWith(
      '/files/images',
      expect.any(FormData),
      {},
    )
    const body = vi.mocked(httpClient.post).mock.calls[0]?.[1] as FormData
    expect(body.get('file')).toBe(file)
  })
})
