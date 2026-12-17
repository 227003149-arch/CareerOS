import { createRoot } from 'react-dom/client'
import { BrowserRouter, Routes, Route, Link } from 'react-router-dom'
import Status from './pages/Status'
import './styles/base.css'
import './styles/account.css'
import Auth, { authPaths } from './pages/Auth'
import Profile from './pages/Profile'

createRoot(document.getElementById('root')).render(
  <BrowserRouter>
    <Routes>
      {authPaths.map(mode => <Route key={mode} path={'/'+mode} element={<Auth key={mode} mode={mode} />} />)}
      <Route path="/profile" element={<Profile />} />
      <Route path="/" element={<Status />} />
      <Route path="*" element={<main className="p-10"><h1>Page not found</h1><Link className="underline" to="/">Workspace status</Link></main>} />
    </Routes>
  </BrowserRouter>,
)
