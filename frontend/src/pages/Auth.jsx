import { useState } from 'react'
import { Link, useNavigate, useLocation } from 'react-router-dom'
import { ArrowUpRight, ArrowRight } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { submit, describe, forget } from '../services/account'

const flows = {
  login: ['Welcome back', 'Sign in', ['email', 'password'], 'dashboard'],
  register: ['Create your account', 'Create account', ['fullName', 'email', 'password'], 'verify'],
  verify: ['Verify your email', 'Verify email', ['code'], 'login'],
  resend: ['Request another code', 'Request code', ['email'], 'verify'],
  forgot: ['Forgot password?', 'Request reset code', ['email'], 'reset'],
  reset: ['Reset your password', 'Reset password', ['code', 'password'], 'login'],
  'confirm-email': ['Confirm new email', 'Confirm email', ['code'], 'login'],
}
const labels = { email: 'Email', password: 'Password', fullName: 'Full name', code: 'One-time code' }

export default function Auth({ mode }) {
  const [title, action, fields, next] = flows[mode]
  const { register, handleSubmit, formState: { isSubmitting } } = useForm()
  const [error, setError] = useState('')
  const navigate = useNavigate()
  const location = useLocation()
  const login = mode === 'login'
  const demo = import.meta.env.MODE === 'demo'
  async function send(data) {
    setError('')
    try {
      await submit('/auth/' + mode, data)
      if (!login) forget()
      navigate('/' + next, { replace: true, state: next === 'login' ? 'Account updated. Please sign in.' : null })
    } catch (e) { setError(describe(e)) }
  }
  return <main className="account-shell">
    <div className="auth-card">
      <aside>
        <strong className="flex items-center gap-2 text-xl"><ArrowUpRight aria-hidden /> CareerOS</strong>
        <div className="hidden sm:block">
          <p className="text-3xl font-semibold tracking-tight">Your career profile</p>
          <p className="mt-3 text-teal-50">Keep your skills, experience and next role together in one place.</p>
        </div>
      </aside>
      <section className="p-7 sm:p-10">
        <h1>{demo && !login ? 'Email services unavailable' : title}</h1>
        {demo && <p className="hint">This demo is for existing test accounts only. Registration and password recovery are disabled. The server may take a minute to wake up.</p>}
        {location.state && <p role="status">{location.state}</p>}
        {!demo && !login && <p className="hint">This preview sends no real email. Use the private development inbox for one-time codes. Codes expire after 20 minutes.</p>}
        {(!demo || login) && <form onSubmit={handleSubmit(send)}>
          {fields.map(key => <label key={key}>{labels[key]}
            <input {...register(key)} required type={key === 'password' || key === 'email' ? key : 'text'}
              autoComplete={key === 'password' ? (login ? 'current-password' : 'new-password') : key === 'code' ? 'one-time-code' : key === 'email' ? 'email' : 'name'}
              maxLength={{ fullName:100, email:254, password:128, code:100 }[key]}
              minLength={key === 'password' && !login ? 12 : undefined} />
            {key === 'password' && !login && <small>Use at least 12 characters.</small>}
          </label>)}
          {error && <p role="alert">{error}</p>}
          <button disabled={isSubmitting}>{action} <ArrowRight size={16}/></button>
        </form>}
        <nav className="mt-6 flex flex-wrap justify-between gap-4">
          {login ? !demo && <><Link to="/register">Create account</Link><Link to="/forgot">Forgot password?</Link></> : <Link to="/login">Back to sign in</Link>}
          {!demo && mode === 'verify' && <Link to="/resend">Request another code</Link>}
          {!demo && login && <Link to="/verify">Verify email</Link>}
          <Link to="/">Home</Link><Link to="/status">System status</Link>
        </nav>
      </section>
    </div>
  </main>
}

export const authPaths = Object.keys(flows)
