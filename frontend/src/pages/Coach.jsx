import { useState } from 'react'
import { Link, NavLink, useLocation, useParams } from 'react-router-dom'
import { Plus, Sparkles } from 'lucide-react'
import CoachResults from '../components/CoachResults'
import { Load, Empty, Pager, Remove, Options } from '../components/UI'
import { useAction, useData } from '../context/Workspace'
import { account } from '../services/account'
import { date } from '../utils/workspace'
import '../styles/coach.css'

const tools={
  REVIEW:['Résumé review','Find strengths and gaps in the text of a specific PDF.','Review résumé'],
  ATS:['ATS estimate','Compare a résumé with the wording of a job description.','Estimate compatibility'],
  GAPS:['Skill gaps','Compare the job with your résumé and listed skills.','Find gaps'],
  PRACTICE:['Mock interview','Practice one question at a time and review your answers.','Start interview'],
  PLAN:['Roadmap','Turn gaps and goals into a weekly study plan.','Build roadmap'],
  CHAT:['Career assistant','Ask about your recent workspace records or one indexed résumé.','Ask assistant'],
}
const base='/ai/coach/'
const types=['TECHNICAL','HR','BEHAVIORAL','JAVA','SPRING_BOOT','SQL','JAVASCRIPT','REACT']

function Documents({optional}) {
  const docs=useData('/resumes',true)
  return <Load query={docs}>{rows=>rows.length || optional ?
    <label>Résumé version<select name="resumeId" required={!optional} defaultValue={optional?'':rows.find(r=>r.isDefault)?.id}>
      {optional && <option value="">Workspace only</option>}
      {rows.map(r=><option key={r.id} value={r.id}>{r.name} · v{r.version}</option>)}
    </select></label> : <Link to="/resumes">Upload a résumé to continue</Link>}</Load>
}

function Setup({kind,entry,send,busy}) {
  const {state}=useLocation()
  const saved=kind==='PLAN'?entry?.body:null
  const topics=saved ? [...new Set(saved.steps.map(s=>s.topic))].join(', ') : state?.topics
  const analyze=['REVIEW','ATS','GAPS'].includes(kind)
  return <form onSubmit={send} className="stack">
    {(analyze || (kind==='CHAT' && !entry)) && <Documents optional={!analyze}/>}
    {['ATS','GAPS'].includes(kind) && <label>Job description<textarea name="job" required maxLength={6000}/></label>}
    {['PRACTICE','PLAN'].includes(kind) && <label>Target role<input name="role" maxLength={100} required defaultValue={saved?.role}/></label>}
    {kind==='PRACTICE' && <>
      <label>Technical subject or focus<input name="subject" required maxLength={100}/></label>
      <label>Interview type<select name="type"><Options items={types}/></select></label>
      <label>Difficulty<select name="level"><Options items={['BEGINNER','INTERMEDIATE','ADVANCED']}/></select></label>
      <label>Questions<select name="count" defaultValue="3">{[1,2,3].map(n=><option key={n}>{n}</option>)}</select></label>
    </>}
    {kind==='PLAN' && <>
      <label>Experience level<input name="experience" required maxLength={80} defaultValue={saved?.experience}/></label>
      <label>Study topics or gaps (comma-separated)<input name="topics" required maxLength={500} defaultValue={topics}/></label>
      <label>Career goal<textarea name="goal" required maxLength={400} defaultValue={saved?.goal}/></label>
      <label>Weekly study hours<input name="weeklyHours" type="number" required min="1" max="40" defaultValue={saved?.weeklyHours||5}/></label>
      <small>Choose up to eight topics. Listed skills reduce introductory study time.</small>
    </>}
    {kind==='CHAT' && <>
      {!entry && <small>Index a PDF in Résumés first if you want to include it. Answers use up to eight recent items per category. Verify AI responses against the excerpts.</small>}
      <label>Question<textarea name="question" required maxLength={350}/></label>
    </>}
    <button disabled={busy} className="btn">{saved?'Regenerate roadmap':tools[kind][2]}</button>
  </form>
}

function Tool({kind,settings}) {
  const [title,description]=tools[kind]
  const [page,go]=useState(0)
  const [entry,set]=useState()
  const [editing,edit]=useState(false)
  const history=useData(base+kind+'?page='+page)
  const {run,busy,error}=useAction()
  const [missing,warn]=useState('')
  function open(value) {
    set(value)
    edit(false)
    warn('')
  }
  function save(path,data,method='post') {
    run(()=>account(base+path,data,method),null,result=>{
      open(result)
      go(0)
      history.retry()
    })
  }
  function send(event) {
    event.preventDefault()
    const data=Object.fromEntries(new FormData(event.currentTarget))
    for(const key of ['weeklyHours','count']) if(key in data) data[key]=Number(data[key])
    if(data.resumeId==='') data.resumeId=null
    if(['REVIEW','ATS','GAPS'].includes(kind) && !data.resumeId) {
      warn('Choose an uploaded résumé before continuing.')
      return
    }
    if (entry) data.revision=entry.revision
    if (kind==='PRACTICE') save(entry?'practice/'+entry.id+'/answer':'practice',data)
    else if(kind==='CHAT') save('chat',{...data,threadId:entry?.id})
    else if(kind==='PLAN'){
      if(entry && !window.confirm('Replace this roadmap and reset its progress?')) return
      save('roadmaps',{...data,replaceId:entry?.id})
    } else save('analysis/'+kind,data)
  }
  function mark(step,completed) {
    save('roadmaps/'+entry.id,{step,completed,revision:entry.revision},'patch')
  }
  const blocked=kind==='CHAT' && !settings.vectorAvailable
  return <div className="split coach-work">
    <section className="paper stack">
      <div className="row"><h2>{title}</h2>
        {entry && <button disabled={busy} className="group" onClick={()=>open()}><Plus/>New</button>}
      </div>
      <p>{description}</p>
      {entry && !editing && <CoachResults {...{entry,send,busy,kind,mark}} edit={()=>edit(true)}/>}
      {blocked ? <p>Chat requires the pgvector profile. Other coaching tools remain available.</p> :
        (!entry || editing || kind==='CHAT') && <Setup {...{kind,entry,send,busy}} key={entry?.revision ?? 'new'}/>}
      {editing && <button disabled={busy} onClick={()=>edit(false)}>Cancel</button>}
      {busy && <p role="status">Working locally…</p>}
      {(error||missing) && <p role="alert">{error||missing}</p>}
    </section>
    <aside className="paper stack">
      <h2>Saved work</h2>
      <Load query={history}>{result=><>
        {!result.items.length && <Empty>No saved work yet.</Empty>}
        {result.items.map(item=><div key={item.id} className="row saved-work">
          <button disabled={busy} onClick={()=>run(()=>account(base+kind+'/'+item.id),null,open)}>
            {item.title}<small>{date(item.updatedAt,true)}</small></button>
          <Remove path={base+kind+'/'+item.id} what={item.title} done={()=>{
            if(entry?.id===item.id) open()
            if(result.items.length===1) go(Math.max(0,page-1))
          }}/>
        </div>)}
        <Pager result={result} go={go}/>
      </>}</Load>
      <small>Only you can view these records in the app. Revoking local processing removes all saved coaching work.</small>
    </aside>
  </div>
}

export default function Coach() {
  const {tool='REVIEW'}=useParams()
  const settings=useData('/ai/settings')
  return <main className="stack coach">
    <header className="row"><h1>Career coach</h1><Link to="/settings" className="group"><Sparkles/>AI settings</Link></header>
    <nav aria-label="Coaching tools" className="group">{Object.entries(tools).map(([key,[name]])=>
      <NavLink key={key} to={'/coach/'+key}>{name}</NavLink>)}</nav>
    <Load query={settings}>{s=>s.localConsent ? <>
      <p>{s.generationAvailable?'Local AI on · Check generated suggestions against your records.':'Local rules and evidence only · The language model is off.'}</p>
      {Object.hasOwn(tools,tool)?<Tool key={tool} kind={tool} settings={s}/>:<Link to="/coach/REVIEW">Choose a coaching tool</Link>}
    </> : <section className="paper stack">
      <h2>Choose whether to process your data locally</h2>
      <p>These tools use your selected documents and private workspace records. They save reports, answers and conversations in the application database. Grant permission in Settings to continue.</p>
      <Link to="/settings">Review consent</Link>
    </section>}</Load>
  </main>
}
