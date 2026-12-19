import { useState, useEffect, useRef } from 'react'
import { NavLink, Link, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { Search, Users, ShieldCheck, Sparkles, LayoutDashboard, BriefcaseBusiness, CalendarDays, BookOpen, Files, Target, Bell, Settings, PanelLeft, X, ChevronDown } from 'lucide-react'
import { Brand, Theme, Load } from '../components/UI'
import { Workspace, useData } from '../context/Workspace'
import { submit, forget, describe, watchSession } from '../services/account'

const links = [
  ['dashboard','Dashboard',LayoutDashboard],['applications','Applications',BriefcaseBusiness],
  ['interviews','Interviews',CalendarDays],['resumes','Résumés',Files],
  ['skills','Skills',BookOpen],['goals','Goals',Target],['coach','Career coach',Sparkles],
  ['jobs','Job discovery',Search],['community','Community',Users],
  ['notifications','Notifications',Bell],['settings','Settings',Settings],
]

function Navigation({close,role}) {
  return <><div className="row"><Brand/>{close && <button className="icon" aria-label="Close menu" onClick={close}><X/></button>}</div>
    <nav aria-label="Workspace">{links.map(([path,text,Icon],i)=><div key={path}>
      {[0,4,7,9].includes(i) && <small>{i===0?'Workspace':i===4?'Growth':i===7?'Explore':'Account'}</small>}
      <NavLink to={'/'+path} onClick={close}><Icon/>{text}</NavLink>
    </div>)}
      {role==='ADMIN' && <NavLink to="/admin"><ShieldCheck/>Administration</NavLink>}
    </nav>
    <Link className="foot-link" to="/status">System status</Link>
  </>
}

export default function Shell() {
  const current = useData('/me')
  const [profile,rename] = useState()
  const [version,update] = useState(0)
  const [notice,tell] = useState('')
  const mobile = useRef()
  const menu = useRef()
  const navigate = useNavigate()
  const { pathname } = useLocation()
  useEffect(()=>watchSession(()=>navigate('/login',{replace:true})),[navigate])
  useEffect(()=>{
    if (!notice) return
    const timer=setTimeout(()=>tell(''),3500)
    return ()=>clearTimeout(timer)
  },[notice,version])
  useEffect(()=>{
    menu.current?.removeAttribute('open')
    mobile.current?.close()
    window.scrollTo(0,0)
  },[pathname])
  const refresh = message => { update(n=>n+1); tell(message) }
  async function logout() {
    try { await submit('/auth/logout'); forget(); navigate('/login',{replace:true}) }
    catch(e) { tell(describe(e)) }
  }
  return <Load query={current}>{user=>
    <Workspace.Provider value={{user:profile?{...user,profile}:user,refresh,version,updateProfile:rename}}>
      <div className="workspace">
        <aside className="sidebar"><Navigation role={user.role}/></aside>
        <dialog className="drawer" ref={mobile} aria-label="Navigation"><Navigation role={user.role} close={()=>mobile.current.close()}/></dialog>
        <div className="content">
          <header className="topbar">
            <button className="icon mobile-nav" aria-label="Open menu" onClick={()=>mobile.current.showModal()}><PanelLeft/></button>
            <span className="today">{new Date().toLocaleDateString('en-GB',{weekday:'long',day:'numeric',month:'long'})}</span>
            <Theme/><Link to="/notifications" className="icon" aria-label="Open notifications"><Bell/></Link>
            <details ref={menu} className="account-menu" onKeyDown={e=>{if(e.key==='Escape') menu.current.open=false}}>
              <summary aria-label="Account menu" role="button"><span className="avatar">{(profile||user.profile).picture?<img alt="" src={'data:image/png;base64,'+(profile||user.profile).picture}/>:(profile||user.profile).fullName[0]}</span>
                <b>{(profile||user.profile).fullName}</b><ChevronDown/></summary>
              <div className="popover">
                <Link to="/profile" onClick={()=>menu.current.open=false}>My profile</Link>
                <Link to="/settings" onClick={()=>menu.current.open=false}>Settings</Link>
                <button onClick={logout}>Sign out</button>
              </div>
            </details>
          </header>
          <div className="screen"><Outlet/></div>
          {notice && <div className="toast" role="status">{notice}</div>}
        </div>
      </div>
    </Workspace.Provider>
  }</Load>
}
