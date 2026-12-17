import { afterEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, waitFor } from '@testing-library/react'
import Security from '../src/components/Security'
import { account } from '../src/services/account'

vi.mock('../src/services/account', () => ({account:vi.fn()}))
afterEach(() => { cleanup(); vi.restoreAllMocks(); account.mockReset() })

it('requires confirmation before sending a deletion and exits after success', async () => {
  const exit=vi.fn()
  const confirm=vi.spyOn(window,'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  const {container}=render(<Security run={task => task()} exit={exit}/>)
  const form=container.querySelector('#delete')
  fireEvent.change(form.querySelector('input'),{target:{value:'fixture'}})
  fireEvent.submit(form)
  expect(confirm).toHaveBeenCalledOnce()
  expect(account).not.toHaveBeenCalled()
  fireEvent.submit(form)
  await waitFor(() => expect(exit).toHaveBeenCalledOnce())
  expect(account).toHaveBeenCalledWith('/me',{current:'fixture'},'delete')
})

it('requests verification before an email change', async () => {
  const exit=vi.fn()
  const {container}=render(<Security run={task => task()} exit={exit}/>)
  const form=container.querySelector('#email')
  fireEvent.change(form.querySelector('[name=email]'),{target:{value:'new@example.invalid'}})
  fireEvent.change(form.querySelector('[name=current]'),{target:{value:'fixture'}})
  fireEvent.submit(form)
  await waitFor(() => expect(exit).toHaveBeenCalledWith('/confirm-email'))
  expect(account).toHaveBeenCalledWith('/me/email',{email:'new@example.invalid',password:'fixture'},'post')
})
