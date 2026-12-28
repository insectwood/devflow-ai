// A small client of the application's API: it keeps the cookies and sends the CSRF header like the browser does.

export const PROJECT_NAME = '受発注システム刷新'

// Fictional names; the surname appears on the approval stamp
export const ACCOUNTS = [
  { loginId: 'demo-pm', displayName: '佐藤 一郎', role: 'PM' },
  { loginId: 'demo-pmo', displayName: '鈴木 花子', role: 'PMO' },
  { loginId: 'demo-customer', displayName: '高橋 次郎', role: 'CUSTOMER' },
  { loginId: 'demo-viewer', displayName: '田中 葵', role: 'VIEWER' },
]

export class ApiError extends Error {
  constructor(method, path, status, code) {
    super(`${method} ${path} -> ${status}${code ? ` ${code}` : ''}`)
    this.status = status
    this.code = code
  }
}

export function client(baseUrl) {
  const cookies = new Map()

  async function send(method, path, body) {
    const headers = { Cookie: [...cookies].map(([name, value]) => `${name}=${value}`).join('; ') }
    if (body !== undefined) headers['Content-Type'] = 'application/json'
    if (cookies.has('XSRF-TOKEN')) headers['X-XSRF-TOKEN'] = cookies.get('XSRF-TOKEN')
    const response = await fetch(baseUrl + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
    for (const line of response.headers.getSetCookie()) {
      const [pair] = line.split(';')
      const at = pair.indexOf('=')
      const [name, value] = [pair.slice(0, at), pair.slice(at + 1)]
      if (value) cookies.set(name, value)
      else cookies.delete(name)
    }
    const text = await response.text()
    if (!response.ok) {
      let code
      try {
        code = JSON.parse(text).code
      } catch {
        // Not every error has a JSON body
      }
      throw new ApiError(method, path, response.status, code)
    }
    return text ? JSON.parse(text) : undefined
  }

  return {
    get: (path) => send('GET', path),
    post: (path, body) => send('POST', path, body),
    async login(loginId, password) {
      await send('POST', '/api/auth/login', { login_id: loginId, password })
      // The first read after the login sets the CSRF cookie
      await send('GET', '/api/me')
    },
  }
}

export async function waitForApp(baseUrl, seconds = 180) {
  const until = Date.now() + seconds * 1000
  for (;;) {
    try {
      if ((await fetch(baseUrl + '/')).ok) return
    } catch {
      // Not listening yet
    }
    if (Date.now() > until) throw new Error(`The application did not answer at ${baseUrl} within ${seconds} s`)
    await new Promise((resolve) => setTimeout(resolve, 2000))
  }
}

/** The password of the demo accounts, or an error that says what to do. */
export function demoPassword() {
  const password = process.env.DEMO_PASSWORD ?? ''
  if ([...password].length < 12 || Buffer.byteLength(password) > 72) {
    throw new Error('Set DEMO_PASSWORD in .env: at least 12 characters and at most 72 bytes.')
  }
  return password
}
