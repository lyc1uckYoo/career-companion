import { httpClient, requestConfig } from '../../services/httpClient'

export interface ImageUploadResult {
  url: string
  size: number
}

export async function uploadImage(
  file: File,
  signal?: AbortSignal,
): Promise<ImageUploadResult> {
  const form = new FormData()
  form.append('file', file)
  const response = await httpClient.post<ImageUploadResult>(
    '/files/images',
    form,
    requestConfig(signal),
  )
  return response.data
}
