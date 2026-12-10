let csrf
let csrfRequest

export class HttpError extends Error {
  constructor(status, message) {
    super(message)
    this.status = status
  }
}

export async function api(path, { method = 'GET', body, retry = true } = {}) {
  const headers = { Accept: 'application/json' }
  if (method !== 'GET') {
    if (!csrf) {
      csrfRequest ??= api('/csrf').finally(() => { csrfRequest = null })
      csrf = await csrfRequest
    }
    headers[csrf.header] = csrf.token
  }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const response = await fetch('/api' + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body)
  })
  if (response.status === 403 && method !== 'GET' && retry) {
    csrf = null
    return api(path, { method, body, retry: false })
  }
  if (response.status === 204) {
    csrf = null
    return
  }
  const data = await response.json().catch(() => null)
  if (!response.ok) throw new HttpError(response.status, data?.detail || data?.message || 'The request could not be completed.')
  if (path === '/auth/login' || path === '/auth/register') csrf = null
  return data
}
