import { test, expect } from '@playwright/test'
import { createHash, randomUUID } from 'node:crypto'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { env } from 'node:process'

function code(purpose, email) {
  const file = purpose + '-' + createHash('sha256').update(email).digest('hex') + '.code'
  return readFileSync(join(env.CAREEROS_OUTBOX, file),'utf8')
}

test('protected profile, verification, session renewal, updates, recovery and deletion', async ({ page }) => {
  test.setTimeout(60000)
  const email = randomUUID()+'@example.invalid'
  const password = randomUUID()
  const fill = (label,value) => page.getByLabel(label,{exact:true}).fill(value)
  const click = name => page.getByRole('button',{name,exact:true}).click()
  const at = path => expect(page).toHaveURL(new RegExp('/'+path+'$'))
  await page.setViewportSize({width:375,height:830})
  await page.goto('/profile')
  await at('login')
  await page.screenshot({path:'test-results/login.png'})
  await page.getByRole('link',{name:'Create account'}).click()
  await at('register')
  await fill('Full name','Test Candidate')
  await fill('Email',email)
  await page.locator('input[type=password]').fill(password)
  await click('Create account')
  await at('verify')
  await fill('One-time code',code('verify',email))
  await click('Verify email')
  await at('login')
  async function login(secret) {
    await fill('Email',email)
    await fill('Password',secret)
    await click('Sign in')
    await expect(page.getByRole('heading',{name:'My profile'})).toBeVisible()
  }
  await login(password)
  await fill('Location','Pune')
  await page.getByLabel('Profile photo').setInputFiles('test-results/login.png')
  await expect(page.getByAltText('Profile')).toBeVisible()
  await click('Save changes')
  await expect(page.getByText('Profile saved.')).toBeVisible()
  await page.reload()
  await expect(page.getByLabel('Location')).toHaveValue('Pune')
  await expect(page.getByAltText('Profile')).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(375)
  await page.setViewportSize({width:1280,height:900})
  await page.screenshot({path:'test-results/profile.png',fullPage:true})
  await click('Sign out')
  await at('login')
  await page.getByRole('link',{name:'Forgot password?'}).click()
  await at('forgot')
  await expect(page.getByRole('heading',{name:'Forgot password?'})).toBeVisible()
  await fill('Email',email)
  await expect(page.getByLabel('Email',{exact:true})).toHaveValue(email)
  await click('Request reset code')
  await at('reset')
  await fill('One-time code',code('reset',email))
  const replacement=randomUUID()
  await page.locator('input[type=password]').fill(replacement)
  await click('Reset password')
  await at('login')
  await login(replacement)
  await page.locator('summary').filter({hasText:'Delete account'}).click()
  await page.locator('#delete input').fill(replacement)
  page.once('dialog',d => d.accept())
  await click('Delete account')
  await at('login')
  await page.goto('/profile')
  await at('login')
})
