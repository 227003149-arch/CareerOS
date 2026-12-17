import { createRoot } from 'react-dom/client'
import { BrowserRouter, Routes, Route, Link } from 'react-router-dom'
import Status from './pages/Status'
import './styles/base.css'

createRoot(document.getElementById('root')).render(
  <BrowserRouter>
    <Routes>
      <Route path="/" element={<Status />} />
      <Route path="*" element={<main className="p-10"><h1>Page not found</h1><Link className="underline" to="/">Workspace status</Link></main>} />
    </Routes>
  </BrowserRouter>,
)
