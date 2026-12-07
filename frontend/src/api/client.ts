import { clearVisitorIdIf, ensureVisitor } from './visitor'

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

/** visitorId: 이 요청에 실어 보낸 방문자 ID (방문자가 필요 없는 요청이면 null) */
async function send(path: string, options: RequestOptions): Promise<{ response: Response; visitorId: string | null }> {
  const headers: Record<string, string> = { Accept: 'application/json', ...options.headers }
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'
  const visitorId = options.visitor ? await ensureVisitor() : null
  if (visitorId) headers['X-Visitor-Id'] = visitorId

  const response = await fetch(`/api${path}`, {
    method: options.method ?? 'GET',
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  })
  return { response, visitorId }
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
  const first = await send(path, options)
  let response = first.response

  // 보낸 방문자 ID가 서버에 없으면(DB 초기화, 로그인으로 합쳐져 지워짐 등) 한 번만 다시 요청.
  // 그 ID가 아직 저장돼 있을 때만 지워 새로 발급받고, 그사이 다른 ID(로그인한 회원)로 바뀌었으면 그 ID로 다시 보냄
  if (first.visitorId && response.status === 401) {
    const error = await toError(response)
    if (error.code !== 'VISITOR_NOT_FOUND') throw error
    clearVisitorIdIf(first.visitorId)
    response = (await send(path, options)).response
  }

  if (!response.ok) throw await toError(response)
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}
