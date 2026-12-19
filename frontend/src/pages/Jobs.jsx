import { useState } from 'react'
import { Link, NavLink, useNavigate } from 'react-router-dom'
import { Bookmark, Check, MapPin, Plus, Search, RefreshCw, Sparkles, ArrowUpRight } from 'lucide-react'
import { Load, Empty, Pager, Title, Dialog, Remove } from '../components/UI'
import { useAction, useData } from '../context/Workspace'
import { account } from '../services/account'
import { date, pathFor } from '../utils/workspace'

function ImportJob({close,done}) {
  const {busy,run,error}=useAction()
  function add(event) {
    event.preventDefault()
    const values=Object.fromEntries(new FormData(event.currentTarget))
    values.remote=!!values.remote
    run(()=>account('/jobs',values,'post'),'Job imported privately.',done)
  }
  return <Dialog title="Import a job" close={close} busy={busy}>
    <form className="stack" onSubmit={add}>
      <p>Paste a job you found. Only you can see this import. CareerOS never visits the link.</p>
      <label>Official job URL<input name="url" type="url" required pattern="https://.+" placeholder="https://" maxLength={2048}/></label>
      <div className="fields">
        <label>Company<input name="company" required maxLength={160}/></label>
        <label>Job title<input name="title" required maxLength={180}/></label>
        <label>Location<input name="location" maxLength={160}/></label>
        <label>Experience level<input name="experience" maxLength={80}/></label>
      </div>
      <label className="check"><input type="checkbox" name="remote"/>Remote role</label>
      <label>Job description<textarea name="description" required maxLength={12000}/></label>
      {error && <p role="alert">{error}</p>}
      <button className="btn" disabled={busy}>Import privately</button>
    </form>
  </Dialog>
}

function Listing({item,ai}) {
  const {job:j,score,reasons}=item
  const [advice,set]=useState('')
  const [open,toggle]=useState(false)
  const {run,error,busy}=useAction()
  const navigate=useNavigate()
  const path='/jobs/'+j.id
  return <article className="paper listing stack">
    <header className="row">
      <div className="group">
        <span className="monogram" aria-hidden>{j.company.slice(0,1).toUpperCase()}</span>
        <div><h2>{j.title}</h2><p>{j.company}</p></div>
      </div>
      {j.available && score>0 && <strong className="tag">{score} / 100 match</strong>}
    </header>
    <div className="group">
      <span className="group"><MapPin/>{j.location||'Location unspecified'}</span>
      {j.remote && <span className="tag">Remote</span>}
      {j.experience && <span>{j.experience}</span>}
      {j.imported?<small>Private import</small>:<a href={j.url} target="_blank" rel="noreferrer">Source · Jobicy ↗</a>}
    </div>
    {!j.available && <p>Unavailable in the current feed. This bookmark is for reference.</p>}
    {reasons.length>0 && <div className="signals">{reasons.map(r=><span key={r}>{r}</span>)}</div>}
    {open && <div className="stack job-details">
      <p className="prose-text">{j.description||'See the original listing for details.'}</p>
      {j.available && <a className="group" href={j.url} rel="noreferrer" target="_blank">
        {j.imported?'Open application link':'View opening on Jobicy'} <ArrowUpRight/></a>}
      {ai && score>0 && j.available && <div>
        <button className="group" disabled={busy} onClick={()=>run(()=>account(path+'/explain',{},'post'),null,r=>set(r.advice))}>
          <Sparkles/>Explain with local AI</button>
        {advice && <div className="note"><b>Local AI · Verify against the listing</b><p>{advice}</p></div>}
      </div>}
      {j.imported && <div className="group"><Remove path={path} what={'import '+j.title}/><small>Remove import and bookmark. Tracked applications stay.</small></div>}
    </div>}
    <footer className="row">
      <button aria-expanded={open} onClick={()=>toggle(!open)}>{open?'Hide details':'Job details'}</button>
      <div className="group">
        {j.applicationId?<Link to={'/applications/'+j.applicationId}>View application →</Link>:<>
          {(j.available || j.saved) && <button className="btn secondary" disabled={busy}
            onClick={()=>run(()=>account(path+'/saved',{},j.saved?'delete':'put'),j.saved?'Bookmark removed.':'Job saved.')}>
            {j.saved?<Check/>:<Bookmark/>}{j.saved?'Unsave':'Save job'}</button>}
          {j.saved && j.available && <button className="btn" disabled={busy} onClick={()=>run(
            ()=>account(path+'/track',{},'post'),'Saved in Applications.',r=>navigate('/applications/'+r.id))}>Track application</button>}
        </>}
      </div>
    </footer>
    {busy && <p role="status">Working…</p>}{error && <p role="alert">{error}</p>}
  </article>
}

export default function Jobs({recommendations=false}) {
  const [saved,showSaved]=useState(false)
  const [filters,set]=useState({})
  const [expanded,expand]=useState(false)
  const [page,go]=useState(0)
  const [importing,modal]=useState(false)
  const view=recommendations?'MATCHES':saved?'SAVED':'ALL'
  const query=useData(pathFor('/jobs',{view,...filters,page}))
  const ai=useData('/ai/settings')
  const {busy,run,error}=useAction()
  const navigate=useNavigate()
  function reset() { set({});go(0) }
  return <main className="network">
    <Title title={recommendations?'Job recommendations':'Job discovery'} sub="Explore opportunities and track your next move.">
      <button className="btn" onClick={()=>modal(true)}><Plus/>Import job</button>
    </Title>
    <div className="group section-links">
      <NavLink to="/jobs" onClick={()=>{showSaved(false);go(0)}}>Discover</NavLink><NavLink to="/recommendations">Recommended</NavLink>
      {!recommendations && <button aria-pressed={saved} onClick={()=>{showSaved(!saved);go(0)}}>Saved only</button>}
    </div>
    <button className="btn secondary mobile-filters" aria-expanded={expanded} aria-controls="job-filters"
      onClick={()=>expand(!expanded)}><Search/>{expanded?'Close filters':'Filters and Jobicy feed'}</button>
    <div className="network-layout">
      <aside id="job-filters" className={'stack '+(expanded?'expanded':'')}>
        <form className="paper stack" key={JSON.stringify(filters)} onSubmit={event=>{
          event.preventDefault()
          set(Object.fromEntries(new FormData(event.currentTarget)))
          go(0)
          expand(false)
        }} onReset={reset}>
          <div className="row"><h2>Filters</h2><button type="reset">Clear</button></div>
          {[['q','Search jobs'],['role','Role'],['location','Location'],['experience','Experience']].map(([key,title])=>
            <label key={key}>{title}<input name={key} defaultValue={filters[key]} maxLength={120}/></label>)}
          <label>Workplace<select name="remote" defaultValue={filters.remote}><option value="">Any workplace</option><option value="true">Remote</option>
            <option value="false">Non-remote</option></select></label>
          <button className="btn" type="submit"><Search/>Search</button>
        </form>
        <section className="paper stack">
          <h2>Remote jobs</h2>
          <p>Fetch up to 50 shared listings from Jobicy. Your searches and profile stay local.</p>
          <button className="btn secondary" disabled={busy} onClick={()=>run(()=>account('/jobs/feed',{},'post'),'Jobicy feed refreshed.',()=>{go(0);expand(false)})}>
            <RefreshCw/>{busy?'Refreshing…':'Refresh Jobicy'}</button>
          {error && <p role="alert">{error}</p>}
          {query.data?.feed?.refreshedAt && <small>Last updated {date(query.data.feed.refreshedAt,true)}</small>}
          {query.data?.feed?.nextRequest && +new Date(query.data.feed.nextRequest)>Date.now() &&
            <small>Next refresh from {date(query.data.feed.nextRequest,true)}</small>}
        </section>
      </aside>
      <section className="stack results">
        {recommendations && <div className="note">
          <h2>How matches work</h2>
          <p>Literal matches earn points for skills (35), preferred role (25), interests (15), experience (15) and location (10).
            Scores indicate overlap. Verify eligibility and availability at the source.</p>
          <Link to="/profile">Edit your profile</Link>
        </div>}
        <Load query={query}>{({results})=><>
          <div className="row"><h2>{results.totalElements} {results.totalElements===1?'opportunity':'opportunities'}</h2>
            <small>{recommendations?'Best match first':'Recently added first'}</small></div>
          {results.items.map(item=><Listing key={item.job.id} item={item} ai={ai.data?.localConsent && ai.data?.generationAvailable}/>)}
          {!results.items.length && <div className="paper"><Empty>{recommendations?
            'No matches yet. Add skills or preferred roles and load jobs.':saved?'Save a job to see it here.':
            'No jobs found. Clear filters, import a listing or refresh Jobicy.'}</Empty></div>}
          <Pager result={results} go={go}/>
        </>}</Load>
      </section>
    </div>
    {importing && <ImportJob close={()=>modal(false)} done={()=>{modal(false);reset();showSaved(false);navigate('/jobs')}}/>}
  </main>
}
