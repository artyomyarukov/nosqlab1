const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080'

async function request(path, options = {}) {
  const response = await fetch(`${API_URL}${path}`, {
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...options.headers,
    },
  })

  const contentType = response.headers.get('content-type') || ''
  const data = contentType.includes('application/json')
    ? await response.json()
    : await response.text()

  if (!response.ok) {
    const error = new Error(
      typeof data === 'object' && data?.message
        ? data.message
        : `Ошибка запроса (${response.status})`,
    )
    error.status = response.status
    throw error
  }

  return data
}

function authHeaders(token) {
  return token ? { 'X-Session-Token': token } : {}
}

export const api = {
  events: (mode, filters, cursor, signal) => {
    const params = new URLSearchParams({ weekStart: filters.weekStart })
    if (mode === 'object') {
      params.set('objectType', filters.objectType)
      params.set('objectId', filters.objectId)
    } else if (mode === 'type') {
      params.set('eventType', filters.eventType)
    } else {
      params.set('level', filters.level)
    }
    if (cursor) params.set('cursor', cursor)
    return request('/api/events/by-' + mode + '?' + params, { signal })
  },

  login: (username) =>
    request('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username }),
    }),

  session: (token) =>
    request('/api/auth/session', { headers: authHeaders(token) }),

  logout: (token) =>
    request('/api/auth/logout', {
      method: 'POST',
      headers: authHeaders(token),
    }),

  users: (signal) => request('/api/users', { signal }),

  profile: (id) => request(`/api/users/${id}`),

  updateProfile: (id, payload, token) =>
    request(`/api/users/${id}`, {
      method: 'PUT',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    }),

  notify: (id, payload, token) =>
    request(`/api/users/${id}/notify`, {
      method: 'POST',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    }),

  history: (id) => request(`/api/users/${id}/history`),

  getTickets: (signal) => request('/api/tickets', { signal }),

  getTicketTags: (signal) => request('/api/tickets/tags', { signal }),

  createTicket: (payload, token) =>
    request('/api/tickets', {
      method: 'POST',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    }),

  searchTickets: (tag, fromDate, limit = 10, skip = 0, signal) => {
    const params = new URLSearchParams({
      tag,
      fromDate,
      limit: String(limit),
      skip: String(skip),
    })
    return request('/api/tickets/search?' + params, { signal })
  },

  searchByAttachment: (contentType, signal) => {
    const params = new URLSearchParams({ contentType })
    return request('/api/tickets/search/by-attachment?' + params, { signal })
  },

  getTicket: (id, signal, fresh = false) =>
    request('/api/tickets/' + encodeURIComponent(id) + (fresh ? '?fresh=true' : ''), { signal }),

  updateTicketStatus: (id, status, token, rev) => {
    const params = new URLSearchParams({ status })
    if (rev) params.set('rev', rev)
    return request('/api/tickets/' + encodeURIComponent(id) + '/status?' + params, {
      method: 'PUT',
      headers: authHeaders(token),
    })
  },

  getAnalytics: (signal) => request('/api/tickets/analytics', { signal }),

  migrateTickets: (token) =>
    request('/api/tickets/migrate', {
      method: 'POST',
      headers: authHeaders(token),
    }),
}

export { API_URL }
