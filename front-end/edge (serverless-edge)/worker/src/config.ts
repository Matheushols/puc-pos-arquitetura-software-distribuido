import type { ConfigFlags } from './tipos'

export const CHAVE_CONFIG = 'config:flags'

// Short enough that a change made in the panel reaches every isolate within
// seconds, long enough to spare a KV read on bursts of traffic.
const VALIDADE_CACHE_MS = 5_000

interface ConfigEmCache {
  config: ConfigFlags
  expiraEm: number
}

let cache: ConfigEmCache | null = null

export async function lerConfiguracao(kv: KVNamespace): Promise<ConfigFlags> {
  if (cache && cache.expiraEm > Date.now()) return cache.config

  const config = await kv.get<ConfigFlags>(CHAVE_CONFIG, 'json')
  if (!config) throw new Error(`chave ${CHAVE_CONFIG} ausente no KV`)

  registrarEmCache(config)
  return config
}

/**
 * Accepts a document only if it is not older than the cached one, so a slow
 * KV replica can never roll the isolate back to a previous version.
 */
export function registrarEmCache(config: ConfigFlags): void {
  if (cache && cache.config.versao > config.versao) return
  cache = { config, expiraEm: Date.now() + VALIDADE_CACHE_MS }
}
