import { clearVisitorId, ensureVisitor } from './visitor'

/** 서버 에러 응답: RFC 9457 ProblemDetail + code (api.md 1장) */
export class ApiError extends Error {
  readonly status: number
  readonly code: string

  constructor(status: number, code: string, detail: string) {
    super(detail)
    this.status = status
    this.code = code
  }
}

type RequestOptions = {
  method?: 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'
  body?: unknown
  /** X-Visitor-Id 헤더를 붙일지. 방문자가 필요한 API만 true */
  visitor?: boolean
  /** 그 밖의 헤더 (관리자 API의 CSRF 토큰) */
  headers?: Record<string, string>
}

async function send(path: string, options: RequestOptions): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json', ...options.headers }
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'
  if (options.visitor) headers['X-Visitor-Id'] = await ensureVisitor()

  return fetch(`/api${path}`, {
    method: options.method ?? 'GET',
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  })
}

async function toError(response: Response): Promise<ApiError> {
  try {
    const problem = (await response.json()) as { code?: string; detail?: string }
    return new ApiError(response.status, problem.code ?? 'UNKNOWN', problem.detail ?? response.statusText)
  } catch {
    return new ApiError(response.status, 'UNKNOWN', response.statusText)
  }
}

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  let response = await send(path, options)

  // 저장된 방문자 ID가 서버에 없으면(DB 초기화 등) 한 번만 새로 발급받고 다시 요청
  if (options.visitor && response.status === 401) {
    const error = await toError(response)
    if (error.code !== 'VISITOR_NOT_FOUND') throw error
    clearVisitorId()
    response = await send(path, options)
  }

  if (!response.ok) throw await toError(response)
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}
