import { test, expect } from '@playwright/test'

// Isolate layout from the rest of the smoke data. The live reviewer journey tests authorization.
test('review actions stay readable with a long report on mobile and desktop',async ({page})=>{
  const routes={
    '/auth/csrf':{token:'fixture'},
    '/auth/refresh':{accessToken:'fixture'},
    '/me':{role:'ADMIN',profile:{fullName:'Reviewer'}},
    '/admin/overview':{accounts:2,applications:0,posts:1,pendingReports:1,attempts:0,storageBytes:0,databaseTime:'2026-12-18T10:00:00Z'},
    '/admin/reports':{page:0,totalPages:1,items:[{id:'fixture',kind:'POST',reason:'SPAM',
      body:'A synthetic report with a long word for layout testing. '+'x'.repeat(150),createdAt:'2026-12-18T10:00:00Z'}]},
  }
  await page.route('**/api/v1/**',route=>{
    const key=new URL(route.request().url()).pathname.slice('/api/v1'.length)
    return key in routes?route.fulfill({json:routes[key]}):route.fulfill({status:404})
  })
  await page.goto('/admin')
  await expect(page.getByText(/API and database responded/)).toBeVisible()
  for (const width of [1360,768,375]) {
    await page.setViewportSize({width,height:910})
    const action=page.getByRole('button',{name:'Dismiss'})
    await expect(action).toBeVisible()
    expect(await action.evaluate(el=>el.scrollWidth<=el.clientWidth && el.clientHeight<2*parseFloat(getComputedStyle(el).lineHeight))).toBe(true)
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBe(width)
    await page.screenshot({path:'test-results/review-'+width+'.png',fullPage:true})
  }
})
