import { InputError, account } from '../services/account'

export const stages = ['SAVED','APPLIED','SHORTLISTED','INTERVIEW','OFFERED','REJECTED','WITHDRAWN']
export const progressStates = ['NOT_STARTED','IN_PROGRESS','COMPLETED']
export const label = key => key.replaceAll('_',' ').toLowerCase().replace(/^./, c => c.toUpperCase())
export const browserZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'

export function date(value, time = false, timeZone = browserZone) {
  if (!value) return '—'
  const options = { day:'numeric', month:'short', year:'numeric' }
  if (time) Object.assign(options,{hour:'numeric', minute:'2-digit', timeZone})
  return new Date(time ? value : value+'T12:00:00').toLocaleString('en-GB',options)
}

export function localTime(value) {
  const d = new Date(value)
  return new Date(+d-d.getTimezoneOffset()*60000).toISOString().slice(0,16)
}

export function monthRange(month) {
  const first = new Date(month+'-01T00:00')
  const next = new Date(first.getFullYear(),first.getMonth()+1,1)
  return { from:first.toISOString(), to:next.toISOString(), offset:(first.getDay()+6)%7,
    count:new Date(next.getFullYear(),next.getMonth(),0).getDate() }
}

export function pathFor(path, params) {
  const query = new URLSearchParams()
  for (const [key,value] of Object.entries(params)) {
    if (value !== '' && value != null) query.set(key, value)
  }
  return path+'?'+query
}

export async function allPages(url, active) {
  const rows = []
  for (let page=0; active(); page++) {
    const data = await account(url+(url.includes('?')?'&':'?')+'size=100&page='+page)
    const result = data.results ?? data
    rows.push(...result.items)
    if (page+1 >= result.totalPages) break
  }
  return rows
}

export function formValues(form) {
  const values = Object.fromEntries(new FormData(form))
  for (const [key,raw] of Object.entries(values)) {
    const value = raw.trim()
    if (['requiredFor','resources'].includes(key)) {
      values[key] = value.split(key==='resources' ? /\n/ : /[,\n]/).map(s=>s.trim()).filter(Boolean)
    } else if (key==='startsAt') {
      if (localTime(value)!==value.slice(0,16)) throw new InputError('Choose a valid local time.')
      values.startsAt = new Date(value).toISOString()
      values.timeZone = browserZone
    } else if (key==='progress' || key==='reminderMinutes') {
      values[key] = value ? Number(value) : null
    } else values[key] = value || null
  }
  return values
}
