export interface ErrorBody {
  code: string
  message_key: string
  /** Field errors as a list, or an object such as {limit} that the message does not need. */
  details?: { field: string; message_key: string }[] | Record<string, unknown>
}

export class ApiError extends Error {
  readonly status: number
  readonly body: ErrorBody

  constructor(status: number, body: ErrorBody) {
    super(body.code)
    this.status = status
    this.body = body
  }
}

function csrfToken(): string | undefined {
  const entry = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='))
  return entry && decodeURIComponent(entry.slice('XSRF-TOKEN='.length))
}

let writesStarted = 0
let writesPending = 0

/** The state-changing requests of this page: a screen is not read again around them. */
export const writeState = () => ({ started: writesStarted, pending: writesPending })

/** Same-origin JSON request. State-changing requests carry the CSRF header (DES-FLW-006). */
export async function request<T>(method: 'GET' | 'POST' | 'PUT' | 'DELETE', path: string, body?: unknown): Promise<T> {
  if (method === 'GET') {
    return send<T>(method, path, body)
  }
  writesStarted += 1
  writesPending += 1
  try {
    return await send<T>(method, path, body)
  } finally {
    writesPending -= 1
  }
}

async function send<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {}
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }
  const token = csrfToken()
  if (method !== 'GET' && token) {
    headers['X-XSRF-TOKEN'] = token
  }
  const response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  if (!response.ok) {
    // A proxy or network layer may answer without the common error body.
    const error = await response.json().catch(() => ({ code: 'INTERNAL_ERROR', message_key: 'error.internal' }))
    throw new ApiError(response.status, error as ErrorBody)
  }
  return (response.status === 204 ? undefined : await response.json()) as T
}
