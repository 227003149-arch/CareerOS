import { createRoot } from 'react-dom/client'
import { BrowserRouter, Routes, Route, useLocation } from 'react-router-dom'
import { lazy, Suspense, useEffect } from 'react'
import Auth, { authPaths } from './pages/Auth'
import Profile from './pages/Profile'
import Status from './pages/Status'
import Public from './pages/Public'
import Shell from './layouts/Shell'
import { Applications, ApplicationPage } from './pages/Applications'
import Trackers from './pages/Trackers'
import Resumes from './pages/Resumes'
import { Inbox, Settings } from './pages/Inbox'
import './styles/base.css'
import './styles/account.css'
import './styles/workspace.css'
import './styles/network.css'
import Jobs from './pages/Jobs'
import Community, { PublicProfile } from './pages/Community'
import Admin from './pages/Admin'

const Coach=lazy(()=>import('./pages/Coach'))
const Dashboard=lazy(()=>import('./pages/Dashboard'))
document.documentElement.dataset.theme=localStorage.getItem('careeros-theme')||'light'

function App() {
  const {pathname,hash}=useLocation()
  useEffect(()=>{
    const section=pathname.split('/')[1].replaceAll('-',' ')
    document.title=(section ? section[0].toUpperCase()+section.slice(1)+' · ' : '')+'CareerOS'
    if(hash==='#features') document.getElementById('features')?.scrollIntoView()
    else window.scrollTo(0,0)
  },[pathname,hash])
  return <Routes>
    <Route path="/" element={<Public/>}/>
    {['privacy','terms','unauthorized'].map(page=><Route key={page} path={'/'+page} element={<Public page={page}/>}/>)}
    <Route path="/status" element={<Status/>}/>
    {authPaths.map(mode=><Route key={mode} path={'/'+mode} element={<Auth key={mode} mode={mode}/>}/>)}
    <Route path="/people/:id" element={<PublicProfile/>}/>
    <Route element={<Shell/>}>
      <Route path="/jobs" element={<Jobs key="all"/>}/>
      <Route path="/recommendations" element={<Jobs key="matches" recommendations/>}/>
      <Route path="/community" element={<Community/>}/>
      <Route path="/admin" element={<Admin/>}/>
      <Route path="/dashboard" element={<Suspense fallback={<p role="status">Loading dashboard…</p>}><Dashboard/></Suspense>}/>
      <Route path="/coach/:tool?" element={<Suspense fallback={<p role="status">Opening coach…</p>}><Coach/></Suspense>}/>
      <Route path="/applications" element={<Applications/>}/>
      <Route path="/applications/new" element={<ApplicationPage mode="new"/>}/>
      <Route path="/applications/:id" element={<ApplicationPage mode="details"/>}/>
      <Route path="/applications/:id/edit" element={<ApplicationPage mode="edit"/>}/>
      {['skills','interviews','goals'].map(kind=><Route key={kind} path={'/'+kind} element={<Trackers key={kind} kind={kind}/>}/>)}
      <Route path="/resumes" element={<Resumes/>}/>
      <Route path="/notifications" element={<Inbox/>}/>
      <Route path="/settings" element={<Settings/>}/>
      <Route path="/profile" element={<Profile/>}/>
    </Route>
    <Route path="*" element={<Public page="missing"/>}/>
  </Routes>
}

createRoot(document.getElementById('root')).render(<BrowserRouter><App/></BrowserRouter>)
