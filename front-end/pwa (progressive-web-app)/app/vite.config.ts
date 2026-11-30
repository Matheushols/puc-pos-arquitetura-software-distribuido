import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// The checkout service runs on its own port. Proxying /api keeps the app and
// the service on the same origin, so no CORS is needed and the service worker
// can recognise payment calls by path alone.
const ENDERECO_SERVICO = 'http://localhost:3001';

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: { '/api': ENDERECO_SERVICO },
  },
  preview: {
    proxy: { '/api': ENDERECO_SERVICO },
  },
  test: {
    environment: 'node',
    include: ['src/**/*.test.ts'],
  },
});
