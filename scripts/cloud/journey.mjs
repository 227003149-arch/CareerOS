import {createRequire} from 'node:module'
import {readFileSync, mkdirSync} from 'node:fs'
import {samplePdf} from '../../frontend/tests/pdf.js'

const {chromium,request}=createRequire(new URL('../../frontend/package.json',import.meta.url))('@playwright/test')
const site=JSON.parse(readFileSync('.local/checks/vercel-live.json','utf8'))
const api=JSON.parse(readFileSync('.local/checks/render-live.json','utf8'))
const baseURL=site.origin
if(!/^https:\/\/careeros-[a-z0-9-]+\.vercel\.app$/.test(baseURL) ||
   !/^https:\/\/careeros-[a-z0-9-]+\.onrender\.com$/.test(api.origin) || api.sha!==site.sha) process.exit(2)
const [email,password]=readFileSync(0,'utf8').trim().split('\n')
if(!/^probe-[a-f0-9-]{36}@example\.invalid$/.test(email) || !password) process.exit(2)
const client=await request.newContext({baseURL,maxRedirects:0,timeout:30000})
let stage='health'
function check(value){if(!value) throw new Error()}
async function call(method,path,data,expected=200,multipart){
  const headers={}
  if(access) headers.Authorization='Bearer '+access
  if(method!=='GET'){
    const csrf=await client.get('/api/v1/auth/csrf')
    check(csrf.status()===200)
    const result=await csrf.json()
    check(result.token && result.localDelivery===false)
    headers['X-XSRF-TOKEN']=result.token
  }
  const response=await client.fetch('/api/v1'+path,{method,headers,data,multipart})
  if(response.status()!==expected){
    stage+=' HTTP '+response.status()
    throw new Error()
  }
  if ((expected===200 || expected===201) && (await response.body()).length) return response.json()
}
let access
try {
  stage='public HTTPS home and demo build'
  const home=await client.get('/')
  check(home.status()===200 && home.headers()['x-frame-options']==='DENY')
  const html=await home.text()
  const local=readFileSync('frontend/dist/index.html','utf8')
  const assets=[...local.matchAll(/(?:src|href)="(\/assets\/[a-zA-Z0-9_-]+\.(?:js|css))"/g)].map(m=>m[1])
  check(assets.length>=2 && assets.every(path=>html.includes(path)))
  for(const path of assets){
    const asset=await client.get(path)
    check(asset.ok() && (await asset.body()).equals(readFileSync('frontend/dist'+path)))
  }
  console.log('Public demo home, security header and entry assets match the release.')
  for(const host of [api.origin,baseURL]){
    stage=host===baseURL?'frontend health proxy':'backend health'
    const res=await client.get(host+'/actuator/health',{timeout:110000})
    check(res.status()===200 && (await res.json()).status==='UP')
    stage='anonymous restrictions and CORS'
    const denied=await client.get(host+'/api/v1/me',{headers:{Origin:'https://untrusted.invalid'}})
    check([401,403].includes(denied.status()) && !denied.headers()['access-control-allow-origin'])
    const preflight=await client.fetch(host+'/api/v1/me',{method:'OPTIONS',headers:{Origin:'https://untrusted.invalid','Access-Control-Request-Method':'GET'}})
    check(!preflight.headers()['access-control-allow-origin'])
  }
  stage='CSRF rejection'
  check((await client.post('/api/v1/auth/refresh')).status()===403)
  stage='login'
  access=(await call('POST','/auth/login',{email,password})).accessToken
  check(access)
  stage='secure session'
  const cookies=(await client.storageState()).cookies
  check(cookies.some(c=>c.name==='careeros_refresh' && c.httpOnly && c.secure && c.sameSite==='Strict'))
  check((await call('GET','/me')).profile.fullName==='Synthetic Candidate')
  await call('GET','/admin/access',null,403)
  stage='private storage consent'
  check((await call('GET','/resumes/usage')).cloudStorage===true)
  const buffer=samplePdf()
  const form={name:'Sample',file:{name:'test.pdf',mimeType:'application/pdf',buffer}}
  await call('POST','/resumes',undefined,400,form)
  stage='private PDF upload'
  const {id}=await call('POST','/resumes',undefined,201,{...form,storageConsent:'true'})
  stage='job save and retrieval'
  const job=await call('POST','/applications',{company:'Example',jobTitle:'Developer',status:'SAVED',resumeId:id},201)
  check((await call('GET','/applications/'+job.id)).resumeId===id)
  stage='PDF download'
  const {url}=await call('POST','/resumes/'+id+'/link')
  check(url.startsWith('/api/v1/resumes/'+id+'/download?'))
  const pdf=await client.get(url,{headers:{Authorization:'Bearer '+access}})
  check(pdf.ok() && (await pdf.body()).equals(buffer))
  stage='consented local embeddings'
  const settings=await call('PUT','/ai/settings',{localConsent:true})
  check(settings.vectorAvailable && !settings.generationAvailable)
  check((await call('POST','/ai/resumes/'+id+'/index')).chunks===1)
  const hits=await call('POST','/ai/resumes/'+id+'/search',{query:'career'})
  check(hits[0]?.excerpt.includes('Synthetic career profile'))
  console.log('Health, CORS, CSRF, sign-in, role isolation, consent, sample application, PDF bytes and vector search passed.')
  stage='browser launch'
  const browser=await chromium.launch({channel:'msedge',headless:true})
  try {
    const page=await browser.newPage({baseURL,viewport:{width:1360,height:900}})
    const errors=[]
    page.on('pageerror',()=>errors.push('runtime'))
    page.on('console',m=>{if(m.type()==='error' && /content security policy/i.test(m.text())) errors.push('CSP')})
    stage='public landing page and cold-start status'
    await page.goto('/')
    await page.getByText(/Access is limited to test accounts/).waitFor()
    await page.goto('/status')
    await page.getByRole('heading',{name:'Workspace online'}).waitFor({timeout:100000})
    stage='SPA login route'
    await page.goto('/login')
    check(new URL(page.url()).origin===baseURL)
    await page.getByLabel('Email',{exact:true}).fill(email)
    await page.getByLabel('Password',{exact:true}).fill(password)
    stage='browser session'
    await page.getByRole('button',{name:'Sign in',exact:true}).click()
    await page.getByText('Welcome, Synthetic',{exact:true}).waitFor()
    stage='deep link and session refresh'
    await page.goto('/resumes')
    await page.getByRole('button',{name:'Local search',exact:true}).click()
    await page.getByLabel('Search this version',{exact:true}).fill('career')
    await page.getByRole('button',{name:'Find passages',exact:true}).click()
    await page.getByText('Synthetic career profile',{exact:true}).waitFor()
    mkdirSync('backend/target/m13',{recursive:true})
    for(const width of [1360,375]){
      stage='responsive rendering '+width
      await page.setViewportSize({width,height:900})
      check(await page.evaluate(()=>document.documentElement.scrollWidth)<=width)
      await page.screenshot({path:'backend/target/m13/search-'+width+'.png'})
    }
    check(!errors.length)
    console.log('Edge login, deep link, refresh, search result and desktop/mobile layout passed.')
  } finally {await browser.close()}
  stage='logout'
  await call('POST','/auth/logout')
  await call('GET','/me',undefined,401)
  console.log('Logout invalidated the session.')
} catch {
  console.log('Live check stopped at '+stage)
  process.exitCode=1
} finally {await client.dispose()}
