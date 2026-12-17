import axios from 'axios'

const http = axios.create({ baseURL: '/api/v1', timeout: 15000 })
let access
let renewal

export function forget() {
  access = undefined
}

export async function submit(path, data = {}, method = 'post', token) {
  const csrf = await http.get('/auth/csrf')
  const headers = { 'X-XSRF-TOKEN': csrf.data.token }
  if (token) headers.Authorization = 'Bearer ' + token
  const response = await http.request({ url: path, method, data, headers })
  if (response.data?.accessToken) access = response.data.accessToken
  return response.data
}

function renew() {
  if (!renewal) {
    const refresh = () => submit('/auth/refresh')
    renewal = (navigator.locks ? navigator.locks.request('careeros-session', refresh) : refresh())
      .finally(() => { renewal = undefined })
  }
  return renewal
}

export async function account(path = '/me', data, method = 'get') {
  const previous = access
  if (!access) await renew()
  const request = () => method === 'get'
    ? http.get(path, { headers: { Authorization: 'Bearer ' + access } }).then(r => r.data)
    : submit(path, data, method, access)
  try {
    return await request()
  } catch (error) {
    if (!previous || error.response?.status !== 401) throw error
    await renew()
    const subject = token => JSON.parse(atob(token.split('.')[1].replaceAll('-', '+').replaceAll('_', '/'))).sub
    if (subject(previous) !== subject(access)) {
      forget()
      throw error
    }
    return request()
  }
}

export function describe(error) {
  const { status, data } = error.response || {}
  if (status === 429) return 'Too many requests. Wait a minute and try again.'
  if (data?.fieldErrors) return Object.entries(data.fieldErrors).map(([k,v]) => k + ' ' + v).join('. ')
  return data?.detail || (status === 403 ? 'Access denied. Please try again.' : 'Unable to complete this request. Please try again.')
}
