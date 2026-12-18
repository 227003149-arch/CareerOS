import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    host: '127.0.0.1',
    strictPort: true,
    proxy: {
      '/api/v1/': process.env.API_TARGET || 'http://127.0.0.1:8080',
      '^/actuator/health$': process.env.API_TARGET || 'http://127.0.0.1:8080',
    },
  },
  test: {
    environment: 'jsdom',
    include: ['tests/**/*.test.jsx'],
    coverage: { include: ['src/{pages,services,components,layouts,hooks,utils,context}/**/*.{js,jsx}'] },
  },
})
