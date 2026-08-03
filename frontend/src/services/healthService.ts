import { httpClient } from './httpClient'
import type { HealthResponse } from '../types/health'

export async function getHealth(signal?: AbortSignal): Promise<HealthResponse> {
  const response = await httpClient.get<HealthResponse>('/health', { signal })
  return response.data
}
