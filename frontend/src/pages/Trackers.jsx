import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { ChevronLeft, ChevronRight, Pencil, Plus } from 'lucide-react'
import { Load, Empty, Pager, Remove, Title, Options, Tabs, Progress } from '../components/UI'
import Editor from '../components/Editor'
import { useAction, useData } from '../context/Workspace'
import { account } from '../services/account'
import { date, pathFor, label, progressStates, monthRange, browserZone, localTime } from '../utils/workspace'

function Interview({item}) {
  return <>
    <h2>{item.company} · {item.round}</h2>
    <Link to={'/applications/'+item.applicationId}>{item.jobTitle}</Link>
    <p>{date(item.startsAt,true)} · {item.type}</p>
    <small>{label(item.status)}{item.reminderMinutes && ' · Reminder '+item.reminderMinutes+' min before'}</small>
    {item.meetingUrl && <a href={item.meetingUrl} target="_blank" rel="noreferrer">Join meeting ↗</a>}
    {['preparationNotes','feedback','result'].map((key,i)=>item[key] && <div key={key}>
      <b>{['Preparation','Feedback','Result'][i]}</b><p className="whitespace-pre-wrap">{item[key]}</p></div>)}
  </>
}

function Learning({item}) {
  return <>
    <h2>{item.name}</h2><p>{item.category} · {label(item.proficiency)}</p>
    <Progress value={item.progress}/>
    <small>{label(item.status)}{item.targetDate && ' · Due '+date(item.targetDate)}</small>
    {item.requiredFor.length>0 && <p>For {item.requiredFor.join(', ')}</p>}
    {item.resources.map(url=><a key={url} target="_blank" rel="noreferrer" href={url}>{url} ↗</a>)}
  </>
}

function Goal({item}) {
  const {run,error,busy}=useAction()
  return <>
    <h2>{item.title}</h2><p>{item.category} · {label(item.priority)} priority</p>
    <Progress value={item.progress}/>
    <small>{item.completed?'Completed':item.deadline?'Due '+date(item.deadline):'Open'}</small>
    {item.milestones.map(step=><label className="check" key={step.id}>
      <input type="checkbox" disabled={busy} checked={step.completed} onChange={()=>run(
        ()=>account('/goals/'+item.id+'/milestones/'+step.id,{completed:!step.completed},'patch'),'Progress updated.')}/>
      {step.title}</label>)}
    {error && <p role="alert">{error}</p>}
  </>
}

function Calendar({applicationId,open}) {
  const [month,setMonth]=useState(localTime(new Date()).slice(0,7))
  const {offset,count,from,to}=monthRange(month)
  const data=useData(pathFor('/interviews',{applicationId,from,to}),true)
  const day=new Date(from)
  const shift=step=>setMonth(localTime(new Date(day.getFullYear(),day.getMonth()+step,1)).slice(0,7))
  return <section className="paper">
    <div className="row"><button className="icon" aria-label="Previous month" onClick={()=>shift(-1)}><ChevronLeft/></button>
      <h2>{day.toLocaleDateString('en-GB',{month:'long',year:'numeric'})}</h2>
      <button className="icon" aria-label="Next month" onClick={()=>shift(1)}><ChevronRight/></button></div>
    <Load query={data}>{items=><>
      <div className="calendar">
        {['Mon','Tue','Wed','Thu','Fri','Sat','Sun'].map(d=><small key={d}>{d}</small>)}
        {Array.from({length:offset+count},(_,i)=>{
          const n=i-offset+1
          const entries=items.filter(x=>new Date(x.startsAt).getDate()===n)
          return <div key={i}>{n>0 && <>{n}{entries.map(x=><button key={x.id}
            title={x.company+' · '+date(x.startsAt,true)} onClick={()=>open(x)}>{localTime(x.startsAt).slice(11)} {x.company}</button>)}</>}</div>
        })}
      </div>
      {!items.length && <Empty>No interviews this month.</Empty>}
    </>}</Load>
  </section>
}

export default function Trackers({kind}) {
  const [params,write]=useSearchParams()
  const [editing,open]=useState(null)
  const {view='All',applicationId,...filters}=Object.fromEntries(params)
  const meeting=kind==='interviews'
  const calendar=meeting && view==='Calendar'
  const query=useData(calendar?null:pathFor('/'+kind,{...filters,size:9,applicationId,upcoming:view==='Upcoming'||undefined}))
  const Card={goals:Goal,skills:Learning,interviews:Interview}[kind]
  const title=kind.slice(0,-1)
  function change(values){write({...Object.fromEntries(params),page:0,...values})}
  return <>
    <Title title={label(kind)} sub={meeting?'Times shown in '+browserZone:kind==='goals'?'Break your next goal into milestones.':'Track proficiency, resources and target roles.'}>
      <button className="btn" onClick={()=>open(applicationId?{applicationId}:{})}><Plus/>Add {title}</button>
    </Title>
    <div className="toolbar">
      {meeting && <Tabs tabs={['All','Upcoming','Calendar']} current={view} select={view=>change({view})}/>}
      {kind==='goals' && <select aria-label="Goal status" value={filters.completed||''} onChange={e=>change({completed:e.target.value})}>
        <option value="">All goals</option><option value="false">Open</option><option value="true">Completed</option></select>}
      {kind==='skills' && <form className="group" key={params.toString()} onSubmit={e=>{
        e.preventDefault()
        change(Object.fromEntries(new FormData(e.currentTarget)))
      }}>
        <input name="role" aria-label="Required role" placeholder="Required role" defaultValue={filters.role}/>
        <input name="category" aria-label="Filter category" placeholder="Category" defaultValue={filters.category}/>
        <select name="status" aria-label="Learning status" defaultValue={filters.status}><option value="">All progress</option><Options items={progressStates}/></select>
        <button className="btn secondary">Filter</button>
      </form>}
      {!!params.size && <Link to={'/'+kind}>{applicationId?'Show all applications':'Reset'}</Link>}
    </div>
    {calendar?<Calendar applicationId={applicationId} open={open}/>:<Load query={query}>{result=><>
      <div className="tiles">{result.items.map(item=><article key={item.id} className="paper unit">
        <Card item={item}/>
        <div className="row tools"><button className="group" onClick={()=>open(item)}><Pencil/> Edit</button>
          <Remove path={'/'+kind+'/'+item.id} what={item.company||item.name||item.title} done={()=>change({page:result.items.length===1?Math.max(0,result.page-1):result.page})}/></div>
      </article>)}</div>
      {!result.items.length && <Empty>No {kind} here yet.</Empty>}
      <Pager result={result} go={page=>change({page})}/>
    </>}</Load>}
    {editing && <Editor kind={kind} item={editing} close={()=>open(null)}/>}
  </>
}
