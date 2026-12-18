import { test, expect } from '@playwright/test'

for (const width of [375, 768, 1440]) {
  test(`live database status at ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 840 })
    await page.goto('/status')
    const heading = page.getByRole('heading', { name: 'Workspace online' })
    await expect(heading).toBeVisible()
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(width)
    await page.screenshot({ path: `test-results/status-${width}.png` })
    await page.route('**/actuator/health', route => route.abort())
    await page.getByRole('button').click()
    await expect(page.getByText('Connection unavailable')).toBeVisible()
    await page.unroute('**/actuator/health')
    await page.getByRole('button').click()
    await expect(heading).toBeVisible()
  })
}

test('unknown routes offer a way back', async ({ page }) => {
  await page.goto('/missing')
  await page.getByRole('link', { name: 'Workspace status' }).click()
  await expect(page.getByText('Workspace online')).toBeVisible()
})
