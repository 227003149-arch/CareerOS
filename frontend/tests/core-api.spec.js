import { test, expect } from '@playwright/test'
import { createHash, randomUUID } from 'node:crypto'
import { readFileSync } from 'node:fs'
import { Buffer } from 'node:buffer'
import { join } from 'node:path'
import { env } from 'node:process'

// Generate a complete one-page PDF large enough to exercise the multipart limit exception.
function samplePdf() {
  const text = 'BT /F1 14 Tf 40 120 Td (Synthetic career profile) Tj ET'
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Count 1 /Kids [3 0 R] >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 600 800] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
    `<< /Length ${text.length} >>\nstream\n${text}\nendstream`,
    '<< /Length 240000 >>\nstream\n' + ' '.repeat(240000) + '\nendstream',
  ]
  let pdf = '%PDF-1.4\n'
  let table = 'xref\n0 7\n0000000000 65535 f \n'
  objects.forEach((object, index) => {
    table += String(pdf.length).padStart(10,'0') + ' 00000 n \n'
    pdf += `${index+1} 0 obj\n${object}\nendobj\n`
  })
  return Buffer.from(pdf + table + `trailer\n<< /Size 7 /Root 1 0 R >>\nstartxref\n${pdf.length}\n%%EOF\n`)
}

test('authenticated workspace through Vite, Spring and PostgreSQL', async ({ request }) => {
  test.setTimeout(60000)
  const base = '/api/v1'
  const email = randomUUID()+'@example.invalid'
  const password = randomUUID()
  const csrf = await request.get(base+'/auth/csrf')
  const headers = { 'X-XSRF-TOKEN': (await csrf.json()).token }
  async function send(method, path, data, expected = 200) {
    const response = await request.fetch(base+path, { method, headers, data })
    expect(response.status(), method+' '+path).toBe(expected)
    return (await response.body()).length ? response.json() : undefined
  }

  await send('POST','/auth/register',{email,password,fullName:'Synthetic Candidate'},202)
  const file = 'verify-' + createHash('sha256').update(email).digest('hex') + '.code'
  const code = readFileSync(join(env.CAREEROS_OUTBOX,file),'utf8')
  await send('POST','/auth/verify',{code})
  const login = await send('POST','/auth/login',{email,password})
  headers.Authorization = 'Bearer '+login.accessToken
  const buffer = samplePdf()
  const upload = await request.post(base+'/resumes', {headers,multipart:{
    name:'Sample resume',file:{name:'document.pdf',mimeType:'application/pdf',buffer},
  }})
  expect(upload.status()).toBe(201)
  const resume = await upload.json()
  const link = await send('POST','/resumes/'+resume.id+'/link')
  const download = await request.get(link.url,{headers})
  expect(download.status()).toBe(200)
  expect((await download.body()).equals(buffer)).toBe(true)
  const text = await send('GET','/resumes/'+resume.id+'/text')
  expect(text.text).toContain('Synthetic career profile')

  const job = await send('POST','/applications',{
    company:'Example',jobTitle:'Developer',status:'SAVED',resumeId:resume.id,
  },201)
  await send('PATCH','/applications/'+job.id+'/status',{status:'APPLIED'})
  await send('POST','/interviews',{
    applicationId:job.id,startsAt:new Date(Date.now()+1800000).toISOString(),timeZone:'Asia/Kolkata',
    round:'Team',type:'Video',status:'SCHEDULED',reminderMinutes:60,
  },201)
  const skill = {name:'Java',category:'Backend',proficiency:'BEGINNER',progress:25}
  const saved = await send('POST','/skills',skill,201)
  await send('PUT','/skills/'+saved.id,{...skill,progress:100})
  const goal = await send('POST','/goals',{
    title:'Prepare',category:'Interview',priority:'HIGH',milestones:[{title:'Practice'}],
  },201)
  await send('PATCH','/goals/'+goal.id+'/milestones/'+goal.milestones[0].id,{completed:true})
  const dashboard = await send('GET','/dashboard')
  expect(dashboard).toMatchObject({totalApplications:1,byStatus:{APPLIED:1},skills:{completed:1},
    goals:{completed:1},upcomingInterviewCount:1})
  const inbox = await send('GET','/notifications')
  expect(inbox.results.items.map(n => n.category)).toEqual(expect.arrayContaining(['ACCOUNT','INTERVIEW','LEARNING']))
  await send('DELETE','/me',{current:password})
  expect((await request.get(link.url,{headers})).status()).toBe(401)
})
