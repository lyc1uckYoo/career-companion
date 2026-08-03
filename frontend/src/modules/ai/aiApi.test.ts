import { beforeEach, describe, expect, it, vi } from 'vitest'
import { httpClient } from '../../services/httpClient'
import {
  getAiConfiguration,
  saveAiConfiguration,
  testAiConfiguration,
} from './aiApi'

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

describe('AI administrator API contracts', () => {
  beforeEach(() => vi.clearAllMocks())

  it('uses the administrator configuration and test endpoints', async () => {
    vi.mocked(httpClient.get).mockResolvedValue({
      data: { currentProvider: null, models: [] },
    })
    vi.mocked(httpClient.post)
      .mockResolvedValueOnce({ data: { id: 1 } })
      .mockResolvedValueOnce({
        data: { result: 'ok', responseTimeMs: 5 },
      })

    await getAiConfiguration()
    await saveAiConfiguration({
      provider: 'volcengine',
      modelName: 'doubao-seed-2.1-turbo',
      baseUrl: 'https://example.test/v1/chat/completions',
      apiKey: null,
      enabled: false,
    })
    await testAiConfiguration(
      'volcengine',
      'doubao-seed-2.1-turbo',
      'ping',
    )

    expect(httpClient.get).toHaveBeenCalledWith(
      '/admin/ai/config',
      {},
    )
    expect(httpClient.post).toHaveBeenNthCalledWith(
      2,
      '/admin/ai/test',
      {
        provider: 'volcengine',
        modelName: 'doubao-seed-2.1-turbo',
        message: 'ping',
      },
      {},
    )
  })
})
