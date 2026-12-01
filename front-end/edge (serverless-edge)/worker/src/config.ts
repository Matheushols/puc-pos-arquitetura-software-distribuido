import type { ConfigFlags } from './tipos'

export const CHAVE_CONFIG = 'config:flags'

// Short enough that a change made in the panel reaches every isolate within
// seconds, long enough to spare a KV read on bursts of traffic.
const VALIDADE_CACHE_MS = 5_000

/**
 * With no flags known, the page goes out exactly as published at the origin:
 * default copy, default document, and conditional blocks removed.
 */
const CONFIG_VAZIA: ConfigFlags = { versao: 0, atualizadoEm: '', flags: {} }

interface ConfigEmCache {
  config: ConfigFlags
  expiraEm: number
}

let cache: ConfigEmCache | null = null

function ehConfigValida(valor: unknown): valor is ConfigFlags {
  if (typeof valor !== 'object' || valor === null) return false
  const candidato = valor as Partial<ConfigFlags>
  return typeof candidato.versao === 'number' && typeof candidato.flags === 'object' && candidato.flags !== null
}

export async function lerConfiguracao(kv: KVNamespace): Promise<ConfigFlags> {
  if (cache && cache.expiraEm > Date.now()) return cache.config

  const config = await kv.get(CHAVE_CONFIG, 'json')
  if (!ehConfigValida(config)) throw new Error(`chave ${CHAVE_CONFIG} ausente ou malformada no KV`)

  registrarEmCache(config)
  return config
}

/**
 * An experiment that takes the site down is worse than no experiment: any
 * failure falls back to the last known configuration, or to none at all.
 */
export async function lerConfiguracaoTolerante(kv: KVNamespace): Promise<ConfigFlags> {
  try {
    return await lerConfiguracao(kv)
  } catch (erro) {
    console.error('farol: falha ao ler configuracao, usando variante padrao', erro)
    return cache?.config ?? CONFIG_VAZIA
  }
}

export function registrarEmCache(config: ConfigFlags): void {
  cache = { config, expiraEm: Date.now() + VALIDADE_CACHE_MS }
}

/**
 * The panel must always see the stored document, never an isolate's cached
 * copy, or its version check would compare against stale data.
 */
export async function lerConfiguracaoArmazenada(kv: KVNamespace): Promise<ConfigFlags> {
  const config = await kv.get(CHAVE_CONFIG, 'json')
  if (!ehConfigValida(config)) throw new Error(`chave ${CHAVE_CONFIG} ausente ou malformada no KV`)
  return config
}

export async function gravarConfiguracao(kv: KVNamespace, config: ConfigFlags): Promise<void> {
  await kv.put(CHAVE_CONFIG, JSON.stringify(config))
  registrarEmCache(config)
}
