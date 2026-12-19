import { useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAction, useData, useWorkspace } from '../context/Workspace'
import { Empty, Load, Options, Pager, Tabs, Title } from '../components/UI'
import { account } from '../services/account'
import { date, label, pathFor } from '../utils/workspace'

function Records({tab}) {
  const [filters,set]=useState({})
  const [page,go]=useState(0)
  const path='/admin/'+tab.toLowerCase()
  const query=useData(pathFor(path,{...filters,page}))
  const {busy,error,run}=useAction()
  function update(id,data,prompt) {
    if(window.confirm(prompt)) run(()=>account(path+'/'+id,data,'patch'),'Action recorded.',()=>go(0))
  }
  return <section className="paper stack">
    <h2>{tab==='Reports'?'Pending reports':tab==='Users'?'Account access':'Audit log'}</h2>
    {tab==='Users' && <form className="toolbar" onSubmit={event=>{
      event.preventDefault();set(Object.fromEntries(new FormData(event.currentTarget)));go(0)
    }}>
      <input name="q" aria-label="Account email" placeholder="Search email" maxLength={254}/>
      <select name="status" aria-label="Account status"><option value="">All statuses</option>
        <Options items={['ACTIVE','DISABLED','PENDING']}/></select>
      <button className="btn">Search</button>
    </form>}
    {error && <p role="alert">{error}</p>}
    <Load query={query}>{result=><>
      {!result.items.length && <Empty>{tab==='Reports'?'No reports awaiting review.':'No entries found.'}</Empty>}
      {result.items.map(row=>{
        const active=row.status==='ACTIVE'
        const next=active?'DISABLED':'ACTIVE'
        return <article key={row.id} className="line">
          {tab==='Reports'?<>
            <div><small>{label(row.kind)} · {label(row.reason)} · {date(row.createdAt,true)}</small>
              {row.alias && <h3>{row.alias}</h3>}<p className="prose-text">{row.body}</p></div>
            <div className="group">
              <button disabled={busy} onClick={()=>update(row.id,{decision:'DISMISS'},'Dismiss this report?')}>Dismiss</button>
              <button className="danger" disabled={busy} onClick={()=>update(row.id,{decision:'HIDE'},'Hide this content and resolve its reports?')}>Hide</button>
            </div>
          </>:tab==='Users'?<>
            <div><b>{row.email}</b><p>{label(row.role)} · {label(row.status)}</p></div>
            {row.role==='USER' && row.status!=='PENDING' &&
              <button disabled={busy} className={active?'danger':''} onClick={()=>update(row.id,{status:next},
                (active?'Disable access and end all sessions for ':'Restore access for ')+row.email+'?')}>
                {active?'Disable':'Reactivate'}</button>}
          </>:<div><b>{label(row.action)} · {date(row.createdAt,true)}</b>
            <p>Actor {row.actorId||'Deleted account'} · Target {row.targetId}</p></div>}
        </article>
      })}
      <Pager result={result} go={go}/>
    </>}</Load>
  </section>
}

function Console() {
  const query=useData('/admin/overview')
  const [tab,set]=useState('Reports')
  return <main className="network stack">
    <Title title="Administration" sub="Review community safety, account access and platform usage."/>
    <Load query={query}>{data=><>
      <div className="admin-stats">{Object.entries({Accounts:data.accounts,Applications:data.applications,
        Posts:data.posts,'Open reports':data.pendingReports,'AI attempts':data.attempts,'Résumé storage (bytes)':data.storageBytes})
        .map(([key,n])=><div className="paper" key={key}><small>{key}</small><h2>{n.toLocaleString()}</h2></div>)}</div>
      <p>API and database responded · {date(data.databaseTime,true)}</p>
    </>}</Load>
    <div><Tabs tabs={['Reports','Users','Audit']} current={tab} select={set}/></div>
    <Records key={tab} tab={tab}/>
  </main>
}

export default function Admin() {
  const {user}=useWorkspace()
  return user.role==='ADMIN'?<Console/>:<Navigate to="/unauthorized" replace/>
}
