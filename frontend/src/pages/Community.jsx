import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { Heart, MessageCircle, Flag, Search, ShieldCheck } from 'lucide-react'
import { Brand, Load, Empty, Pager, Title, Options, Dialog, Remove, Tabs } from '../components/UI'
import { useAction, useData } from '../context/Workspace'
import { account, publicProfile, describe } from '../services/account'
import { date, pathFor, label } from '../utils/workspace'

const base='/community'
const tabs=['Feed','People','Mine','Profile']

export function PublicProfile() {
  const {id}=useParams()
  const [state,set]=useState({})
  const [attempt,retry]=useState(0)
  const key=id+':'+attempt
  useEffect(()=>{
    let live=true
    publicProfile(id).then(data=>{if(live)set({data,key})}).catch(e=>{if(live)set({error:describe(e),key})})
    return ()=>{live=false}
  },[id,key])
  return <main className="public profile-preview"><Brand/>
    <Load query={{...(state.key===key?state:{}),retry:()=>retry(attempt+1)}}>{card=>
      <article className="paper stack"><small>Community profile</small><h1>{card.alias}</h1>
        <p className="prose-text">{card.body}</p></article>}
    </Load><Link to="/community">Open community</Link>
  </main>
}

function Profile() {
  const query=useData(base+'/profile')
  const {busy,run,error}=useAction()
  function publish(event) {
    event.preventDefault()
    const data=new FormData(event.currentTarget)
    run(()=>account(base+'/profile',{alias:data.get('alias'),body:data.get('body'),publish:data.has('publish')},'post'),
      'Community profile published.')
  }
  return <section className="paper stack">
    <h2>Public profile</h2>
    <p>Only the alias and bio you enter here are public. Your alias will appear on all your posts and comments, including older ones.</p>
    <Load query={query}>{({profile})=>profile?<div className="stack">
      <h2>{profile.alias}</h2><p className="prose-text">{profile.body}</p>
      <Link to={'/people/'+profile.id}>View public link</Link>
      <div className="group"><Remove path={base+'/'+profile.id} what="public profile"/>
        <small>Delete to unpublish or replace your profile. Posts remain under “Community member”.</small></div>
    </div>:<form className="stack" onSubmit={publish}>
      <label>Public alias<input name="alias" maxLength={50} required/></label>
      <label>Short bio<textarea name="body" maxLength={500} required/></label>
      <label className="check"><input type="checkbox" name="publish" required/>Show this profile to anyone with the link.</label>
      {error && <p role="alert">{error}</p>}
      <button className="btn" disabled={busy}>Publish profile</button>
    </form>}</Load>
  </section>
}

function Compose({parent,done}) {
  const {busy,run,error}=useAction()
  function submit(event) {
    event.preventDefault()
    const form=event.currentTarget
    const body=new FormData(form).get('body')
    run(()=>account(base+'/posts'+(parent?'/'+parent+'/comments':''),{body},'post'),
      parent?'Comment posted.':'Post shared.',()=>{form.reset();done()})
  }
  return <form className="stack" onSubmit={submit}>
    <label>{parent?'Your comment':'Start a discussion'}<textarea name="body" maxLength={2000} required
      placeholder={parent?'Add a helpful reply…':'Share a question, a lesson or a career milestone…'}/></label>
    <div className="row"><small>Visible to signed-in members</small>
      <button disabled={busy} className="btn">{parent?'Post comment':'Share post'}</button></div>
    {error && <p role="alert">{error}</p>}
  </form>
}

function Report({id,close}) {
  const {busy,run,error}=useAction()
  return <Dialog title="Report content" close={close} busy={busy}>
    <form className="stack" onSubmit={event=>{
      event.preventDefault()
      const reason=new FormData(event.currentTarget).get('reason')
      run(()=>account(base+'/'+id+'/reports',{reason},'post'),'Report submitted for review.',close)
    }}>
      <label>Reason<select name="reason"><Options items={['SPAM','HARASSMENT','MISINFORMATION','PRIVACY','OTHER']}/></select></label>
      {error && <p role="alert">{error}</p>}
      <button disabled={busy} className="btn">Send report</button>
    </form>
  </Dialog>
}

function Replies({id}) {
  const [page,go]=useState(0)
  const query=useData(base+'/posts/'+id+'/comments?page='+page)
  return <div className="stack replies">
    <Compose parent={id} done={()=>go(0)}/>
    <Load query={query}>{result=><>
      {!result.items.length && <p>No comments yet.</p>}
      {result.items.map(item=><Content key={item.id} item={item}/>)}
      <Pager result={result} go={go}/>
    </>}</Load>
  </div>
}

function Content({item:c,thread,select}) {
  const expanded=thread===c.id
  const [report,show]=useState(false)
  const {busy,run,error}=useAction()
  const post=c.kind==='POST' && !c.hidden
  return <article className="paper stack">
    <header className="group">
      <span className="monogram" aria-hidden>{c.alias?.slice(0,1).toUpperCase()||'C'}</span>
      <div>{c.profileId?<Link to={'/people/'+c.profileId}>{c.alias}</Link>:<b>Community member</b>}
        <p><small>{label(c.kind)} · {date(c.createdAt,true)}{c.mine?' · You':''}{c.hidden?' · Hidden by moderation':''}</small></p>
      </div>
    </header>
    <p className="prose-text">{c.body}</p>
    <footer className="row">
      {post && <div className="group">
        <button className="group" aria-pressed={c.liked} disabled={busy}
          onClick={()=>run(()=>account(base+'/posts/'+c.id+'/like',{},c.liked?'delete':'put'),c.liked?'Like removed.':'Post liked.')}>
          <Heart fill={c.liked?'currentColor':'none'}/>{c.liked?'Unlike':'Like'} · {c.likes}</button>
        <button className="group" aria-expanded={expanded} onClick={()=>select(expanded?null:c.id)}><MessageCircle/>Comments · {c.replies}</button>
      </div>}
      {c.mine?<Remove path={base+'/'+c.id} what={c.kind==='POST'?'post and replies':label(c.kind).toLowerCase()}/>:
        <button className="group" onClick={()=>show(true)}><Flag/>Report</button>}
    </footer>
    {error && <p role="alert">{error}</p>}
    {post && expanded && <Replies id={c.id}/>}
    {report && <Report id={c.id} close={()=>show(false)}/>}
  </article>
}

function Stream({view}) {
  const [thread,select]=useState(null)
  const [term,set]=useState('')
  const [page,go]=useState(0)
  const query=useData(pathFor(base+(view==='People'?'/people':'/posts'),{mine:view==='Mine'||undefined,q:term,page}))
  return <section className="stack">
    {view==='Feed' && <div className="paper"><Compose done={()=>{set('');go(0)}}/></div>}
    <form className="toolbar" key={term} onSubmit={e=>{e.preventDefault();set(new FormData(e.currentTarget).get('q'));go(0)}}>
      <input aria-label="Search community" name="q" defaultValue={term} maxLength={120}
        placeholder={view==='People'?'Find public profiles':'Search discussions or aliases'}/>
      <button className="btn secondary"><Search/>Search</button>
    </form>
    <Load query={query}>{result=><>
      {!result.items.length && <div className="paper"><Empty>{term?'No results. Try a different search.':
        view==='Feed'?'No discussions yet. Start one above.':view==='People'?'No public profiles yet.':'No contributions yet.'}</Empty></div>}
      {result.items.map(item=><Content key={item.id} item={item} thread={thread} select={select}/>)}
      <Pager result={result} go={go}/>
    </>}</Load>
  </section>
}

export default function Community() {
  const [params,change]=useSearchParams()
  const view=tabs.includes(params.get('view'))?params.get('view'):'Feed'
  return <main className="network">
    <Title title="Community" sub="Ask questions and share what you’ve learned."/>
    <div className="section-links"><Tabs tabs={tabs} current={view} select={view=>change({view})}/></div>
    <div className="split">
      {view==='Profile'?<Profile/>:<Stream key={view} view={view}/>}
      <aside className="paper stack guidelines">
        <h2 className="group"><ShieldCheck/>Community guidelines</h2>
        <p>Be respectful. Share your own experience and give constructive feedback.</p>
        <p>Keep résumés, contact details and private conversations out of posts. Avoid spam, impersonation and misleading job offers.</p>
        <p>Report harmful posts, replies or profiles for review. Moderators may hide content or disable accounts.</p>
        <div className="note">Posts use “Community member” until you choose a public alias. Use Mine to remove contributions, including hidden ones.</div>
      </aside>
    </div>
  </main>
}
