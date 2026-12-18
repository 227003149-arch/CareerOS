import { Link } from 'react-router-dom'
import { Progress } from './UI'

function Words({title,items}) {
  return <div><h3>{title}</h3>
    {items.length ? <div className="chips">{items.map(item=><span key={item}>{item}</span>)}</div> : <p>None detected</p>}
  </div>
}

function Advice({text,title="Local AI suggestion"}) {
  return text && <div className="coach-advice"><h3>{title}</h3><p>{text}</p>
    <small>Check the wording against your evidence. AI can make mistakes.</small></div>
}

function Report({body,kind}) {
  const {review:r,match:m,tracked}=body
  return <>
    {kind==='ATS' && <div className="coach-advice">
      <h2>Estimated compatibility · {m.score}%</h2>
      <p>Internal estimate only. Employers use different systems.</p>
      <details><summary>How this score works</summary>
        <p>70% skill coverage ({m.matched.length}/{m.mentioned.length}) and 30% keyword coverage ({m.covered.length}/{m.keywords.length}), rounded to the nearest percent. A single available component gets full weight. Keywords use up to 30 distinct longer words.</p>
      </details>
    </div>}
    <div><h3>Résumé evidence</h3><blockquote>{r.excerpt}</blockquote></div>
    {kind==='REVIEW' && <>
      <Words title="Skills mentioned" items={r.skills}/>
      <Words title="Section labels not found" items={r.missingSections}/>
      <div><h3>Strengths</h3>{r.strengths.length ? r.strengths.map(s=><p key={s}>{s}</p>) : <p>More evidence is needed.</p>}</div>
      <div><h3>Areas to improve</h3>{r.weaknesses.map(s=><p key={s}>{s}</p>)}<p>{r.action}</p></div>
      <div><h3>Formatting and clarity</h3><p>{r.formatting}</p><p>{r.clarity}</p></div>
    </>}
    {m && <>
      {body.jobExcerpt && <div><h3>Job description excerpt</h3><blockquote>{body.jobExcerpt}</blockquote></div>}
      <Words title="Skills mentioned in the job" items={m.mentioned}/>
      <Words title="Detected requirement language" items={m.explicitlyRequired}/>
      <small>Check the job wording. A mention may be optional. Matching checks literal terms from a limited vocabulary.</small>
      {kind==='GAPS' && <Words title="Skills from your workspace" items={tracked}/>}
      <Words title="Matching skills" items={m.matched}/>
      <Words title="Missing evidence" items={m.missing}/>
      <div><h3>Relevant résumé passage</h3><p>{m.experience}</p></div>
      {kind==='ATS' && <>
        <Words title="Covered keywords" items={m.covered}/>
        <Words title="Uncovered keywords" items={m.keywords.filter(k=>!m.covered.includes(k))}/>
        <p>Connect matched skills to specific work you can verify. Add a missing term only when it describes your experience.</p>
      </>}
      {kind==='GAPS' && <>
        <h3>Learning priorities · required mentions first</h3>
        {m.priorities.map((p,i)=><div key={p.topic}>
          <h3>{i+1}. {p.topic} · {p.difficulty}</h3><p>{p.action}</p>
          <a href={p.resource} target="_blank" rel="noreferrer">Learning resource ↗</a>
        </div>)}
        {m.missing.length>0 && <Link className="btn" to="/coach/PLAN" state={{topics:m.missing.slice(0,8).join(', ')}}>Plan these topics</Link>}
      </>}
    </>}
    <Advice text={body.guidance} title={kind==='REVIEW'?'Résumé summary and clarity advice · Local AI':undefined}/>
  </>
}

function Session({body,send,busy}) {
  const done=body.finalScore!=null
  return <>
    <small>{body.role} · {body.subject} · {body.level}</small>
    {done && <><h2>Final report · {body.finalScore}%</h2>
      <Words title="Review these concepts" items={body.gaps}/>
    </>}
    <p>Scores measure coverage of reference terms and accepted synonyms. Review the explanation to check accuracy.</p>
    {body.results.map((r,i)=><details key={i} open={i===body.results.length-1}>
      <summary>Answer {i+1} · {r.score}%</summary>
      <div className="stack">
        <b>{r.question}</b><p>{r.answer}</p>
        <div><h3>Expected answer</h3><p>{r.expected}</p></div>
        <Words title="Terms to revisit" items={r.gaps}/>
        <Advice text={r.feedback}/>
      </div>
    </details>)}
    {!done && <form className="stack" key={body.results.length} onSubmit={send}>
      <h3>Question {body.results.length+1} of {body.count}</h3>
      <p className="question">{body.question}</p>
      <label>Your answer<textarea required name="answer" maxLength={1800}/></label>
      <button className="btn" disabled={busy}>Submit answer</button>
    </form>}
  </>
}

function Plan({body,mark,edit,busy}) {
  const count=body.steps.filter(step=>step.completed).length
  const hours=body.steps.reduce((n,s)=>n+s.hours,0)
  return <>
    <div className="row"><h2>{body.role}</h2>
      <button className="btn secondary" disabled={busy} onClick={edit}>Update plan</button></div>
    <p>{body.goal} · {body.experience}</p>
    <div><b>About {Math.ceil(hours/body.weeklyHours)} weeks · {body.weeklyHours} hours per week</b>
      <p>{count} of {body.steps.length} milestones complete</p>
      <Progress value={Math.round(count*100/body.steps.length)}/>
    </div>
    <Advice text={body.guidance}/>
    {body.steps.map((s,i)=><div key={i} className="milestone">
      <label className="check"><input type="checkbox" checked={s.completed} disabled={busy}
        onChange={()=>mark(i,!s.completed)}/>{s.phase} · {s.topic}</label>
      <p>{s.milestone}</p><small>{s.hours} hours · </small>
      <a href={s.resource} target="_blank" rel="noreferrer">Learning resource ↗</a>
    </div>)}
  </>
}

export default function CoachResults({kind,entry,send,busy,edit,mark}) {
  const body=entry.body
  if (kind==='PLAN') return <Plan {...{body,edit,busy,mark}}/>
  if (kind==='PRACTICE') return <Session {...{body,send,busy}}/>
  if (kind==='CHAT') return body.turns.map((turn,i)=><div key={i} className="stack">
    <h3 className="question">{turn.question}</h3><p>{turn.answer}</p>
    {turn.citations.map((c,n)=><blockquote key={n}><b>{c.source}</b><p>{c.excerpt}</p></blockquote>)}
  </div>)
  return <Report body={body} kind={kind}/>
}
