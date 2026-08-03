export type AiProvider = 'bailian' | 'volcengine'

export interface AiModelConfig {
  id: number
  provider: AiProvider
  modelName: string
  baseUrl: string
  apiKeyConfigured: boolean
  enabled: boolean
  current: boolean
  createdAt: string
  updatedAt: string
}

export interface AiConfiguration {
  currentProvider: AiProvider | null
  models: AiModelConfig[]
}

export interface AiConfigSave {
  provider: AiProvider
  modelName: string
  baseUrl: string
  apiKey: string | null
  enabled: boolean
}

export interface AiTestResult {
  result: string
  responseTimeMs: number
}
