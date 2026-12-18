import { createContext, useContext, useEffect, useEffectEvent, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { account, describe, forget } from '../services/account'
import { allPages } from '../utils/workspace'

export const Workspace = createContext({})
export const useWorkspace = () => useContext(Workspace)

export function useData(url, all = false) {
  const [state,set] = useState({})
  const [retry,again] = useState(0)
  const { version = 0 } = useWorkspace()
  const navigate = useNavigate()
  const expired = useEffectEvent(() => {
    forget()
    navigate('/login',{replace:true})
  })
  const key = JSON.stringify([url,all,retry,version])
  useEffect(() => {
    if (!url) return
    let live = true
    const load = all ? allPages(url,()=>live) : account(url)
    load.then(data => { if (live) set({key,data}) }).catch(e => {
      if (!live) return
      if (e.response?.status===401) expired()
      else set({key,error:describe(e)})
    })
    return () => { live = false }
  }, [url,all,key])
  return { ...(state.key===key ? state : {}), retry:()=>again(n=>n+1) }
}

export function useAction() {
  const [busy,lock] = useState(false)
  const [error,fail] = useState('')
  const { refresh } = useWorkspace()
  const navigate = useNavigate()
  async function run(task, message, done) {
    lock(true)
    fail('')
    try {
      const result = await task()
      if (message) refresh(message)
      done?.(result)
    } catch (e) {
      if (e.response?.status===401) { forget(); navigate('/login',{replace:true}) }
      else fail(describe(e))
    } finally { lock(false) }
  }
  return { run,busy,error }
}
