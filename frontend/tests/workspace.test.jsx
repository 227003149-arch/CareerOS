import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'
import Jobs from '../src/pages/Jobs'
import Community, { PublicProfile } from '../src/pages/Community'
import Admin from '../src/pages/Admin'
import { publicProfile } from '../src/services/account'
import Coach from '../src/pages/Coach'
import Shell from '../src/layouts/Shell'
import Dashboard from '../src/pages/Dashboard'
import { Applications, ApplicationPage } from '../src/pages/Applications'
import Trackers from '../src/pages/Trackers'
import Resumes from '../src/pages/Resumes'
import { Inbox, Settings } from '../src/pages/Inbox'
import Public from '../src/pages/Public'
import { account, submit, downloadResume } from '../src/services/account'
import { allPages, monthRange, localTime } from '../src/utils/workspace'

vi.mock('../src/services/account',async original=>({
  ...await original(), publicProfile:vi.fn(), account:vi.fn(),submit:vi.fn(),downloadResume:vi.fn(),
}))

const job={id:'a',company:'Studio',jobTitle:'Engineer',status:'SAVED',resumeId:'r',deadline:'2030-09-08'}
const doc={id:'r',name:'Design',version:2,seriesId:'s',sizeBytes:1024}
const totals={total:4,completed:2,averageProgress:50}
const list=(...items)=>({items,page:0,totalPages:1,totalElements:items.length})
const change=(name,value)=>fireEvent.change(screen.getByLabelText(name),{target:{value}})
const click=name=>fireEvent.click(screen.getByRole('button',{name}))
const see=name=>screen.findByText(name)
const sent=(...args)=>waitFor(()=>expect(account).toHaveBeenCalledWith(...args))
let data
function show(element,path='/',route=path.split('?')[0]) {
  render(<MemoryRouter initialEntries={[path]}><Routes>
    <Route element={<Shell/>}><Route path={route} element={element}/></Route>
    <Route path="/login" element={<p>Sign in</p>}/>
    <Route path="/applications/a" element={<p>Saved application</p>}/>
  </Routes></MemoryRouter>)
}
beforeEach(()=>{
  window.scrollTo=vi.fn()
  HTMLDialogElement.prototype.showModal=function(){this.open=true}
  HTMLDialogElement.prototype.close=function(){this.open=false}
  data={
    '/ai/settings':{localConsent:false,vectorAvailable:false,requestsToday:0,dailyLimit:20,reservedTokens:0,tokenLimit:65536,perMinute:5},
    '/me':{profile:{fullName:'Avery Lee'}},
    '/jobs':{results:list()},
    '/applications':{results:list(job)},
    '/applications/a':job,'/applications/a/history':list({id:'h',status:'SAVED'}),
    '/resumes':list(doc),'/resumes/r':doc,'/resumes/r/text':{text:'Synthetic PDF'},
    '/resumes/usage':{usedBytes:1024,quotaBytes:1048576},
  }
  account.mockImplementation(async (path,body,method)=>{
    if(method) return {id:'a'}
    const key=path.split('?')[0]
    if(!(key in data)) throw Error('Unexpected request '+key)
    return data[key]
  })
})
afterEach(()=>{
  cleanup()
  vi.resetAllMocks()
  vi.restoreAllMocks()
  localStorage.clear()
  delete document.documentElement.dataset.theme
})

it('keeps private content hidden until identity loads, retries and signs out',async ()=>{
  account.mockRejectedValueOnce(new Error())
  show(<p>Private</p>)
  expect(screen.queryByText('Private')).toBeNull()
  await see('Try again')
  click('Try again')
  await see('Private')
  click('Open menu')
  click('Close menu')
  click('Toggle dark mode')
  expect(localStorage.getItem('careeros-theme')).toBe('dark')
  fireEvent.click(screen.getByLabelText('Account menu'))
  click('Sign out')
  await see('Sign in')
  expect(submit).toHaveBeenCalledWith('/auth/logout')
})

it('sends an expired session back to login',async ()=>{
  account.mockRejectedValueOnce({response:{status:401}})
  show(<p>Private</p>)
  await see('Sign in')
  expect(screen.queryByText('Private')).toBeNull()
})

it('uses dashboard totals and links to the source application',async ()=>{
  data['/dashboard']={skills:totals,goals:totals,byStatus:{SAVED:4},totalApplications:4,
    upcomingInterviews:[{id:'i',company:'Studio',round:'Phone'}],
    applicationActivity:[],recentActivity:[{category:'APPLICATION',sourceId:'a',title:'New role'}],upcomingDeadlines:[]}
  show(<Dashboard/>)
  await see('Welcome, Avery')
  expect(screen.getByText('New role').closest('a').pathname).toBe('/applications/a')
  await see('Studio · Phone')
  await see('Skills · 2 of 4 complete')
  await see('No upcoming deadlines.')
})

it('encodes search, sorts and pages results and changes the stage',async ()=>{
  data['/applications'].results.totalPages=2
  show(<Applications/>)
  await see('Engineer')
  change('Search jobs or companies','C++')
  click('Search')
  await sent(expect.stringContaining('q=C%2B%2B'))
  change('Filter by stage','SAVED')
  change('Sort applications','company')
  click('Descending')
  await see('Engineer')
  click('Next page')
  await sent(expect.stringMatching(/page=1.*status=SAVED.*sort=company.*direction=ASC/))
  await see('Engineer')
  click('Previous page')
  await see('Engineer')
  change('Stage for Studio','APPLIED')
  await sent('/applications/a/status',{status:'APPLIED'},'patch')
  await see('Stage updated.')
  click('Board')
  await sent(expect.stringContaining('status=WITHDRAWN'))
  await waitFor(()=>expect(screen.getAllByText('Engineer')).toHaveLength(7))
})

it('links application history and résumé versions, asks before cascade deletion',async ()=>{
  show(<ApplicationPage mode="details"/>,'/applications/b','/applications/:id')
  data['/applications/b']=job
  data['/applications/b/history']=data['/applications/a/history']
  expect((await see('Design · v2')).closest('a').search).toBe('?seriesId=s')
  await see('Stage history')
  vi.spyOn(window,'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  click(/Delete Studio/)
  expect(account).not.toHaveBeenCalledWith('/applications/b',{},'delete')
  click(/Delete Studio/)
  await sent('/applications/b',{},'delete')
})

it('creates an application using the default document and navigates to its detail',async ()=>{
  data['/resumes']=list({...doc,isDefault:true})
  show(<ApplicationPage mode="new"/>)
  await see('Design · v2')
  change('Company','  Studio ')
  change('Job title','Engineer')
  click('Save application')
  await sent('/applications',expect.objectContaining({company:'Studio',resumeId:'r',notes:null}),'post')
  await see('Saved application')
})

it('normalizes skill lists, percentages and blanks, and preserves inputs after failed save',async ()=>{
  data['/skills']=list({id:'k',name:'Java',category:'Code',progress:1,status:'IN_PROGRESS',proficiency:'BEGINNER',requiredFor:[],resources:[]})
  show(<Trackers kind="skills"/>)
  await see('Java')
  change('Required role','Developer')
  click('Filter')
  await sent(expect.stringContaining('role=Developer'))
  await see('Java')
  click('Edit')
  change('Roles (comma-separated)','Developer, , Analyst')
  change('Resources (one HTTPS link per line)','https://example.invalid\n')
  change('Progress (%)','70')
  account.mockRejectedValueOnce({response:{status:404}})
  click('Save skill')
  await see('This item is no longer available.')
  expect(screen.getByLabelText('Progress (%)').value).toBe('70')
  click('Save skill')
  await sent('/skills/k',expect.objectContaining({requiredFor:['Developer','Analyst'],resources:['https://example.invalid'],progress:70,targetDate:null}),'put')
  await see('Changes saved.')
})

it('updates individual checkpoints and submits the edited milestone list',async ()=>{
  data['/goals']=list({id:'g',title:'Course',priority:'HIGH',progress:0,milestones:[{id:'m',title:'Read',completed:false}]})
  show(<Trackers kind="goals"/>)
  await see('Course')
  fireEvent.click(screen.getByLabelText('Read'))
  await sent('/goals/g/milestones/m',{completed:true},'patch')
  await see('Course')
  click('Edit')
  change('Category','Study')
  click('Add milestone')
  change('Milestone 2','Practice')
  fireEvent.click(screen.getByLabelText('Complete milestone 2'))
  click('Remove milestone 1')
  click('Save goal')
  await sent('/goals/g',expect.objectContaining({milestones:[{title:'Practice',completed:true}]}),'put')
  await see('Changes saved.')
  change('Goal status','false')
  await sent(expect.stringContaining('completed=false'))
})

it('uses browser-local times and walks calendar months',async ()=>{
  const start=localTime(new Date()).slice(0,7)+'-10T11:30'
  data['/interviews']=list({id:'i',company:'Studio',round:'Design',type:'Phone',status:'SCHEDULED',startsAt:new Date(start).toISOString(),applicationId:'a'})
  show(<Trackers kind="interviews"/>)
  await see('Studio · Design')
  click('Upcoming')
  await sent(expect.stringContaining('upcoming=true'))
  click('Calendar')
  await see('11:30 Studio')
  click('Next month')
  click('Previous month')
  await see('11:30 Studio')
  click('11:30 Studio')
  await see('Studio · Engineer')
  click('Save interview')
  await sent('/interviews/i',expect.objectContaining({startsAt:new Date(start).toISOString(),reminderMinutes:null,applicationId:'a'}),'put')
  await see('Changes saved.')
  expect(monthRange('2028-02').count).toBe(29)
})

it('renames, selects, reads and downloads a specific résumé version',async ()=>{
  show(<Resumes/>)
  await see('Design')
  click('Rename')
  change('Résumé name','Product')
  click('Save résumé')
  await sent('/resumes/r',{name:'Product'},'patch')
  await see('Design')
  click('Set default')
  await sent('/resumes/r/default',{},'put')
  await see('Design')
  click('View text')
  await see('Synthetic PDF')
  click('Close')
  click('Download')
  expect(downloadResume).toHaveBeenCalledWith('r','Design')
  click('New version')
  fireEvent.submit(screen.getByLabelText('Résumé name').form)
  await see('Choose a PDF up to 2 MiB.')
})

it('switches inbox filters and marks one or all messages read',async ()=>{
  data['/notifications']={unread:1,results:list({id:'n',category:'ACCOUNT',message:'New event'})}
  show(<Inbox/>)
  await see('New event')
  click('Unread')
  await sent(expect.stringContaining('unreadOnly=true'))
  await see('New event')
  click('Mark read')
  await sent('/notifications/n',{read:true},'patch')
  await see('New event')
  click(/Mark all/)
  await sent('/notifications/read-all',{},'post')
  await see('Inbox cleared.')
})

it('sends unchecked settings as explicit false values',async ()=>{
  data['/notifications/preferences']={goals:true,timeZone:'UTC'}
  show(<Settings/>)
  await see('Goal deadlines')
  fireEvent.click(screen.getByLabelText('Goal deadlines'))
  click('Save preferences')
  await sent('/notifications/preferences',{timeZone:'UTC',goals:false,learning:false,interviews:false,applications:false,accountEvents:false,recommendations:false,community:false},'put')
  await see('Preferences saved.')
})

it('loads every linked record page and stops if the screen unmounts',async ()=>{
  account.mockResolvedValueOnce({results:{totalPages:2,items:[1]}}).mockResolvedValueOnce(list(2))
  expect(await allPages('/applications',()=>true)).toEqual([1,2])
  expect(await allPages('/applications',()=>false)).toEqual([])
  expect(account).toHaveBeenCalledTimes(2)
})

it('offers local feedback from the public landing page',()=>{
  render(<MemoryRouter><Public/></MemoryRouter>)
  click('Feedback')
  expect(screen.getByRole('dialog').open).toBe(true)
  expect(screen.getByLabelText('Your feedback').required).toBe(true)
})

it('does not save an interview without an available application',async ()=>{
  data['/applications']={results:list()}
  data['/interviews']=list()
  show(<Trackers kind="interviews"/>)
  await see('No interviews here yet.')
  click('Add interview')
  await see('Add an application before scheduling an interview')
  fireEvent.submit(screen.getByLabelText('Round').form)
  await see('Wait for linked records to load or add a missing application.')
  expect(account.mock.calls.every(([, ,method])=>!method)).toBe(true)
  click('Cancel')
  click('Calendar')
  await see('No interviews this month.')
})

it('renders the default version and handles empty extracted text',async ()=>{
  data['/resumes']=list({...doc,isDefault:true})
  data['/resumes/r/text']={text:''}
  show(<Resumes/>,'/resumes?seriesId=s')
  await see('Default')
  await see('All résumés')
  click('View text')
  await see('No selectable text found.')
})

it('lets a user mark a previously read message unread',async ()=>{
  data['/notifications']={unread:0,results:list({id:'n',category:'ACCOUNT',message:'Seen',readAt:'2026-01-02T10:00Z'})}
  show(<Inbox/>)
  await see('Seen')
  expect(screen.getByRole('button',{name:/Mark all/}).disabled).toBe(true)
  click('Mark unread')
  await sent('/notifications/n',{read:false},'patch')
  await see('Notification updated.')
})

it('leaves a private form when its session expires during a write',async ()=>{
  data['/goals']=list()
  show(<Trackers kind="goals"/>)
  await see('No goals here yet.')
  click('Add goal')
  change('Goal title','Study')
  change('Category','Code')
  account.mockRejectedValueOnce({response:{status:401}})
  click('Save goal')
  await see('Sign in')
  expect(screen.queryByLabelText('Goal title')).toBeNull()
})

it('displays empty activity and deadlines with a new dashboard',async ()=>{
  data['/dashboard']={skills:totals,goals:totals,byStatus:{},totalApplications:0,
    upcomingInterviews:[],applicationActivity:[],recentActivity:[],upcomingDeadlines:[]}
  show(<Dashboard/>)
  await see('No interviews scheduled.')
  await see('Your updates will appear here.')
})

it.each(['privacy','terms','missing','unauthorized'])('provides navigation on %s',page=>{
  render(<MemoryRouter><Public page={page}/></MemoryRouter>)
  const path=page==='unauthorized'?'/dashboard':'/'
  expect(screen.getByRole('link',{name:path==='/'?'Back home':'Dashboard'}).pathname).toBe(path)
})

it('rejects an encoded path segment before requesting a private record',async ()=>{
  show(<ApplicationPage mode="details"/>,'/applications/invalid%2Fpath','/applications/:id')
  await see('Invalid application address.')
  expect(account.mock.calls).toEqual([['/me']])
})

it('stores only local consent and requires confirmation before erasing indexes',async ()=>{
  data['/notifications/preferences']={timeZone:'UTC'}
  show(<Settings/>)
  await see('Local processing off')
  expect(screen.getByText(/Vector storage is unavailable/)).toBeTruthy()
  data['/ai/settings']={...data['/ai/settings'],localConsent:true,vectorAvailable:true}
  click('Allow local processing')
  await sent('/ai/settings',{localConsent:true},'put')
  await see('Search a résumé')
  vi.spyOn(window,'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  click('Revoke consent')
  expect(account).not.toHaveBeenCalledWith('/ai/settings',{localConsent:false},'put')
  click('Revoke consent')
  await sent('/ai/settings',{localConsent:false},'put')
  await see('Consent revoked and indexes removed.')
})

it('blocks indexing when consent is missing',async ()=>{
  data['/ai/settings'].vectorAvailable=true
  show(<Resumes/>)
  await see('Design')
  click('Local search')
  await see('Review AI settings')
  expect(screen.queryByText('Index this version')).toBeNull()
})

it('searches a single version, renders literal text and clears stale matches after failures',async ()=>{
  data['/ai/settings']={...data['/ai/settings'],localConsent:true,vectorAvailable:true}
  show(<Resumes/>)
  await see('Design')
  click('Local search')
  await see('Index this version')
  click('Index this version')
  await sent('/ai/resumes/r/index',{},'post')
  await see('Ready to search.')
  change('Search this version','Java')
  account.mockResolvedValueOnce([{ordinal:0,excerpt:'<b>Java</b>'}])
  click('Find passages')
  await sent('/ai/resumes/r/search',{query:'Java'},'post')
  await see('<b>Java</b>')
  account.mockRejectedValueOnce({response:{status:429,data:{detail:'Daily AI limit reached.'}}})
  click('Find passages')
  await see('Daily AI limit reached.')
  expect(screen.queryByText('<b>Java</b>')).toBeNull()
  account.mockResolvedValueOnce([])
  click('Find passages')
  await see('No matching passages.')
  vi.spyOn(window,'confirm').mockReturnValueOnce(true)
  click('Remove index')
  await sent('/ai/resumes/r/index',{},'delete')
  await see('Index removed.')
})

function coach(kind,settings={}) {
  data['/ai/settings']={localConsent:true,vectorAvailable:true,generationAvailable:true,...settings}
  data['/ai/coach/'+kind]=list()
  show(<Coach/>,'/coach/'+kind,'/coach/:tool')
}

it('keeps coaching inputs private until consent',async ()=>{
  coach('PRACTICE',{localConsent:false})
  await see('Review consent')
  expect(screen.queryByLabelText('Target role')).toBeNull()
  expect(account).not.toHaveBeenCalledWith('/ai/coach/PRACTICE?page=0')
})

it.each(['REVIEW','ATS','GAPS'])('saves a %s report with evidence and labels generated advice',async kind=>{
  coach(kind)
  await see('Design · v2')
  if(kind!=='REVIEW') change('Job description','Java and SQL required')
  const review={excerpt:'Portfolio evidence',skills:['Java'],missingSections:['Projects'],strengths:['Tools listed'],
    weaknesses:['No results'],action:'Add an example',formatting:'Check layout',clarity:'Check tense'}
  const match={score:50,matched:['Java'],mentioned:['SQL','Java'],explicitlyRequired:['SQL'],missing:['SQL'],
    keywords:['Java','SQL'],covered:['Java'],experience:'Java project',
    priorities:[{topic:'SQL',difficulty:'Intermediate',action:'Build a query',resource:'https://example.invalid'}]}
  account.mockResolvedValueOnce({id:'report',body:{review,match:kind==='REVIEW'?null:match,tracked:['Java'],guidance:'<b>Try this</b>'}})
  click({REVIEW:'Review résumé',ATS:'Estimate compatibility',GAPS:'Find gaps'}[kind])
  await sent('/ai/coach/analysis/'+kind,expect.objectContaining({resumeId:'r'}),'post')
  await see('Portfolio evidence')
  await see('<b>Try this</b>')
  if(kind==='ATS') await see('Estimated compatibility · 50%')
  if(kind==='GAPS') expect(screen.getByText('Plan these topics').pathname).toBe('/coach/PLAN')
  click('New')
  await see('Design · v2')
})

it('reports stale practice submissions and keeps the answer editable',async ()=>{
  coach('PRACTICE')
  await see('No saved work yet.')
  change('Target role','Engineer')
  change('Technical subject or focus','Frontend')
  const body={role:'Engineer',subject:'Frontend',level:'BEGINNER',count:1,question:'Define closure',results:[]}
  account.mockResolvedValueOnce({id:'session',revision:0,body})
  click('Start interview')
  await see('Define closure')
  change('Your answer','Function')
  account.mockRejectedValueOnce({response:{status:409,data:{detail:'Please reopen.'}}})
  click('Submit answer')
  await see('Please reopen.')
  expect(screen.getByLabelText('Your answer').value).toBe('Function')
  account.mockResolvedValueOnce({id:'session',body:{...body,finalScore:33,gaps:['scope'],results:[
    {score:33,question:'Define closure',answer:'Function',gaps:['scope'],expected:'Lexical scope',feedback:'Provide an example'}]}})
  click('Submit answer')
  await sent('/ai/coach/practice/session/answer',{revision:0,answer:'Function'},'post')
  await see('Final report · 33%')
  await see('Lexical scope')
})

it('tracks, reopens and regenerates roadmap milestones with revision checks',async ()=>{
  const body={role:'Engineer',experience:'Beginner',weeklyHours:4,goal:'Learn SQL',
    steps:[{phase:'Explore',topic:'SQL',resource:'https://example.invalid',hours:4,milestone:'Build a query',completed:false}]}
  const entry={title:'Study path',id:'p',revision:0,body}
  coach('PLAN')
  data['/ai/coach/PLAN']=list(entry)
  data['/ai/coach/PLAN/p']=entry
  await see('Study path')
  click(/^Study path/)
  await see('Build a query')
  account.mockResolvedValueOnce({...entry,revision:1,body:{...body,steps:[{...body.steps[0],completed:true}]}})
  fireEvent.click(screen.getByRole('checkbox'))
  await sent('/ai/coach/roadmaps/p',{step:0,completed:true,revision:0},'patch')
  await see('1 of 1 milestones complete')
  click('Update plan')
  change('Career goal','Study databases')
  vi.spyOn(window,'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  click('Regenerate roadmap')
  expect(account).not.toHaveBeenCalledWith('/ai/coach/roadmaps',expect.anything(),'post')
  account.mockResolvedValueOnce(entry)
  click('Regenerate roadmap')
  await sent('/ai/coach/roadmaps',expect.objectContaining({goal:'Study databases',replaceId:'p',revision:1}),'post')
  await see('Build a query')
})

it('cites the retrieved passage and sends follow-ups to the same chat',async ()=>{
  coach('CHAT')
  await see('Workspace only')
  const reply={question:'My tools?',answer:'Check this entry',citations:[{source:'Skill',excerpt:'Java'}]}
  account.mockResolvedValueOnce({id:'t',revision:0,body:{turns:[reply]}})
  change('Question','My tools?')
  click('Ask assistant')
  await see('Check this entry')
  await see('Java')
  change('Question','Which ones?')
  account.mockResolvedValueOnce({id:'t',revision:1,body:{turns:[reply,{question:'Which ones?',answer:'More detail',citations:[]}]}})
  click('Ask assistant')
  await sent('/ai/coach/chat',{question:'Which ones?',threadId:'t',revision:0},'post')
  await see('More detail')
})

it('explains why chat is unavailable on native PostgreSQL',async ()=>{
  coach('CHAT',{vectorAvailable:false,generationAvailable:false})
  await see(/Chat requires the pgvector profile/)
  expect(screen.queryByLabelText('Question')).toBeNull()
})

const listing={job:{id:'j',company:'Synthetic studio',title:'Web developer',description:'Work on Java',
  location:'Pune',experience:'Junior',remote:true,imported:true,url:'https://example.invalid/job',available:true},
  score:35,reasons:['Skills +35 · Java']}
const post={id:'p',kind:'POST',body:'Share a study tip',alias:'Learner',profileId:'m',replies:0,likes:0}

it('imports a private job and preserves input when an import fails',async ()=>{
  data['/jobs']={results:list()}
  show(<Jobs/>,'/jobs')
  await see(/No jobs found/)
  click('Import job')
  change('Official job URL','https://example.invalid/job')
  change('Company','Synthetic studio')
  change('Job title','Web developer')
  change('Job description','Work on Java')
  fireEvent.click(screen.getByLabelText('Remote role'))
  account.mockRejectedValueOnce({response:{status:409,data:{detail:'Duplicate listing'}}})
  click('Import privately')
  await see('Duplicate listing')
  expect(screen.getByLabelText('Company').value).toBe('Synthetic studio')
  click('Import privately')
  await sent('/jobs',{company:'Synthetic studio',title:'Web developer',url:'https://example.invalid/job',
    location:'',experience:'',description:'Work on Java',remote:true},'post')
  await see('Job imported privately.')
})

it('filters the shared batch locally, handles cooldown and saves a bookmark',async ()=>{
  data['/jobs']={results:list(listing),feed:{refreshedAt:'2026-01-01T12:00:00Z',nextRequest:'2099-01-01T12:00:00Z'}}
  show(<Jobs/>)
  await see('Web developer')
  change('Role','developer')
  change('Workplace','true')
  click('Search')
  await sent('/jobs?view=ALL&role=developer&remote=true&page=0')
  await see('Web developer')
  click('Clear')
  click('Saved only')
  await sent('/jobs?view=SAVED&page=0')
  await see('Web developer')
  account.mockRejectedValueOnce({response:{status:429,data:{detail:'Feed cooldown'}}})
  click('Refresh Jobicy')
  await see('Feed cooldown')
  click('Refresh Jobicy')
  await see('Jobicy feed refreshed.')
  await see('Web developer')
  click('Save job')
  await sent('/jobs/j/saved',{},'put')
})

it('explains a recommendation on demand and tracks it as saved',async ()=>{
  data['/ai/settings']={localConsent:true,generationAvailable:true}
  data['/jobs']={results:list({...listing,job:{...listing.job,saved:true,imported:false}})}
  show(<Jobs recommendations/>)
  await see('Skills +35 · Java')
  click('Job details')
  await see('Explain with local AI')
  account.mockResolvedValueOnce({advice:'Review Java requirements.'})
  click('Explain with local AI')
  await see('Review Java requirements.')
  click('Track application')
  await see('Saved application')
  await sent('/jobs/j/track',{},'post')
})

it('keeps expired listings out of the tracking action and allows removal',async ()=>{
  data['/jobs']={results:list({...listing,job:{...listing.job,saved:true,available:false}})}
  show(<Jobs/>)
  await see(/Unavailable in the current feed/)
  expect(screen.queryByText('Track application')).toBeNull()
  click('Unsave')
  await sent('/jobs/j/saved',{},'delete')
})

it('publishes an explicitly consented alias and loads the public card',async ()=>{
  data['/community/profile']={profile:null}
  show(<Community/>,'/community?view=Profile')
  await see('Public alias')
  change('Public alias','Learner')
  change('Short bio','Learning Java')
  fireEvent.click(screen.getByLabelText(/Show this profile/))
  data['/community/profile']={profile:{id:'m',alias:'Learner',body:'Learning Java'}}
  click('Publish profile')
  await sent('/community/profile',{alias:'Learner',body:'Learning Java',publish:true},'post')
  await see('Learning Java')
  expect(screen.getByText('View public link').getAttribute('href')).toBe('/people/m')
})

it('shows only opted-in public content and retries unavailable links',async ()=>{
  publicProfile.mockRejectedValueOnce({response:{status:404}}).mockResolvedValueOnce({alias:'Learner',body:'Learning Java'})
  render(<MemoryRouter initialEntries={['/people/m']}><Routes><Route path="/people/:id" element={<PublicProfile/>}/></Routes></MemoryRouter>)
  await see('Try again')
  click('Try again')
  await see('Learning Java')
  expect(publicProfile).toHaveBeenCalledWith('m')
  expect(account).not.toHaveBeenCalled()
})

it('posts plain text and searches discussions and people',async ()=>{
  data['/community/posts']=list()
  data['/community/people']=list({...post,kind:'PROFILE',body:'Study partner'})
  show(<Community/>)
  await see(/No discussions yet/)
  change('Start a discussion','Practice <b>Java</b>')
  data['/community/posts']=list({...post,body:'Practice <b>Java</b>',mine:true})
  click('Share post')
  await sent('/community/posts',{body:'Practice <b>Java</b>'},'post')
  await see('Practice <b>Java</b>')
  change('Search community','Java')
  click('Search')
  await sent('/community/posts?q=Java&page=0')
  click('People')
  await see('Study partner')
  click('Mine')
  await sent('/community/posts?mine=true&page=0')
})

it('submits a report, toggles likes and posts a comment',async ()=>{
  data['/community/posts']=list(post)
  data['/community/posts/p/comments']=list()
  show(<Community/>)
  await see(post.body)
  click('Report')
  change('Reason','PRIVACY')
  click('Send report')
  await sent('/community/p/reports',{reason:'PRIVACY'},'post')
  await see('Report submitted for review.')
  await see(post.body)
  data['/community/posts']=list({...post,liked:true,likes:1})
  click('Like · 0')
  await see('Unlike · 1')
  click('Unlike · 1')
  await sent('/community/posts/p/like',{},'delete')
  await see(post.body)
  click('Comments · 0')
  await see('No comments yet.')
  change('Your comment','Practice SQL')
  click('Post comment')
  await sent('/community/posts/p/comments',{body:'Practice SQL'},'post')
})

it('prevents ordinary users from requesting any admin data',async ()=>{
  render(<MemoryRouter initialEntries={['/admin']}><Routes>
    <Route element={<Shell/>}><Route path="/admin" element={<Admin/>}/></Route>
    <Route path="/unauthorized" element={<p>Denied</p>}/>
  </Routes></MemoryRouter>)
  await see('Denied')
  expect(account.mock.calls.map(([path])=>path)).toEqual(['/me'])
})

it('confirms moderation, filters accounts and reads audit events',async ()=>{
  data['/me'].role='ADMIN'
  data['/admin/overview']={accounts:9,applications:8,posts:3,pendingReports:1,attempts:4,storageBytes:22}
  data['/admin/reports']=list({...post,reason:'SPAM'})
  data['/admin/users']=list({id:'u',role:'USER',status:'ACTIVE',email:'member@example.invalid'})
  data['/admin/audit']=list({id:'t',action:'HIDE',targetId:'p',actorId:'u'})
  vi.spyOn(window,'confirm').mockReturnValueOnce(false).mockReturnValue(true)
  show(<Admin/>)
  await see(post.body)
  click('Dismiss')
  expect(account).not.toHaveBeenCalledWith('/admin/reports/p',{decision:'DISMISS'},'patch')
  click('Hide')
  await sent('/admin/reports/p',{decision:'HIDE'},'patch')
  await see('Action recorded.')
  click('Users')
  await see('member@example.invalid')
  change('Account status','ACTIVE')
  click('Search')
  await sent('/admin/users?status=ACTIVE&page=0')
  await see('member@example.invalid')
  click('Disable')
  await sent('/admin/users/u',{status:'DISABLED'},'patch')
  click('Audit')
  await see('Actor u · Target p')
})

it('asks for explicit cloud storage permission on upload and each new version',async ()=>{
  data['/resumes/usage'].cloudStorage=true
  show(<Resumes/>)
  await see('Design')
  for (const action of ['Upload résumé','New version']) {
    click(action)
    const consent=await screen.findByRole('checkbox',{name:/agree to store this PDF/})
    expect(consent.checked).toBe(false)
    expect(consent.required).toBe(true)
    expect(consent.name).toBe('storageConsent')
    expect(consent.checkValidity()).toBe(false)
    fireEvent.click(consent)
    expect(consent.checkValidity()).toBe(true)
    click('Close')
  }
})
