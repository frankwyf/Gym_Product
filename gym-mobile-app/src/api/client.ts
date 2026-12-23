import { API_BASE_URL } from '../constants/config'

export class ApiError extends Error {
  constructor(public status: number, message: string, public code?: string) {
    super(message)
    this.name = 'ApiError'
  }
}

let onUnauthorized: ((token: string) => void) | undefined
export function setUnauthorizedHandler(handler?: (token: string) => void) {
  onUnauthorized = handler
}

async function request(path: string, options: RequestInit, token?: string | null) {
  const controller = new AbortController()
  const timeout = setTimeout(() => controller.abort(), 20000)
  const headers = new Headers(options.headers)
  if (!(options.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  if (token) headers.set('token', token)
  try {
    const response = await fetch(API_BASE_URL + path.replace(/^\//, ''), { ...options, headers, signal: controller.signal })
    if (response.status === 401 && token) onUnauthorized?.(token)
    if (!response.ok) {
      let message = `Request failed: ${response.status}`
      let code: string | undefined
      try {
        const body = await response.clone().json() as { msg?: unknown; map?: { errorCode?: unknown } }
        if (typeof body.msg === 'string') message = body.msg
        if (typeof body.map?.errorCode === 'string') code = body.map.errorCode
      } catch {}
      throw new ApiError(response.status, message, code)
    }
    return response
  } finally {
    clearTimeout(timeout)
  }
}

export async function apiRequest<T>(path: string, options: RequestInit = {}, token?: string | null): Promise<T> {
  const response = await request(path, options, token)
  return response.json() as Promise<T>
}
