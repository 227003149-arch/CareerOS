import { useEffect, useState } from 'react'
import { ArrowUpRight, RefreshCw, CircleCheck, CircleAlert, LoaderCircle } from 'lucide-react'
import { checkHealth } from '../services/health'

const states = {
  pending: [LoaderCircle, 'Checking connection', import.meta.env.MODE==='demo'?'The free server can take about a minute to wake up.':'Waiting for the CareerOS API to respond.'],
  online: [CircleCheck, 'Workspace online', 'The API and its database health check passed.'],
  offline: [CircleAlert, 'Connection unavailable', import.meta.env.MODE==='demo'?'The server may still be starting. Wait a minute and check again.':'Check that the API and PostgreSQL are running, then try again.'],
}

export default function Status() {
  const [state, setState] = useState('pending')
  const [Icon, title, message] = states[state]
  useEffect(() => {
    if (state !== 'pending') return
    let active = true
    checkHealth().catch(() => false).then(ok => {
      if (active) setState(ok ? 'online' : 'offline')
    })
    return () => { active = false }
  }, [state])

  return (
    <main className="mx-auto w-[90%] max-w-3xl py-10 sm:py-20">
      <header className="flex items-center justify-between mb-10">
        <div className="flex items-center gap-2 font-bold text-xl tracking-tight">
          <ArrowUpRight aria-hidden className="rounded-xl bg-teal-900 p-1 text-white size-9" />
          CareerOS
        </div>
        <a className="account-link" href="/">Home</a>
      </header>
      <section className="overflow-hidden rounded-3xl bg-white shadow-lg shadow-teal-950/5 border border-black/10">
        <img src="/horizon.svg" alt="" className="w-full object-cover h-40 sm:h-56" />
        <div className="p-7 sm:p-12">
          <div role="status">
            <Icon aria-hidden className={state} size={32} />
            <h1 className="mt-4 mb-3 text-3xl sm:text-5xl tracking-tight font-semibold">{title}</h1>
            <p className="text-slate-600">{message}</p>
          </div>
          <button className="mt-8 rounded-xl bg-teal-900 hover:bg-teal-800 text-white font-semibold flex items-center gap-2 px-5 py-3 cursor-pointer disabled:opacity-60"
            disabled={state === 'pending'} onClick={() => setState('pending')}>
            <RefreshCw size={16} aria-hidden /> Check again
          </button>
        </div>
      </section>
    </main>
  )
}
