export interface ApiErrorPayload {
  code: string
  message: string
  traceId: string | null
  details: Record<string, unknown>
}

export interface ApiSuccessPayload<T> {
  code: string
  message: string
  data: T
  traceId: string
}
