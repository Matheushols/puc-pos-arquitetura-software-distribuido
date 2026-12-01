import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// In development the admin API is proxied so the panel and the Worker share
// an origin; in production VITE_API_URL points at the Worker and CORS applies.
const ENDERECO_WORKER = 'http://localhost:8787'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': ENDERECO_WORKER },
    // The design tokens are shared with the site, one folder up.
    fs: { allow: ['..'] },
  },
})
