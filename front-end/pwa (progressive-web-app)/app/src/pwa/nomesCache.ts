/*
 * Runtime cache names, shared by the service worker config (vite.config.ts)
 * and by the pages that read the cache directly, such as offline search.
 *
 * The version suffix is how a whole cache is discarded: bumping it makes the
 * new worker write to a fresh cache, and the old one is deleted on activation.
 */
export const NOMES_CACHE = {
  fontes: 'bazar-fontes-v1',
  imagens: 'bazar-imagens-v1',
  catalogo: 'bazar-catalogo-v1',
  produtos: 'bazar-produtos-v1',
} as const;
