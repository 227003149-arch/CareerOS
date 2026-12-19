import { AISettings } from '../components/LocalAI'
import { Link } from 'react-router-dom'
import { useState } from 'react'
import { useAction, useData } from '../context/Workspace'
import { Load, Empty, Pager, Tabs, Title, Theme } from '../components/UI'
import { account } from '../services/account'
import { date, label, pathFor } from '../utils/workspace'

export function Inbox() {
  const [view,set]=useState('All')
  const [page,go]=useState(0)
  const query=useData(pathFor('/notifications',{page,unreadOnly:view==='Unread'}))
  const {run,busy,error}=useAction()
  return <>
    <Title title="Notifications" sub="Reminders update here and on your dashboard."><Link to="/settings">Preferences</Link></Title>
    <Load query={query}>{({results,unread})=><section className="paper">
      <div className="row"><Tabs tabs={['All','Unread']} current={view} select={v=>{go(0);set(v)}}/>
        <button disabled={busy||!unread} onClick={()=>run(()=>account('/notifications/read-all',{},'post'),'Inbox cleared.',()=>go(0))}>Mark all as read ({unread})</button></div>
      {error && <p role="alert">{error}</p>}
      {results.items.map(n=><div className="line" key={n.id}>
        <div><small>{label(n.category)} · {date(n.createdAt,true)}</small>
          <p className={!n.readAt?'font-bold':''}>{n.message}</p>
          {n.category==='RECOMMENDATION' && <Link to="/recommendations">View matches</Link>}
          {n.category==='COMMUNITY' && <Link to="/community">View community</Link>}</div>
        <button disabled={busy} onClick={()=>run(()=>account('/notifications/'+n.id,{read:!n.readAt},'patch'),'Notification updated.')}>
          {n.readAt?'Mark unread':'Mark read'}</button>
      </div>)}
      {!results.items.length && <Empty>You’re caught up.</Empty>}
      <Pager result={results} go={go}/>
    </section>}</Load>
  </>
}

export function Settings() {
  const query=useData('/notifications/preferences')
  const {run,busy,error}=useAction()
  const options={interviews:'Upcoming interviews',applications:'Application deadlines',goals:'Goal deadlines',learning:'Learning milestones',accountEvents:'Account activity',recommendations:'Job recommendations',community:'Community likes and replies'}
  function save(event) {
    event.preventDefault()
    const data=new FormData(event.currentTarget)
    const values={timeZone:data.get('timeZone')}
    for (const key of Object.keys(options)) values[key]=data.has(key)
    run(()=>account('/notifications/preferences',values,'put'),'Preferences saved.')
  }
  return <>
    <Title title="Settings"/>
    <div className="split">
      <section className="paper"><h2>In-app notifications</h2>
        <Load query={query}>{prefs=><form className="stack" onSubmit={save}>
          <label>Time zone for deadlines and activity<input list="zones" name="timeZone" required defaultValue={prefs.timeZone}/></label>
          <datalist id="zones">{['UTC',...Intl.supportedValuesOf('timeZone')].map(z=><option key={z}>{z}</option>)}</datalist>
          {Object.entries(options).map(([key,title])=><label key={key} className="check">
            <input type="checkbox" name={key} defaultChecked={prefs[key]}/>{title}</label>)}
          {error && <p role="alert">{error}</p>}
          <button className="btn" disabled={busy}>Save preferences</button>
        </form>}</Load>
      </section>
      <div className="stack">
        <AISettings/>
        <section className="paper stack"><h2>Appearance &amp; privacy</h2>
          <div className="row">Dark mode <Theme/></div>
          <Link to="/profile">Profile, password &amp; export</Link>
          <Link to="/community?view=Profile">Manage public profile</Link>
          <Link to="/privacy">Privacy notice</Link>
          <p>Only you can access your workspace through the app. External AI and email delivery are disabled.</p>
        </section>
      </div>
    </div>
  </>
}
