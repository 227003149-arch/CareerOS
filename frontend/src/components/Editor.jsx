import { useState } from 'react'
import { Link } from 'react-router-dom'
import { X, Plus } from 'lucide-react'
import { Dialog, Load, Options } from './UI'
import { useData, useAction } from '../context/Workspace'
import { account } from '../services/account'
import { formValues, localTime, browserZone, stages } from '../utils/workspace'

export function Field({name,title,values={},type='text',items,wide,initial,required=false,...props}) {
  const input={name,required,defaultValue:values[name]??initial??'',...props}
  return <label className={wide?'wide':''}>{title}
    {items ? <select {...input}><Options items={items}/></select> :
      type==='textarea'?<textarea {...input}/>:<input type={type} {...input}/>}
  </label>
}

function JobFields({item}) {
  const documents=useData('/resumes',true)
  return <>
    <Field name="company" title="Company" values={item} required maxLength={160}/>
    <Field name="jobTitle" title="Job title" values={item} required maxLength={180}/>
    <Field name="status" title="Stage" values={item} initial="SAVED" items={stages}/>
    <Field name="source" title="Source" values={item} maxLength={120}/>
    <Field name="location" title="Location" values={item} maxLength={160}/>
    <Field name="employmentType" title="Employment type" values={item} maxLength={60}/>
    <Field name="appliedOn" title="Application date" values={item} type="date"/>
    <Field name="deadline" title="Deadline" values={item} type="date"/>
    <Field name="salary" title="Salary" values={item} maxLength={120}/>
    <Load query={documents}>{rows=><label>Résumé<select name="resumeId" defaultValue={item.id ? item.resumeId||'' : rows.find(r=>r.isDefault)?.id||''}>
      <option value="">No résumé</option>{rows.map(r=><option key={r.id} value={r.id}>{r.name} · v{r.version}</option>)}
    </select></label>}</Load>
    <Field name="jobUrl" title="Job URL" values={item} type="url" placeholder="https://" maxLength={2048} wide/>
    <Field name="description" title="Job description" values={item} type="textarea" maxLength={20000} wide/>
    <Field name="notes" title="Notes" values={item} type="textarea" maxLength={10000} wide/>
  </>
}

function InterviewFields({item}) {
  const jobs=useData('/applications',true)
  return <>
    <Load query={jobs}>{rows=>rows.length ? <label className="wide">Application<select required name="applicationId" defaultValue={item.applicationId||''}>
      <option value="">Choose an application</option>{rows.map(a=><option key={a.id} value={a.id}>{a.company} · {a.jobTitle}</option>)}
    </select></label> : <Link className="wide" to="/applications/new">Add an application before scheduling an interview</Link>}</Load>
    <Field name="startsAt" title={'Date and time · '+browserZone} type="datetime-local" required initial={item.startsAt?localTime(item.startsAt):''}/>
    <Field name="reminderMinutes" title="Reminder (minutes before)" type="number" min={1} max={10080} values={item} initial={item.id?'':60}/>
    <Field name="round" title="Round" required maxLength={100} values={item}/>
    <Field name="type" title="Interview type" placeholder="Video, phone, in person…" required maxLength={80} values={item}/>
    <Field name="status" title="Status" values={item} initial="SCHEDULED" items={['SCHEDULED','COMPLETED','CANCELLED','NO_SHOW']}/>
    <Field name="result" title="Result" values={item} maxLength={120}/>
    <Field name="meetingUrl" title="Meeting link" values={item} type="url" placeholder="https://" maxLength={2048} wide/>
    <Field name="preparationNotes" title="Preparation notes" values={item} type="textarea" wide maxLength={10000}/>
    <Field name="feedback" title="Feedback" values={item} type="textarea" wide maxLength={10000}/>
  </>
}

function SkillFields({item}) {
  return <>
    <Field name="name" title="Skill name" required values={item} maxLength={120}/>
    <Field name="category" title="Category" required values={item} maxLength={100}/>
    <Field name="proficiency" title="Proficiency" values={item} items={['BEGINNER','INTERMEDIATE','ADVANCED']} initial="BEGINNER"/>
    <Field name="progress" title="Progress (%)" type="number" required values={item} min={0} max={100} initial={0}/>
    <Field name="targetDate" title="Target date" type="date" values={item}/>
    <Field name="requiredFor" title="Roles (comma-separated)" initial={item.requiredFor?.join(', ')}/>
    <Field name="resources" title="Resources (one HTTPS link per line)" type="textarea" initial={item.resources?.join('\n')} wide/>
  </>
}

function GoalFields({item,steps,setSteps}) {
  const patch=(index,update)=>setSteps(steps.map((s,i)=>i===index?{...s,...update}:s))
  return <>
    <Field name="title" title="Goal title" required values={item} maxLength={180}/>
    <Field name="category" title="Category" required values={item} maxLength={100}/>
    <Field name="priority" title="Priority" values={item} items={['LOW','MEDIUM','HIGH']} initial="MEDIUM"/>
    <Field name="deadline" title="Deadline" type="date" values={item}/>
    {steps.length ? <p className="wide">Progress follows completed milestones.</p> :
      <Field name="progress" title="Progress (%)" type="number" min={0} max={100} values={item} initial={0}/>}
    <div className="wide stack">
      {steps.map((step,i)=><div className="group" key={i}>
        <input type="checkbox" checked={step.completed} aria-label={'Complete milestone '+(i+1)} onChange={e=>patch(i,{completed:e.target.checked})}/>
        <input aria-label={'Milestone '+(i+1)} placeholder="Milestone" maxLength={180} required value={step.title} onChange={e=>patch(i,{title:e.target.value})}/>
        <button className="icon" aria-label={'Remove milestone '+(i+1)} type="button" onClick={()=>setSteps(steps.filter((_,n)=>n!==i))}><X/></button>
      </div>)}
      <button type="button" disabled={steps.length>=50} className="btn secondary" onClick={()=>setSteps([...steps,{title:'',completed:false}])}><Plus/>Add milestone</button>
    </div>
  </>
}

const inputs={applications:JobFields,interviews:InterviewFields,skills:SkillFields,goals:GoalFields}

export default function Editor({kind,item={},close,saved,inline=false}) {
  const [steps,setSteps]=useState(()=>item.milestones?.map(({title,completed})=>({title,completed}))||[])
  const {run,busy,error}=useAction()
  const [missing,warn]=useState('')
  const single=kind.slice(0,-1)
  const Fields=inputs[kind]
  function send(event) {
    event.preventDefault()
    const form=event.currentTarget
    if ((kind==='interviews' && !form.elements.applicationId) || (kind==='applications' && !form.elements.resumeId)) {
      warn('Wait for linked records to load or add a missing application.')
      return
    }
    warn('')
    run(()=>{
      const data=formValues(form)
      if(kind==='goals') data.milestones=steps
      return item.id ? account('/'+kind+'/'+item.id,data,'put') : account('/'+kind,data,'post')
    }, 'Changes saved.',saved||close)
  }
  const form=<form onSubmit={send} className="fields">
    <Fields item={item} steps={steps} setSteps={setSteps}/>
    {(error || missing) && <p role="alert" className="wide">{error||missing}</p>}
    <div className="actions wide"><button className="btn secondary" type="button" onClick={close} disabled={busy}>Cancel</button>
      <button className="btn" disabled={busy}>{busy?'Saving…':'Save '+single}</button></div>
  </form>
  if (inline) return <section className="paper">{form}</section>
  return <Dialog title={(item.id?'Edit ':'Add ')+single} busy={busy} close={close}>{form}</Dialog>
}
