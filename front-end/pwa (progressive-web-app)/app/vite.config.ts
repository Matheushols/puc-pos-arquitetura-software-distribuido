import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';
import { VitePWA } from 'vite-plugin-pwa';

// The checkout service runs on its own port. Proxying /api keeps the app and
// the service on the same origin, so no CORS is needed and the service worker
// can recognise payment calls by path alone.
const ENDERECO_SERVICO = 'http://localhost:3001';

export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      strategies: 'generateSW',
      // The new worker waits until the user accepts the update: a silent
      // swap would leave people on an old version for an unknown time.
      registerType: 'prompt',
      injectRegister: false,
      // public/manifest.webmanifest is the single source of the manifest.
      manifest: false,
      workbox: {
        cacheId: 'bazar',
        // App Shell: HTML, JS, CSS and icons are precached at install time, so
        // the store opens instantly and offline. Fonts are left out on
        // purpose; see the runtime rules.
        globPatterns: ['**/*.{js,css,html,svg,png,webmanifest}'],
        cleanupOutdatedCaches: true,
        // Every navigation inside the app is answered with the cached shell,
        // and React renders the route. Payment routes are excluded: the return
        // from Stripe must reach the network, never a cached page.
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [/^\/api\//, /^\/checkout\//],
      },
      devOptions: {
        enabled: false,
      },
    }),
  ],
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
