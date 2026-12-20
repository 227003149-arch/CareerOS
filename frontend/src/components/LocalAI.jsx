import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Dialog, Load, Empty } from './UI'
import { account, InputError } from '../services/account'
import { useAction, useData } from '../context/Workspace'

export function AISettings() {
  const query = useData('/ai/settings')
  const {run, busy, error} = useAction()
  function change(allow) {
    if (!allow && !window.confirm('Revoke consent and erase all local search indexes, coaching reports, interview practice, roadmaps and conversations? Your PDFs will stay in Résumés.')) return
    run(() => account('/ai/settings',{localConsent:allow},'put'),
      allow ? 'Local processing allowed.' : 'Consent revoked and indexes removed.')
  }
  return <section className="paper stack">
    <h2>AI &amp; local search</h2>
    <Load query={query}>{settings => <>
      <p>Local processing uses selected PDFs and workspace records. The application database stores search excerpts, vectors, coaching reports, interview answers, roadmaps and chats. In cloud mode this database is on Supabase. Revoking consent deletes them. Nothing goes to an external model.</p>
      <p>{settings.generationAvailable?'Local language model configured':'Language model off · Rules and evidence available'}</p>
      {settings.localConsent && <Link to="/coach/REVIEW">Open career coach</Link>}
      {!settings.vectorAvailable && <p>Vector storage is unavailable on this server. You can still set your consent preference.</p>}
      <div className="row">
        <b>{settings.localConsent ? 'Local processing allowed' : 'Local processing off'}</b>
        <button className="btn secondary" disabled={busy} onClick={() => change(!settings.localConsent)}>
          {settings.localConsent ? 'Revoke consent' : 'Allow local processing'}
        </button>
      </div>
      <div>
        <b>Today’s usage</b>
        <p>{settings.requestsToday} of {settings.dailyLimit} requests · {settings.reservedTokens} of {settings.tokenLimit} token units</p>
        <small>Resets at midnight UTC · {settings.perMinute} requests per minute. Each attempt reserves a budget based on input size.</small>
      </div>
      {settings.localConsent && settings.vectorAvailable && <Link to="/resumes">Search a résumé</Link>}
      {error && <p role="alert">{error}</p>}
    </>}</Load>
  </section>
}

export function ResumeSearch({doc, close}) {
  const settings = useData('/ai/settings')
  const [matches, setMatches] = useState()
  const [notice, setNotice] = useState('')
  const {run, busy, error} = useAction()
  const path = '/ai/resumes/'+doc.id
  function request(action, body = {}, method = 'post') {
    setNotice('')
    setMatches(undefined)
    run(async () => {
      try { return await account(path+'/'+action, body, method) }
      catch (e) {
        if (e.response?.status===404) throw new InputError('This version has no available index. Index it before searching.')
        throw e
      }
    }, null, result => {
      if (action==='search') setMatches(result)
      else setNotice(method==='delete' ? 'Index removed.' : 'Ready to search.')
    })
  }
  return <Dialog title="Local search" close={close} busy={busy}>
    <div className="stack">
      <b>{doc.name} · v{doc.version}</b>
      <Load query={settings}>{s => !s.vectorAvailable || !s.localConsent ? <>
        <p>{s.vectorAvailable ? 'Allow local processing before indexing a résumé.' : 'Vector storage is unavailable on this server.'}</p>
        <Link to="/settings">Review AI settings</Link>
      </> : <>
        <p>Index this version first, then search for matching words. The index stores excerpts in your private workspace. Use sample PDFs with up to 32 KiB of text.</p>
        <div className="group">
          <button className="btn secondary" disabled={busy} onClick={()=>request('index')}>Index this version</button>
          <button className="danger" disabled={busy} onClick={()=>{
            if (window.confirm('Remove this search index and keep the PDF?')) request('index',{},'delete')
          }}>Remove index</button>
        </div>
        <form className="stack" onSubmit={event=>{
          event.preventDefault()
          request('search',{query:new FormData(event.currentTarget).get('query')})
        }}>
          <label>Search this version<input required name="query" maxLength={512}/></label>
          <button className="btn" disabled={busy}>Find passages</button>
        </form>
        {busy && <p role="status">Processing locally…</p>}
        {notice && <p role="status">{notice}</p>}
        {error && <p role="alert">{error}</p>}
        {matches && (matches.length ? matches.map(hit=><section key={hit.ordinal}>
          <h3>Passage {hit.ordinal+1}</h3><p>{hit.excerpt}</p>
        </section>) : <Empty>No matching passages.</Empty>)}
      </>}</Load>
    </div>
  </Dialog>
}
