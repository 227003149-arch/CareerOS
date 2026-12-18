import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { UserRound, LogOut } from 'lucide-react'
import { account, submit, describe, forget } from '../services/account'
import { useWorkspace } from '../context/Workspace'
import Security from '../components/Security'

const fields = {
  fullName:'Full name', location:'Location', education:'Education', college:'College or university',
  graduationYear:'Graduation year', experience:'Experience level', preferredRoles:'Preferred roles',
  interests:'Career interests', technicalSkills:'Technical skills', github:'GitHub profile',
  linkedin:'LinkedIn profile', portfolio:'Portfolio URL',
}

async function resize(file) {
  if (!['image/png','image/jpeg'].includes(file.type) || file.size > 2097152) throw Error()
  const image = await createImageBitmap(file)
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 160
  const side = Math.min(image.width, image.height)
  canvas.getContext('2d').drawImage(image,(image.width-side)/2,(image.height-side)/2,side,side,0,0,160,160)
  image.close()
  return canvas.toDataURL().split(',')[1]
}

export default function Profile() {
  const navigate = useNavigate()
  const {user:session,updateProfile}=useWorkspace()
  const [user, setUser] = useState(session)
  const [picture, setPicture] = useState(session?.profile.picture ?? null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  useEffect(() => {
    if (session) return
    let live = true
    account().then(data => {
      if (live) { setUser(data); setPicture(data.profile.picture) }
    }).catch(e => {
      if (!live) return
      if (e.response?.status === 401) navigate('/login', { replace:true })
      else setError(describe(e))
    })
    return () => { live = false }
  }, [navigate,session])

  function exit(path = '/login') {
    forget()
    navigate(path, { replace:true })
  }

  async function run(task) {
    setBusy(true)
    setError('')
    setMessage('')
    try { await task() }
    catch (e) {
      if (e.response?.status === 401) exit()
      else setError(describe(e))
    } finally { setBusy(false) }
  }

  function save(event) {
    event.preventDefault()
    const data = Object.fromEntries(new FormData(event.currentTarget))
    data.graduationYear = data.graduationYear ? Number(data.graduationYear) : null
    run(async () => {
      const saved=await account('/me', { ...data, picture }, 'put')
      setUser(saved)
      updateProfile?.(saved.profile)
      setMessage('Profile saved.')
    })
  }

  if (!user) return <main className="p-10" role="status">{error || 'Opening profile…'}</main>
  return <main className="account-shell profile">
    <div className="profile-card">
      <header className="flex justify-between items-center mb-7">
        <strong>CareerOS</strong>
        <button disabled={busy} onClick={() => run(async () => { await submit('/auth/logout'); exit() })}>
          <LogOut size={16}/> Sign out
        </button>
      </header>
      <h1>My profile</h1>
      <p className="break-all">{user.email} · {user.role}</p>
      <fieldset disabled={busy}>
        <div className="flex items-center gap-4 my-5 flex-wrap">
          {picture ? <img alt="Profile" className="rounded-full size-16" src={'data:image/png;base64,'+picture}/> : <UserRound size={44}/>}
          <label className="min-w-0">Profile photo
            <input type="file" accept="image/png,image/jpeg" onChange={async e => {
              const file = e.target.files[0]
              if (!file) return
              setBusy(true)
              try { setPicture(await resize(file)); setError('') }
              catch { setError('Choose a PNG or JPEG up to 2 MB.') }
              finally { setBusy(false) }
            }}/>
          </label>
          {picture && <button onClick={() => setPicture(null)}>Remove photo</button>}
        </div>
        <form onSubmit={save}>
          <div className="grid sm:grid-cols-2 gap-4">
            {Object.entries(fields).map(([key,label]) => <label key={key}>{label}
              <input name={key} required={key === 'fullName'} defaultValue={user.profile[key] || ''}
                type={key === 'graduationYear' ? 'number' : ['github','linkedin','portfolio'].includes(key) ? 'url' : 'text'} />
            </label>)}
          </div>
          <button>Save changes</button>
        </form>
        <Security run={run} exit={exit}/>
      </fieldset>
      {error && <p className="notice" role="alert">{error}</p>}
      {message && <p className="notice" role="status">{message}</p>}
    </div>
  </main>
}
