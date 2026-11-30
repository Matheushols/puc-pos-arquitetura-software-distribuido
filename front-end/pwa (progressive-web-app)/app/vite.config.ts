import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';
import { VitePWA } from 'vite-plugin-pwa';
import type { RuntimeCaching } from 'workbox-build';
import { NOMES_CACHE } from './src/pwa/nomesCache.ts';

// The checkout service runs on its own port. Proxying /api keeps the app and
// the service on the same origin, so no CORS is needed and the service worker
// can recognise payment calls by path alone.
const ENDERECO_SERVICO = 'http://localhost:3001';

const UM_DIA = 60 * 60 * 24;

/*
 * One strategy per kind of resource. The first matching rule wins, so the
 * order goes from most to least specific.
 *
 * Patterns are serialised into the generated sw.js, so each function must be
 * self-contained: no references to anything outside its own body.
 *
 * Anything that matches no rule is not intercepted at all. That is how the
 * Stripe domains are handled: payment is never cached, and stepping into
 * their requests would only risk breaking the flow.
 */
const ESTRATEGIAS_CACHE: RuntimeCaching[] = [
  {
    // Fonts: cache first with a long lifetime. Files are immutable and
    // versioned by URL. They are not precached because only the subset the
    // page actually uses (usually latin) is ever requested.
    urlPattern: ({ request }) => request.destination === 'font',
    handler: 'CacheFirst',
    options: {
      cacheName: NOMES_CACHE.fontes,
      expiration: { maxEntries: 10, maxAgeSeconds: 365 * UM_DIA },
      cacheableResponse: { statuses: [200] },
    },
  },
  {
    // Product images: cache first, heavy and stable. The ceiling on entries
    // and age is mandatory: an unbounded cache grows until the browser evicts
    // the whole origin at once, shell included.
    urlPattern: ({ url }) => url.hostname === 'cdn.dummyjson.com',
    handler: 'CacheFirst',
    options: {
      cacheName: NOMES_CACHE.imagens,
      expiration: { maxEntries: 150, maxAgeSeconds: 30 * UM_DIA, purgeOnQuotaError: true },
      // Images are requested with CORS, so a real status is visible and only
      // successful responses are stored, never an opaque error.
      cacheableResponse: { statuses: [200] },
    },
  },
  {
    // Product detail: stale-while-revalidate. The cached copy answers at once
    // and the network refreshes it behind the scenes. Requests marked
    // no-store (cart reconciliation) skip the worker and always hit the
    // network, since their whole point is fresh price and stock.
    urlPattern: ({ url, request }) =>
      url.origin === 'https://dummyjson.com' && /^\/products\/\d+$/.test(url.pathname) && request.cache !== 'no-store',
    handler: 'StaleWhileRevalidate',
    options: {
      cacheName: NOMES_CACHE.produtos,
      expiration: { maxEntries: 120, maxAgeSeconds: 7 * UM_DIA },
      cacheableResponse: { statuses: [200] },
    },
  },
  {
    // Catalog, categories and search: stale-while-revalidate as well. Data
    // that changes little is the best fit for showing the cache now and
    // updating it in the background.
    urlPattern: ({ url, request }) =>
      url.origin === 'https://dummyjson.com' && url.pathname.startsWith('/products') && request.cache !== 'no-store',
    handler: 'StaleWhileRevalidate',
    options: {
      cacheName: NOMES_CACHE.catalogo,
      expiration: { maxEntries: 80, maxAgeSeconds: 7 * UM_DIA },
      cacheableResponse: { statuses: [200] },
    },
  },
  {
    // Checkout: network only. A cached answer would replay an old or
    // duplicate Stripe session. Declared explicitly so the intent is visible,
    // even though the worker would not cache a POST on its own.
    urlPattern: ({ url }) => url.pathname.startsWith('/api/'),
    handler: 'NetworkOnly',
    method: 'POST',
  },
  {
    urlPattern: ({ url }) => url.pathname.startsWith('/api/'),
    handler: 'NetworkOnly',
    method: 'GET',
  },
  {
    // Return pages from Stripe: network only, because they confirm a payment
    // that just happened. Offline, the user gets the store's own offline page
    // instead of the browser's error screen.
    urlPattern: ({ request, url }) => request.mode === 'navigate' && url.pathname.startsWith('/checkout/'),
    handler: 'NetworkOnly',
    options: {
      precacheFallback: { fallbackURL: '/offline.html' },
    },
  },
];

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
        // the store opens instantly and offline.
        globPatterns: ['**/*.{js,css,html,svg,png,webmanifest}'],
        cleanupOutdatedCaches: true,
        // The first worker takes control of the page that installed it, so
        // the catalog browsed on the very first visit is already cached.
        // Updates are unaffected: a new worker still waits for the user.
        clientsClaim: true,
        // Every navigation inside the app is answered with the cached shell,
        // and React renders the route. Payment routes are excluded: the return
        // from Stripe must reach the network, never a cached page.
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [/^\/api\//, /^\/checkout\//],
        runtimeCaching: ESTRATEGIAS_CACHE,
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
