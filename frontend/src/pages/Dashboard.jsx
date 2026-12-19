import { Link } from 'react-router-dom'
import { ResponsiveContainer, AreaChart, Area, XAxis, YAxis, Tooltip, CartesianGrid } from 'recharts'
import { CalendarDays, BriefcaseBusiness, Trophy, CircleX, Plus, ArrowUpRight, Bell } from 'lucide-react'
import { Load, Progress, Empty } from '../components/UI'
import { useData, useWorkspace } from '../context/Workspace'
import { date, stages, label } from '../utils/workspace'

const paths = { INTERVIEW:'interviews', GOAL:'goals', APPLICATION:'applications', LEARNING:'skills', RESUME:'resumes' }

function Updates({title,rows}) {
  return <section className="paper"><h2>{title}</h2>
    {rows.length ? rows.map((item,i)=><Link className="line" key={i}
      to={'/'+paths[item.category]+(item.category==='APPLICATION'?'/'+item.sourceId:'')}>
      <span>{item.title}</span><small>{date(item.dueOn||item.occurredAt,!!item.occurredAt)}</small>
    </Link>) : <Empty>{title==='Recent activity'?'Your updates will appear here.':'No upcoming deadlines.'}</Empty>}
  </section>
}

export default function Dashboard() {
  const {user}=useWorkspace()
  const query=useData('/dashboard')
  const matches=useData('/jobs?view=MATCHES')
  return <Load query={query}>{d=><div className="stack">
    <header className="welcome row"><div><h1>Welcome, {user.profile.fullName.split(' ')[0]}</h1>
      <Link to="/notifications" className="group"><Bell/>{d.unreadNotifications} unread notifications</Link></div>
      <Link className="btn" to="/applications/new"><Plus/>Add application</Link>
    </header>
    <div className="metrics">{[
      ['Applications',d.totalApplications,'applications',BriefcaseBusiness],
      ['Upcoming interviews',d.upcomingInterviewCount,'interviews?view=Upcoming',CalendarDays],
      ['Offers',d.offers,'applications?status=OFFERED',Trophy],
      ['Rejections',d.rejections,'applications?status=REJECTED',CircleX],
    ].map(([name,n,to,Icon])=><Link key={name} to={'/'+to} className="paper">
      <Icon/><span>{name}</span><strong>{n}</strong></Link>)}</div>
    <div className="split">
      <section className="paper"><h2>Application activity</h2><p>Stage changes · Last 30 days · {d.timeZone}</p>
        {d.applicationActivity.length ? <div className="chart">
          <ResponsiveContainer width="100%" height={210}>
            <AreaChart data={d.applicationActivity} margin={{top:16,right:18,left:0,bottom:0}}>
              <CartesianGrid vertical={false} stroke="var(--edge)"/>
              <XAxis dataKey="day" tickFormatter={v=>date(v).slice(0,6)} fontSize={12} stroke="var(--muted)"/>
              <YAxis width={26} allowDecimals={false} fontSize={12} stroke="var(--muted)"/>
              <Tooltip contentStyle={{background:'var(--paper)'}}/>
              <Area isAnimationActive={false} dataKey="changes" type="linear" fill="#4eb396" stroke="var(--accent)" strokeWidth={3} dot={{r:4}}/>
            </AreaChart>
          </ResponsiveContainer>
          <details><summary>View chart data</summary>{d.applicationActivity.map(a=><p key={a.day}>{date(a.day)} · {a.changes}</p>)}</details>
        </div> : <Empty>Add an application to start tracking activity.</Empty>}
      </section>
      <section className="paper"><h2>Application stages</h2>
        {stages.map(s=><Link key={s} className="stage" to={'/applications?status='+s}><span>{label(s)}</span>
          <progress aria-label={label(s)} max={d.totalApplications||1} value={d.byStatus[s]}/><b>{d.byStatus[s]}</b></Link>)}
      </section>
    </div>
    <div className="split">
      <section className="paper"><div className="row"><h2>Upcoming interviews</h2><Link to="/interviews?view=Calendar">Calendar</Link></div>
        {d.upcomingInterviews.length ? d.upcomingInterviews.map(i=><Link className="line" key={i.id} to="/interviews?view=Upcoming">
          <span>{i.company} · {i.round}</span><small>{date(i.startsAt,true)}</small></Link>) : <Empty>No interviews scheduled.</Empty>}</section>
      <section className="paper"><h2>Learning &amp; goals</h2>
        {['skills','goals'].map(k=><Link className="growth" key={k} to={'/'+k}><div className="row">{label(k)} · {d[k].completed} of {d[k].total} complete <ArrowUpRight/></div><Progress value={d[k].averageProgress}/></Link>)}
      </section>
      <Updates title="Recent activity" rows={d.recentActivity}/><Updates title="Upcoming deadlines" rows={d.upcomingDeadlines}/>
    </div>
    <section className="paper"><div className="row"><h2>Job recommendations</h2><Link to="/recommendations">View matches</Link></div>
      <Load query={matches}>{({results})=>results.items.length?results.items.slice(0,3).map(({job,score,reasons})=>
        <div className="line" key={job.id}>
          <div><b>{job.title} · {job.company}</b><p>{reasons.join(' · ')}</p>
            {!job.imported && <a href={job.url} rel="noreferrer" target="_blank">Source · Jobicy ↗</a>}</div>
          <small>{score} / 100 match</small>
        </div>):<p>Add skills and <Link to="/jobs">explore jobs</Link> to find matches.</p>}</Load>
    </section>
  </div>}</Load>
}
