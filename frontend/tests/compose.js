// Only scripts/compose.ps1 verify may run this destructive-to-containers check.
import { spawnSync } from 'node:child_process'
import { createHash, randomUUID } from 'node:crypto'
import { env } from 'node:process'
import { fileURLToPath } from 'node:url'
import { chromium, request } from '@playwright/test'
import { samplePdf } from './pdf.js'

const project = env.COMPOSE_PROJECT_NAME
const root = fileURLToPath(new URL('../../', import.meta.url))
const baseURL = 'http://127.0.0.1:15174'
const api = '/api/v1'
const services = ['database','backend','frontend']
function check(ok, label) {
  if (!ok) throw new Error(label)
}
check(/^careeros-m10-[a-f0-9]{10}$/.test(project) && env.CAREEROS_WEB_PORT==='15174'
  && env.CAREEROS_DB_PORT==='15433' && env.DOCKER_HOST==='npipe:////./pipe/dockerDesktopLinuxEngine',
  'A dedicated local Compose verification project is required.')

function docker(...args) {
  const run = spawnSync('docker',args,{cwd:root, encoding:'utf8',timeout:300000,windowsHide:true})
  check(run.status===0,'Docker '+args[0]+' failed')
  return run.stdout.trim()
}
const compose = (...args) => docker('compose','-f','docker-compose.yml','-p',project,...args)
const exec = (service,...args) => compose('exec','-T',service,...args)
const sql = query => exec('database','psql','-XAt','-U','postgres','-d','careeros','-c',query)

function inspectStack() {
  const ids = services.map(service=>compose('ps','-q',service))
  for (const [i,service] of services.entries()) {
    const id = ids[i]
    check(/^[a-f0-9]{12,64}$/.test(id),service+' missing')
    const format = '{{.State.Health.Status}} {{.HostConfig.ReadonlyRootfs}} {{json .HostConfig.CapDrop}} {{json .HostConfig.SecurityOpt}}'
    const flags = docker('inspect','--format',format,id)
    check(flags.startsWith('healthy true ') && flags.includes('"ALL"') && flags.includes('no-new-privileges'),service+' sandbox')
    check(Number(exec(service,'id','-u'))>0,service+' UID')
  }
  check(compose('port','frontend','8080')==='127.0.0.1:15174','Web binding')
  check(compose('port','database','5432')==='127.0.0.1:15433','Database binding')
  check(docker('port',ids[1])==='','Unexpected public API port')
  check(sql("SELECT extversion FROM pg_extension WHERE extname='vector'")==='0.8.2','pgvector')
  check(sql("SELECT count(*) FROM flyway_schema_history WHERE success AND version IS NOT NULL")==='9','Migrations')
  check(sql("SELECT NOT (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication) FROM pg_roles WHERE rolname='careeros'")==='t','Database privileges')
  check(sql("SELECT rolpassword IS NULL FROM pg_authid WHERE rolname='postgres'")==='t','Bootstrap role')
  return ids
}

async function checkBrowser(email,password) {
  const browser = await chromium.launch({channel:'msedge',headless:true})
  try {
    const page = await browser.newPage({baseURL,viewport:{width:1360,height:910}})
    const errors = []
    page.on('pageerror',()=>errors.push('JS'))
    page.on('console',m=>{
      if (m.type()==='error' && /content security policy/i.test(m.text())) errors.push('CSP')
    })
    await page.goto('/login')
    await page.getByLabel('Email',{exact:true}).fill(email)
    await page.getByLabel('Password',{exact:true}).fill(password)
    await page.getByRole('button',{name:'Sign in',exact:true}).click()
    await page.getByText('Welcome, Compose',{exact:true}).waitFor()
    await page.goto('/resumes')
    await page.getByRole('button',{name:'Local search',exact:true}).click()
    await page.getByLabel('Search this version',{exact:true}).fill('career')
    await page.getByRole('button',{name:'Find passages',exact:true}).click()
    await page.getByText('Synthetic career profile',{exact:true}).waitFor()
    for (const width of [1360,375]) {
      await page.setViewportSize({width,height:910})
      await page.evaluate(()=>new Promise(done=>requestAnimationFrame(()=>requestAnimationFrame(done))))
      check(await page.evaluate(()=>document.documentElement.scrollWidth)===width,'Horizontal overflow')
      await page.screenshot({path:root+'backend/target/compose-playwright/search-'+width+'.png'})
    }
    check(!errors.length,'Browser or CSP error')
  } finally { await browser.close() }
}

async function verify(client) {
  const before = inspectStack()
  const health = await (await client.get('/actuator/health')).json()
  check(health.status==='UP' && Object.keys(health).length===1,'Health disclosure')
  for (const path of ['/.env','/actuator/env','/v3/api-docs','/data/resumes/file.pdf','/run/careeros-key/DB_PASSWORD','/outbox/']) {
    check((await client.get(path)).status()===404,'Unexpected proxy route')
  }
  check((await client.get(api+'/me')).status()===401,'Anonymous access')
  check((await client.post(api+'/auth/refresh')).status()===403,'CSRF')
  console.log('Healthy non-root services, port bindings, pgvector, migrations, proxy and access checks passed.')

  const headers = {}
  async function send(method,path,data,status=200) {
    // Match the SPA. A login can rotate the CSRF cookie before the next refresh.
    if (method!=='GET') headers['X-XSRF-TOKEN'] = (await (await client.get(api+'/auth/csrf')).json()).token
    const res = await client.fetch(api+path,{method,headers,data})
    check(res.status()===status,method+' '+path.split('/')[1]+' HTTP '+res.status())
    return (await res.body()).length ? res.json() : undefined
  }
  const email = randomUUID()+'@example.invalid'
  const password = randomUUID()
  await send('POST','/auth/register',{email,password,fullName:'Compose Candidate'},202)
  const file = '/tmp/outbox/verify-'+createHash('sha256').update(email).digest('hex')+'.code'
  const code = exec('backend','cat',file)
  await send('POST','/auth/verify',{code})
  headers.Authorization = 'Bearer '+(await send('POST','/auth/login',{email,password})).accessToken
  const buffer = samplePdf()
  headers['X-XSRF-TOKEN'] = (await (await client.get(api+'/auth/csrf')).json()).token
  const upload = await client.post(api+'/resumes',{headers,multipart:{
    name:'Engineering',file:{name:'sample.pdf',mimeType:'application/pdf',buffer},
  }})
  check(upload.status()===201,'PDF upload HTTP '+upload.status())
  const {id} = await upload.json()
  const job = await send('POST','/applications',{company:'Example',jobTitle:'Developer',status:'SAVED',resumeId:id},201)
  const settings = await send('PUT','/ai/settings',{localConsent:true})
  check(settings.vectorAvailable && !settings.generationAvailable,'Local processing settings')
  check((await send('POST','/ai/resumes/'+id+'/index')).chunks===1,'Vector indexing')
  async function checkData() {
    const saved = await send('GET','/applications/'+job.id)
    check(saved.resumeId===id && saved.status==='SAVED','Stored application')
    const {url} = await send('POST','/resumes/'+id+'/link')
    check(url.startsWith(api+'/resumes/'),'Private download origin')
    const pdf = await client.get(url,{headers})
    check(pdf.ok() && (await pdf.body()).equals(buffer),'PDF integrity')
    const hits = await send('POST','/ai/resumes/'+id+'/search',{query:'career'})
    check(hits[0]?.excerpt.includes('Synthetic career profile'),'Stored vector')
    return url
  }
  const oldUrl = await checkData()
  console.log('Synthetic application, PDF and indexed text verified. Recreating the three test containers.')
  compose('up','-d','--force-recreate','--no-build','--wait','--wait-timeout','240')
  const after = inspectStack()
  check(after.every(id=>!before.includes(id)),'Container replacement')
  check((await client.get(api+'/me',{headers})).status()===401,'Stale access token')
  delete headers.Authorization
  headers.Authorization = 'Bearer '+(await send('POST','/auth/refresh')).accessToken
  check((await client.get(oldUrl,{headers})).status()===404,'Stale download')
  await checkData()
  console.log('Database, refresh session, file bytes and search survived. Old access and download tokens were rejected.')
  await checkBrowser(email,password)
  await send('DELETE','/me',{current:password})
  check((await client.get(api+'/me',{headers})).status()===401,'Deleted account access')
  console.log('Desktop and mobile Edge passed. Synthetic account deleted.')
}

const client = await request.newContext({baseURL})
try { await verify(client) }
finally { await client.dispose() }
