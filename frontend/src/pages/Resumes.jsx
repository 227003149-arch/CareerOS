import { ResumeSearch } from '../components/LocalAI'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { Download, FileText, Plus, Star } from 'lucide-react'
import { Load, Dialog, Title, Pager, Empty, Remove, Progress } from '../components/UI'
import { useData, useAction } from '../context/Workspace'
import { account, downloadResume, InputError } from '../services/account'
import { date, pathFor } from '../utils/workspace'

function Upload({doc,close,usage}) {
  const {run,busy,error}=useAction()
  const rename=doc.mode==='Rename'
  function save(event) {
    event.preventDefault()
    const data=new FormData(event.currentTarget)
    run(()=>{
      if(rename) return account('/resumes/'+doc.id,{name:data.get('name')},'patch')
      const file=data.get('file')
      if(file.size>2097152 || file.type!=='application/pdf') throw new InputError('Choose a PDF up to 2 MiB.')
      if(doc.seriesId) data.set('seriesId',doc.seriesId)
      return account('/resumes',data,'post')
    },'Résumé saved.',close)
  }
  return <Dialog title={doc.mode} close={close} busy={busy}>
    <form className="stack" onSubmit={save}>
      <label>Résumé name<input name="name" defaultValue={doc.name} maxLength={120} required/></label>
      {!rename && <>
        <label>PDF · up to 2 MiB and 25 pages<input required type="file" name="file" accept=".pdf,application/pdf"/></label>
        <label className="check"><input type="checkbox" name="makeDefault" value="true"/>Use as default</label>
        {usage.data?.cloudStorage && <label className="check">
          <input type="checkbox" name="storageConsent" value="true" required/>
          I agree to store this PDF in private Supabase Storage in Mumbai. Use a sample document only.
        </label>}
      </>}
      {error && <p role="alert">{error}</p>}
      <button className="btn" disabled={busy || (!rename && !usage.data)}>Save résumé</button>
    </form>
  </Dialog>
}

function Extract({id,close}) {
  const query=useData('/resumes/'+id+'/text')
  return <Dialog title="Extracted text" close={close}><Load query={query}>{doc=>
    <p className="whitespace-pre-wrap">{doc.text || 'No selectable text found.'}</p>}</Load></Dialog>
}

export default function Resumes() {
  const [params,write]=useSearchParams()
  const [doc,edit]=useState()
  const {run,error,busy}=useAction()
  const seriesId=params.get('seriesId')
  const query=useData(pathFor('/resumes',{seriesId,page:params.get('page'),size:9}))
  const usage=useData('/resumes/usage')
  function close(){edit(null)}
  return <>
    <Title title="Résumés" sub={usage.data?.cloudStorage ? 'Private Supabase storage · Use sample documents only.' : 'Private files · Use sample documents only.'}>
      <button className="btn" onClick={()=>edit({mode:'Upload résumé',seriesId})}><Plus/>Upload résumé</button>
    </Title>
    <Load query={usage}>{u=><div className="paper toolbar">
      {(u.usedBytes/1048576).toFixed(2)} of {u.quotaBytes/1048576} MiB used
      <Progress value={Math.round(100*u.usedBytes/u.quotaBytes)||0}/>
      {seriesId && <Link to="/resumes">All résumés</Link>}
    </div>}</Load>
    {error && <p role="alert">{error}</p>}
    <Load query={query}>{result=><>
      <div className="tiles">{result.items.map(item=>{
        const path='/resumes/'+item.id
        return <article className="unit paper" key={item.id}>
          <div className="row"><FileText/>{item.isDefault?<b className="group"><Star/>Default</b>:
            <button disabled={busy} onClick={()=>run(()=>account(path+'/default',{},'put'),'Default updated.')}>Set default</button>}</div>
          <h2>{item.name}</h2>
          <small>Version {item.version} · {Math.ceil(item.sizeBytes/1024)} KB · {date(item.createdAt,true)}</small>
          <div className="group"><Link to={'/resumes?seriesId='+item.seriesId}>Versions</Link>
            {['Rename','New version','View text','Local search'].map(mode=><button key={mode} onClick={()=>edit({...item,mode})}>{mode}</button>)}</div>
          <div className="tools row">
            <button className="group" disabled={busy} onClick={()=>run(()=>downloadResume(item.id,item.name))}><Download/> Download</button>
            <Remove path={path} what={item.name+' v'+item.version+' and detach it from linked applications'} done={()=>write({})}/>
          </div>
        </article>
      })}</div>
      {!result.items.length && <Empty>No résumés found.</Empty>}
      <Pager result={result} go={page=>write({...Object.fromEntries(params),page})}/>
    </>}</Load>
    {doc && (doc.mode==='Local search'?<ResumeSearch doc={doc} close={close}/>:doc.mode==='View text'?<Extract id={doc.id} close={close}/>:<Upload doc={doc} close={close} usage={usage}/>)}
  </>
}
