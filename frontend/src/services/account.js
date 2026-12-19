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
  const response = await http.request({ url: path, method, data, headers,
    ...((path.startsWith('/ai/coach/') || path.endsWith('/explain')) ? {timeout:75000} : path==='/jobs/feed' ? {timeout:25000} : {}) })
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

export async function account(path = '/me', data, method = 'get', options = {}) {
  const previous = access
  if (!access) await renew()
  const request = () => method === 'get'
    ? http.get(path, { ...options, headers: { Authorization: 'Bearer ' + access } }).then(r => r.data)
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

export async function publicProfile(id) {
  return (await http.get('/public/profiles/'+encodeURIComponent(id))).data
}

export class InputError extends Error {}

export async function downloadResume(id, name) {
  const { url } = await account('/resumes/'+id+'/link', {}, 'post')
  if (!url.startsWith('/api/v1/resumes/'+id+'/download?')) throw new InputError('Invalid download link.')
  const file = await account(url.slice(7), undefined, 'get', { responseType:'blob' })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(file)
  link.download = name + '.pdf'
  link.click()
  setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}

export function describe(error) {
  const { status, data } = error.response || {}
  if (error instanceof InputError) return error.message
  if (status === 413) return data?.detail || 'The request is too large.'
  if (status === 404) return 'This item is no longer available.'
  if (status === 429) return data?.detail || 'Too many requests. Wait a minute and try again.'
  if (data?.fieldErrors) return Object.entries(data.fieldErrors).map(([k,v]) => k + ' ' + v).join('. ')
  return data?.detail || (status === 403 ? 'Access denied. Please try again.' : 'Unable to complete this request. Please try again.')
}
