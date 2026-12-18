import { useEffect, useRef } from 'react'
import { ArrowUpRight, X, ChevronLeft, ChevronRight, Moon, Sun, Inbox, Trash2 } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAction } from '../context/Workspace'
import { account } from '../services/account'
import { label } from '../utils/workspace'

export function Brand() {
  return <Link className="brand" to="/"><ArrowUpRight aria-hidden/>CareerOS</Link>
}

export function Theme() {
  const dark = document.documentElement.dataset.theme==='dark'
  return <button className="icon theme" aria-label="Toggle dark mode" aria-pressed={dark} onClick={()=>{
    const value = document.documentElement.dataset.theme==='dark' ? 'light' : 'dark'
    document.documentElement.dataset.theme=value
    localStorage.setItem('careeros-theme',value)
    document.querySelectorAll('.theme').forEach(b=>b.setAttribute('aria-pressed',String(value==='dark')))
  }}><Sun/><Moon/></button>
}

export function Title({title,sub,children}) {
  return <div className="title"><div><h1>{title}</h1>{sub && <p>{sub}</p>}</div>{children}</div>
}

export function Load({query,children}) {
  if (query.error) return <div role="alert" className="empty">{query.error}<button className="btn" onClick={query.retry}>Try again</button></div>
  if (query.data===undefined) return <div role="status" className="skeleton">Loading…</div>
  return children(query.data)
}

export function Empty({children}) {
  return <div className="empty"><Inbox aria-hidden/>{children}</div>
}

export function Dialog({title,close,children,busy}) {
  const ref = useRef()
  useEffect(()=>{
    const el = ref.current
    el.showModal()
    return ()=>el.close()
  },[])
  return <dialog ref={ref} aria-label={title} onCancel={e=>{ e.preventDefault(); if(!busy) close() }}>
    <header className="row"><h2>{title}</h2><button className="icon" disabled={busy} aria-label="Close" onClick={close}><X/></button></header>
    {children}
  </dialog>
}

export function Remove({path,what,done}) {
  const {busy,run,error} = useAction()
  return <><button className="icon danger" aria-label={'Delete '+what} title="Delete" disabled={busy} onClick={()=>{
    if(window.confirm('Permanently delete '+what+'?')) run(()=>account(path,{},'delete'),'Deleted.',done)
  }}><Trash2/></button>{error && <p role="alert">{error}</p>}</>
}

export function Pager({result,go}) {
  if (result.totalPages<2 && !result.page) return null
  return <div className="pager">
    <button aria-label="Previous page" className="icon" disabled={!result.page} onClick={()=>go(result.page-1)}><ChevronLeft/></button>
    {result.page+1} / {result.totalPages}
    <button aria-label="Next page" className="icon" disabled={result.page+1>=result.totalPages} onClick={()=>go(result.page+1)}><ChevronRight/></button>
  </div>
}

export function Options({items}) {
  return items.map(item=><option key={item} value={item}>{label(item)}</option>)
}

export function Tabs({tabs,current,select}) {
  return <div className="tabs">{tabs.map(t=><button key={t} aria-pressed={t===current} onClick={()=>select(t)}>{t}</button>)}</div>
}

export function Progress({value}) {
  return <div className="progress"><progress aria-label="Progress" max="100" value={value}/>{value}%</div>
}
