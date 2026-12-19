import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: './tests',
  testMatch: '**/*.spec.js',
  workers: 1,
  forbidOnly: true,
  reporter: process.env.CAREEROS_BROWSER_REPORT
    ? [['list'], ['json', { outputFile: process.env.CAREEROS_BROWSER_REPORT }]]
    : 'list',
  use: { baseURL: 'http://127.0.0.1:15173', channel: process.env.BROWSER_CHANNEL || 'msedge' },
  webServer: { command: 'npm run dev -- --port 15173', url: 'http://127.0.0.1:15173' },
})
