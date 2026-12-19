import { afterEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'
import Auth from '../src/pages/Auth'
import Profile from '../src/pages/Profile'
import { submit, account, forget, describe, downloadResume } from '../src/services/account'

const http = vi.hoisted(() => ({ get:vi.fn(), request:vi.fn() }))
vi.mock('axios', () => ({ default:{ create:() => http } }))
afterEach(() => { cleanup(); forget(); vi.resetAllMocks() })

it('attaches CSRF and keeps the access token out of persistent browser storage', async () => {
  http.get.mockResolvedValueOnce({ data:{ token:'csrf' } }).mockResolvedValueOnce({ data:{ role:'USER' } })
  http.request.mockResolvedValueOnce({ data:{ accessToken:'temporary' } })
  await submit('/auth/login', {email:'test@example.invalid'})
  expect(http.request.mock.calls[0][0].headers['X-XSRF-TOKEN']).toBe('csrf')
  await account()
  expect(http.get).toHaveBeenLastCalledWith('/me', {headers:{Authorization:'Bearer temporary'}})
  expect(localStorage.length).toBe(0)
  expect(sessionStorage.length).toBe(0)
})

it('redirects an expired session to sign in', async () => {
  http.get.mockResolvedValue({data:{token:'csrf'}})
  http.request.mockRejectedValue({response:{status:401}})
  render(<MemoryRouter initialEntries={['/profile']}><Routes>
    <Route path="/profile" element={<Profile/>}/>
    <Route path="/login" element={<Auth mode="login"/>}/>
  </Routes></MemoryRouter>)
  await screen.findByText('Welcome back')
  expect(screen.queryByText('My profile')).toBeNull()
})

it('presents a login error and allows another attempt', async () => {
  http.get.mockResolvedValue({data:{token:'csrf'}})
  http.request.mockRejectedValue({response:{status:401,data:{detail:'Sign in failed'}}})
  render(<MemoryRouter><Auth mode="login"/></MemoryRouter>)
  fireEvent.change(screen.getByLabelText('Email'), {target:{value:'test@example.invalid'}})
  fireEvent.change(screen.getByLabelText('Password'), {target:{value:'synthetic'}})
  fireEvent.click(screen.getByRole('button'))
  await screen.findByText('Sign in failed')
  expect(screen.getByRole('button').disabled).toBe(false)
})

it('updates only the current profile and signs out', async () => {
  const user={email:'test@example.invalid',role:'USER',profile:{fullName:'Sample'}}
  http.get.mockImplementation(async path => ({data:path==='/me' ? user : {token:'csrf'}}))
  http.request.mockResolvedValueOnce({data:{accessToken:'temporary'}})
    .mockResolvedValueOnce({data:user}).mockResolvedValueOnce({data:''})
  render(<MemoryRouter initialEntries={['/profile']}><Routes>
    <Route path="/profile" element={<Profile/>}/>
    <Route path="/login" element={<h1>Signed out</h1>}/>
  </Routes></MemoryRouter>)
  await screen.findByText('My profile')
  fireEvent.change(screen.getByLabelText('Location'),{target:{value:'Delhi'}})
  fireEvent.click(screen.getByText('Save changes'))
  await screen.findByText('Profile saved.')
  expect(http.request.mock.calls[1][0]).toMatchObject({url:'/me',method:'put',data:{location:'Delhi'}})
  fireEvent.click(screen.getByText('Sign out'))
  await waitFor(() => expect(screen.getByText('Signed out')).toBeTruthy())
})

it('explains rate limits and field errors', () => {
  expect(describe({response:{status:429}})).toContain('Wait')
  expect(describe({response:{data:{fieldErrors:{email:'invalid'}}}})).toContain('email invalid')
})

it.each(['original','different'])('only retries updates for the original account after renewal (%s)', async next => {
  const jwt = sub => 'test.'+btoa(JSON.stringify({sub,sid:'same-session'}))+'.fixture'
  http.get.mockResolvedValue({data:{token:'csrf'}})
  http.request.mockResolvedValueOnce({data:{accessToken:jwt('original')}})
    .mockRejectedValueOnce({response:{status:401}})
    .mockResolvedValueOnce({data:{accessToken:jwt(next)}})
    .mockResolvedValueOnce({data:{saved:true}})
  await submit('/auth/login')
  const result=account('/me',{fullName:'Sample'},'put')
  if (next==='original') {
    await expect(result).resolves.toEqual({saved:true})
  } else {
    await expect(result).rejects.toMatchObject({response:{status:401}})
    expect(http.request).toHaveBeenCalledTimes(3)
  }
})

it('rejects an unsupported photo without submitting a profile change', async () => {
  const user={email:'test@example.invalid',role:'USER',profile:{fullName:'Sample'}}
  http.get.mockImplementation(async path => ({data:path==='/me' ? user : {token:'csrf'}}))
  http.request.mockResolvedValueOnce({data:{accessToken:'temporary'}})
  render(<MemoryRouter><Profile/></MemoryRouter>)
  const input=await screen.findByLabelText('Profile photo')
  fireEvent.change(input,{target:{files:[new File(['fixture'],'test.txt',{type:'text/plain'})]}})
  await screen.findByText('Choose a PNG or JPEG up to 2 MB.')
  expect(http.request).toHaveBeenCalledOnce()
})

it('refuses off-origin and wrong-version signed PDF links before fetching bytes', async () => {
  http.get.mockResolvedValue({data:{token:'csrf'}})
  http.request.mockResolvedValueOnce({data:{accessToken:'temporary'}})
  for (const url of ['https://example.invalid/foreign','/api/v1/resumes/b/download?key=example']) {
    http.request.mockResolvedValueOnce({data:{url}})
    await expect(downloadResume('a','Portfolio')).rejects.toThrow('Invalid download link.')
  }
  expect(http.get.mock.calls.every(([path])=>path==='/auth/csrf')).toBe(true)
})

it('only downloads signed bytes through the authenticated client',async ()=>{
  const path='/resumes/a/download?key=fixture'
  http.get.mockResolvedValue({data:{token:'csrf'}})
  http.request.mockResolvedValueOnce({data:{accessToken:'temporary'}})
    .mockResolvedValueOnce({data:{url:'/api/v1'+path}})
  const link=vi.spyOn(HTMLAnchorElement.prototype,'click').mockImplementation(()=>{})
  vi.useFakeTimers()
  vi.stubGlobal('URL',{createObjectURL:vi.fn(()=>'blob:local'),revokeObjectURL:vi.fn()})
  try {
    await downloadResume('a','Portfolio')
    expect(http.get).toHaveBeenLastCalledWith(path,{headers:{Authorization:'Bearer temporary'},responseType:'blob'})
    expect(link.mock.instances[0].download).toBe('Portfolio.pdf')
    vi.runOnlyPendingTimers()
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:local')
  } finally {
    link.mockRestore()
    vi.unstubAllGlobals()
    vi.useRealTimers()
  }
})

it('rejects external paths and never forwards arbitrary request configuration',async ()=>{
  await expect(account('https://example.invalid/me')).rejects.toThrow('Invalid API path')
  await expect(submit('//example.invalid')).rejects.toThrow('Invalid API path')
  await expect(account('/resumes/../me')).rejects.toThrow('Invalid API path')
  expect(http.get).not.toHaveBeenCalled()
  http.get.mockResolvedValue({data:{token:'csrf'}})
  http.request.mockResolvedValueOnce({data:{accessToken:'temporary'}})
  await submit('/auth/login')
  await account('/me',undefined,'get',{baseURL:'https://example.invalid'})
  expect(http.get).toHaveBeenLastCalledWith('/me',{headers:{Authorization:'Bearer temporary'}})
})

it.each([['old','replacement'],[undefined,undefined]])('requires a matching session for a retry (%s to %s)',async (old,next)=>{
  const jwt=sid=>'test.'+btoa(JSON.stringify({sub:'original',sid}))+'.fixture'
  http.get.mockResolvedValue({data:{token:'csrf'}})
  http.request.mockResolvedValueOnce({data:{accessToken:jwt(old)}})
    .mockRejectedValueOnce({response:{status:401}})
    .mockResolvedValueOnce({data:{accessToken:jwt(next)}})
  await submit('/auth/login')
  await expect(account('/me',{fullName:'New'},'put')).rejects.toMatchObject({response:{status:401}})
  expect(http.request).toHaveBeenCalledTimes(3)
})

it('discards a late private response after sign-out',async ()=>{
  http.get.mockResolvedValueOnce({data:{token:'csrf'}})
  http.request.mockResolvedValueOnce({data:{accessToken:'temporary'}})
  await submit('/auth/login')
  let finish
  http.get.mockReturnValueOnce(new Promise(resolve=>{finish=resolve}))
  const stale=account('/me/export')
  forget()
  finish({data:{private:'old session'}})
  await expect(stale).rejects.toMatchObject({response:{status:401}})
})

it('blocks an update when sign-out occurs during the CSRF bootstrap',async ()=>{
  http.get.mockResolvedValueOnce({data:{token:'csrf'}})
  http.request.mockResolvedValueOnce({data:{accessToken:'temporary'}})
  await submit('/auth/login')
  let finish
  http.get.mockReturnValueOnce(new Promise(resolve=>{finish=resolve}))
  const update=account('/applications',{company:'Sample'},'post')
  forget()
  finish({data:{token:'csrf'}})
  await expect(update).rejects.toMatchObject({response:{status:401}})
  expect(http.request).toHaveBeenCalledOnce()
})
