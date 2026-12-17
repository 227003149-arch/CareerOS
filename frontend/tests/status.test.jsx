import { afterEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import axios from 'axios'
import Status from '../src/pages/Status'

vi.mock('axios', () => ({ default: { get: vi.fn() } }))
afterEach(cleanup)

it('reports a network failure and retries against the real health path', async () => {
  axios.get.mockRejectedValueOnce(new Error('timeout')).mockResolvedValueOnce({ data: { status: 'UP' } })
  render(<Status />)
  const retry = screen.getByRole('button')
  expect(retry.disabled).toBe(true)
  await screen.findByText('Connection unavailable')
  fireEvent.click(retry)
  await screen.findByText('Workspace online')
  expect(axios.get).toHaveBeenCalledWith('/actuator/health', { timeout: 5000 })
})

it('rejects a successful HTTP response containing the SPA fallback', async () => {
  axios.get.mockResolvedValueOnce({ data: '<html></html>' })
  render(<Status />)
  await screen.findByText('Connection unavailable')
})
