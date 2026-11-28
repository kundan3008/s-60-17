import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// All API calls go through the Spring Cloud API Gateway (port 8080).
// The dev proxy keeps the browser on one origin, so no CORS setup is needed locally.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: process.env.VITE_GATEWAY_URL ?? 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
