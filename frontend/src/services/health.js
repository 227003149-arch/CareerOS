import axios from 'axios'

export async function checkHealth() {
  const { data } = await axios.get('/actuator/health', { timeout: import.meta.env.MODE==='demo'?90000:5000 })
  return data?.status === 'UP'
}
