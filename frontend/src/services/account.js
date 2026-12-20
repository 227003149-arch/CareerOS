import axios from 'axios'

const http = axios.create({ baseURL: '/api/v1', timeout: import.meta.env.MODE==='demo'?90000:15000 })
let access
let renewal
let epoch=0
const channelName='careeros-session-state'

export function forget() {
  epoch++
  access=undefined
  renewal=undefined
}

function changed() {
  if (!window.BroadcastChannel) return
  const channel=new window.BroadcastChannel(channelName)
  channel.postMessage('changed')
  channel.close()
}

export function watchSession(exit) {
  const channel=window.BroadcastChannel && new window.BroadcastChannel(channelName)
  if (channel) channel.onmessage=()=>{ forget();exit() }
  const restore=event=>{ if(event.persisted) window.location.reload() }
  window.addEventListener('pageshow',restore)
  return ()=>{
    channel?.close()
    window.removeEventListener('pageshow',restore)
  }
}

function localPath(path) {
  const route=path.split('?')[0]
  if (!/^\/[a-zA-Z0-9_-]+(?:\/[a-zA-Z0-9_-]+)*$/.test(route)) throw new InputError('Invalid API path.')
}

function current(expected) {
  if (expected!==epoch) throw Object.assign(new Error('Session changed.'),{response:{status:401}})
}

// The server verifies JWTs. This comparison only decides whether the browser may retry.
function sameSession(before,after) {
  try {
    const claims=token=>JSON.parse(atob(token.split('.')[1].replaceAll('-', '+').replaceAll('_', '/')))
    const a=claims(before),b=claims(after)
    return !!a.sub && !!a.sid && a.sub===b.sub && a.sid===b.sid
  } catch { return false }
}

export async function submit(path, data = {}, method = 'post', token) {
  localPath(path)
  const started=epoch
  const csrf = await http.get('/auth/csrf')
  current(started)
  const headers = { 'X-XSRF-TOKEN': csrf.data.token }
  if (token) headers.Authorization = 'Bearer ' + token
  const response = await http.request({ url: path, method, data, headers,
    ...((path.startsWith('/ai/coach/') || path.endsWith('/explain')) ? {timeout:75000} : path==='/jobs/feed' ? {timeout:25000} : {}) })
  current(started)
  if (path==='/auth/login' || path==='/auth/refresh') {
    if (!response.data?.accessToken) throw new InputError('Session unavailable.')
    if(path==='/auth/login') { forget();changed() }
    if (access && !sameSession(access,response.data.accessToken)) {
      forget()
      throw Object.assign(new Error('Session changed.'),{response:{status:401}})
    }
    access=response.data.accessToken
  } else if (['/auth/logout','/auth/reset','/auth/confirm-email','/me/password'].includes(path)
          || (path==='/me' && method==='delete')) {
    forget()
    changed()
  }
  return response.data
}

function renew() {
  if (!renewal) {
    const started=epoch
    const refresh = () => { current(started); return submit('/auth/refresh') }
    const pending = (navigator.locks ? navigator.locks.request('careeros-session', refresh) : refresh())
      .finally(() => { if(renewal===pending) renewal=undefined })
    renewal=pending
  }
  return renewal
}

export async function account(path = '/me', data, method = 'get', options = {}) {
  localPath(path)
  const started=epoch
  const previous=access
  if (!access) await renew()
  const request=async ()=>{
    current(started)
    if (method!=='get') return submit(path,data,method,access)
    const config=options.responseType==='blob'?{responseType:'blob'}:{}
    const response=await http.get(path,{...config,headers:{Authorization:'Bearer '+access}})
    current(started)
    return response.data
  }
  try {
    return await request()
  } catch (error) {
    if (!previous || error.response?.status!==401 || started!==epoch) throw error
    if (previous===access) await renew()
    current(started)
    if (!sameSession(previous,access)) {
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
