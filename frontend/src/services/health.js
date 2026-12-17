import axios from 'axios'

export async function checkHealth() {
  const { data } = await axios.get('/actuator/health', { timeout: 5000 })
  return data?.status === 'UP'
}
