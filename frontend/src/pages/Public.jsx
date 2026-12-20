import { Link } from 'react-router-dom'
import { ArrowRight, BriefcaseBusiness, CalendarDays, Target, Menu } from 'lucide-react'
import { Brand, Theme } from '../components/UI'

const pages = {
  privacy:['Privacy notice','CareerOS stores your account, profile, job search records and notification settings in PostgreSQL. The development setup stores PDFs locally. Cloud mode uses Supabase in Mumbai for PostgreSQL and private PDF storage. Cloud uploads require separate confirmation. With your permission, local search stores excerpts and vectors until you remove the index, delete the version or revoke consent. With the same permission, coaching stores reports, answers, plans and conversations in the application database. Delete them individually or revoke consent to erase them all. Manual job imports are private. Refreshing Jobicy requests a shared batch without your filters or profile. Community posts and replies are visible to signed-in members. Publishing a public profile makes your alias and bio visible to anyone with the link and attaches the alias to your community contributions. Reports are reviewed by administrators, who can see account emails and status. Usage counts and attempt records remain until account deletion. Anyone with access to the development outbox can read verification codes. Use sample information only.',
    'Your browser keeps session cookies and a theme preference. You can export your records, download PDFs and delete your account from the workspace. Account deletion removes access immediately and queues private PDF cleanup. Copies you downloaded remain on your device.'],
  terms:['Terms of use','This development preview is for personal testing. Use synthetic records and documents you have permission to use. Keep sign-in codes private and respect other users’ data.',
    'Check deadlines and meeting times yourself. Alerts update when you open the dashboard or inbox. CareerOS does not submit applications, send emails or guarantee an interview or job offer.'],
  unauthorized:['Access denied','This account cannot open that page. Sign in with the appropriate account or return to your dashboard.'],
  missing:['Page not found','We couldn’t find this page. Check the address or return home.'],
}

const demo=import.meta.env.MODE==='demo'
const start=demo?'/status':'/register'

export default function Public({page}) {
  const [title,...paragraphs]=pages[page] || []
  return <div className="public">
    <header className="row"><Brand/>
      <nav className="group desktop-links"><Link to="/#features">Features</Link><Link to="/privacy">Privacy</Link></nav>
      <div className="group"><Theme/><Link to="/login">Sign in</Link><Link className="btn desktop-links" to={start}>{demo?'System status':'Get started'}</Link>
        <details className="mobile-nav"><summary aria-label="Navigation"><Menu/></summary>
          <div className="popover"><Link to={start}>{demo?'System status':'Create account'}</Link><Link to="/privacy">Privacy</Link><Link to="/terms">Terms</Link></div>
        </details>
      </div>
    </header>
    {page ? <main className="paper prose"><h1>{title}</h1>{paragraphs.map(p=><p key={p}>{p}</p>)}
      <Link className="btn" to={page==='unauthorized'?'/dashboard':'/'}>{page==='unauthorized'?'Dashboard':'Back home'}</Link>
    </main> : <main>
      <section className="hero">
        <div>
          <h1>Your job search,<br/><em>in one place.</em></h1>
          <p>Track every application, prepare for interviews and build the skills you need for your next role.</p>
          {demo && <p>Personal demo · Access is limited to test accounts. Please use sample data only.</p>}
          <div className="group"><Link className="btn" to={demo?'/login':start}>{demo?'Sign in':'Create account'} <ArrowRight/></Link><Link to={demo?'/status':'/login'}>{demo?'System status':'Sign in'}</Link></div>
        </div>
        <img src="/summit.svg" alt="A winding mountain trail leading to a flag at sunrise"/>
      </section>
      <section className="features" id="features">{[
        [BriefcaseBusiness,'Track applications','Move roles across your board and see which résumé you sent.'],
        [CalendarDays,'Plan interviews','Keep meeting links, preparation notes and feedback together.'],
        [Target,'Build skills','Save learning resources and check off milestones as you go.'],
      ].map(([Icon,name,description])=><article key={name}><Icon/><h2>{name}</h2><p>{description}</p></article>)}</section>
    </main>}
    <footer className="group"><strong>CareerOS</strong><Link to="/privacy">Privacy</Link><Link to="/terms">Terms</Link>
      <Link to="/status">Workspace status</Link>
      <button onClick={()=>document.querySelector('#feedback').showModal()}>Feedback</button>
    </footer>
    <dialog id="feedback"><form method="dialog" className="stack"><h2>Share feedback</h2>
      <p>Write a note to share with the project owner. This saves a text file on your device. Nothing is sent.</p>
      <label>Your feedback<textarea required maxLength={2000} name="feedback"/></label>
      <div className="group"><button formNoValidate className="btn secondary">Cancel</button>
        <button className="btn" onClick={e=>{
          const text=e.target.form.feedback.value
          if (!text) return
          const a=document.createElement('a')
          a.href=URL.createObjectURL(new Blob([text],{type:'text/plain'}))
          a.download='careeros-feedback.txt'
          a.click()
          setTimeout(()=>URL.revokeObjectURL(a.href),1000)
        }}>Save feedback</button></div>
    </form></dialog>
  </div>
}
