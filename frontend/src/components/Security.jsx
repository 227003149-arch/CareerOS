import { account } from '../services/account'

export default function Security({ run, exit }) {
  function change(event) {
    event.preventDefault()
    const action = event.currentTarget.id
    const data = Object.fromEntries(new FormData(event.currentTarget))
    if (action === 'delete' && !window.confirm('Permanently delete your account, profile, applications, interviews, résumés, skills, goals and notifications?')) return
    run(async () => {
      if (action === 'email') {
        await account('/me/email', { email:data.email, password:data.current }, 'post')
        exit('/confirm-email')
      } else {
        if (action === 'delete') await account('/me', data, 'delete')
        else await account('/me/password', data, 'post')
        exit()
      }
    })
  }

  function download() {
    run(async () => {
      const data = await account('/me/export')
      const a = document.createElement('a')
      a.href = URL.createObjectURL(new Blob([JSON.stringify(data,null,2)], { type:'application/json' }))
      a.download = 'career-profile.json'
      a.click()
      setTimeout(() => URL.revokeObjectURL(a.href),1000)
    })
  }

  return <section className="border-t border-slate-200 mt-8 pt-6">
    <h2 className="text-xl font-semibold mb-4">Account security</h2>
    <button onClick={download}>Export my data</button>
    {Object.entries({ password:'Change password', email:'Change email', delete:'Delete account' }).map(([key,title]) =>
      <details key={key} className="mt-5">
        <summary className="cursor-pointer font-semibold">{title}</summary>
        <form id={key} onSubmit={change}>
          <label>Current password<input required type="password" name="current" autoComplete="current-password"/></label>
          {key === 'password' && <label>New password<input required minLength={12} maxLength={128} type="password" name="password" autoComplete="new-password"/></label>}
          {key === 'email' && <label>New email<input required type="email" name="email"/></label>}
          <button className={key === 'delete' ? 'danger' : ''}>{title}</button>
        </form>
      </details>)}
  </section>
}
