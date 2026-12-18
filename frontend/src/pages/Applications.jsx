import { useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { Plus, ArrowLeft, Pencil, ArrowUpDown } from 'lucide-react'
import { Load, Title, Empty, Pager, Remove, Tabs, Options } from '../components/UI'
import Editor from '../components/Editor'
import { useAction, useData } from '../context/Workspace'
import { account } from '../services/account'
import { stages, label, date, pathFor } from '../utils/workspace'

function Stage({job}) {
  const {run,error,busy}=useAction()
  return <div><select className={'stage-select '+job.status} aria-label={'Stage for '+job.company} value={job.status} disabled={busy}
    onChange={e=>run(()=>account('/applications/'+job.id+'/status',{status:e.target.value},'patch'),'Stage updated.')}>
    <Options items={stages}/>
  </select>{error && <p role="alert">{error}</p>}</div>
}

function Lane({stage,filters}) {
  const [page,set]=useState(0)
  const data=useData(pathFor('/applications',{...filters,status:stage,size:8,page}))
  return <section className="lane"><Load query={data}>{({results})=><>
    <h3><span className={'dot '+stage}/>{label(stage)} <small>{results.totalElements}</small></h3>
    {results.items.map(job=><article className="paper" key={job.id}>
      <Link to={'/applications/'+job.id}><b>{job.jobTitle}</b><p>{job.company}</p></Link>
      {job.deadline && <small>Due {date(job.deadline)}</small>}<Stage job={job}/>
    </article>)}
    {!results.items.length && <small>No applications</small>}
    <Pager result={results} go={set}/>
  </>}</Load></section>
}

export function Applications() {
  const [params,write]=useSearchParams()
  const filters=Object.fromEntries(params)
  const board=filters.view==='Board'
  const {view:mode,...query}=filters
  const result=useData(board?null:pathFor('/applications',{...query,size:10}))
  function update(patch) {
    write({...filters,page:0,...patch})
  }
  function search(e) {
    e.preventDefault()
    update(Object.fromEntries(new FormData(e.currentTarget)))
  }
  return <>
    <Title title="Applications" sub="Track roles from first save to final decision."><Link to="/applications/new" className="btn"><Plus/>Add application</Link></Title>
    <div className="toolbar"><Tabs tabs={['List','Board']} current={mode||'List'} select={view=>update({view,status:''})}/>
      {!board && <select aria-label="Filter by stage" value={filters.status||''} onChange={e=>update({status:e.target.value})}><option value="">All stages</option><Options items={stages}/></select>}
      <select aria-label="Sort applications" value={filters.sort||'updatedAt'} onChange={e=>update({sort:e.target.value})}>
        {Object.entries({updatedAt:'Updated',createdAt:'Created',jobTitle:'Job title',company:'Company',appliedOn:'Applied',deadline:'Deadline',status:'Stage'}).map(([k,v])=><option value={k} key={k}>{v}</option>)}
      </select>
      <button className="btn secondary" onClick={()=>update({direction:filters.direction==='ASC'?'DESC':'ASC'})}><ArrowUpDown/>{filters.direction==='ASC'?'Ascending':'Descending'}</button>
    </div>
    <form className="toolbar search" key={params.toString()} onSubmit={search}>
      {['q','location','employmentType'].map((k,i)=>{
        const title=['Search jobs or companies','Location','Employment type'][i]
        return <input key={k} name={k} aria-label={title} placeholder={title} maxLength={200} defaultValue={filters[k]}/>
      })}
      <button className="btn secondary">Search</button><Link to="/applications">Reset</Link>
    </form>
    {board?<div className="board" tabIndex={0} aria-label="Application board" key={'board-'+params.toString()}>{stages.map(s=><Lane key={s} stage={s} filters={query}/>)}</div>:
      <Load query={result}>{({results})=><section className="paper">
        {results.items.length ? <div className="scroll"><table><thead><tr><th>Role &amp; company</th><th>Stage</th><th>Applied</th><th>Deadline</th></tr></thead>
          <tbody>{results.items.map(job=><tr key={job.id}><td><Link to={'/applications/'+job.id}>{job.jobTitle}</Link><p>{job.company}</p></td>
            <td><Stage job={job}/></td><td>{date(job.appliedOn)}</td><td>{date(job.deadline)}</td></tr>)}</tbody></table></div>:
          <Empty>No matching applications. Add a role or clear the filters.</Empty>}
        <Pager result={results} go={page=>update({page})}/>
      </section>}</Load>}
  </>
}

export function ApplicationPage({mode}) {
  const {id}=useParams()
  const navigate=useNavigate()
  const [page,set]=useState(0)
  const uri=id && /^[a-zA-Z0-9-]+$/.test(id)?'/applications/'+id:null
  const item=useData(uri)
  const history=useData(uri && mode==='details'?uri+'/history?page='+page:null)
  const resume=useData(item.data?.resumeId?'/resumes/'+item.data.resumeId:null)
  const back=<Link className="group back" to="/applications"><ArrowLeft/> Applications</Link>
  if (id && !uri) return <>{back}<Empty>Invalid application address.</Empty></>
  function edit(job) {
    return <><Title title={id?'Edit application':'Add application'}/><Editor inline kind="applications" item={job}
      close={()=>navigate(id?uri:'/applications')} saved={saved=>navigate('/applications/'+saved.id,{replace:true})}/></>
  }
  return <>{back}{mode==='new'?edit():<Load query={item}>{job=>mode==='edit'?edit(job):<>
    <Title title={job.jobTitle} sub={job.company}>
      <div className="group"><Link className="btn secondary" to={uri+'/edit'}><Pencil/> Edit</Link>
        <Remove path={uri} what={job.company+' and its interviews and history'} done={()=>navigate('/applications',{replace:true})}/></div>
    </Title>
    <div className="split"><section className="paper stack">
      <Stage job={job}/>
      <dl>{Object.entries({location:'Location',employmentType:'Employment',source:'Source',salary:'Salary',appliedOn:'Applied',deadline:'Deadline',description:'Description',notes:'Notes'}).map(([key,name])=>
        <div key={key}><dt>{name}</dt><dd>{['appliedOn','deadline'].includes(key)?date(job[key]):job[key]||'—'}</dd></div>)}</dl>
      {job.jobUrl && <a href={job.jobUrl} target="_blank" rel="noreferrer">Open job posting ↗</a>}
      {job.resumeId && <Load query={resume}>{doc=><Link to={'/resumes?seriesId='+doc.seriesId}>{doc.name} · v{doc.version}</Link>}</Load>}
      <Link to={'/interviews?applicationId='+job.id} className="btn secondary">Manage interviews</Link>
    </section><section className="paper"><h2>Stage history</h2>
      <Load query={history}>{data=><>{data.items.map(change=><div className="line" key={change.id}>{label(change.status)}<small>{date(change.changedAt,true)}</small></div>)}
        <Pager result={data} go={set}/></>}</Load>
    </section></div>
  </>}</Load>}</>
}
