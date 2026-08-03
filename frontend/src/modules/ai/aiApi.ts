import { httpClient, requestConfig } from '../../services/httpClient'
import type {
  AiConfiguration,
  AiConfigSave,
  AiModelConfig,
  AiTestResult,
} from '../../types/ai'

export async function getAiConfiguration(
  signal?: AbortSignal,
): Promise<AiConfiguration> {
  const response = await httpClient.get<AiConfiguration>(
    '/admin/ai/config',
    requestConfig(signal),
  )
  return response.data
}

export async function saveAiConfiguration(
  payload: AiConfigSave,
  signal?: AbortSignal,
): Promise<AiModelConfig> {
  const response = await httpClient.post<AiModelConfig>(
    '/admin/ai/config',
    payload,
    requestConfig(signal),
  )
  return response.data
}

export async function testAiConfiguration(
  provider: string,
  modelName: string,
  message: string,
  signal?: AbortSignal,
): Promise<AiTestResult> {
  const response = await httpClient.post<AiTestResult>(
    '/admin/ai/test',
    { provider, modelName, message },
    requestConfig(signal),
  )
  return response.data
}
