export interface Env {
  AMBIENTE: string
  ORIGEM_URL: string
  ORIGEM_PAINEL: string
  TOKEN_ADMIN?: string
  CONFIG: KVNamespace
  METRICAS: D1Database
}

export type ContextoApp = { Bindings: Env }

/**
 * variantes[0] is the default (served when the flag is off or unreadable);
 * variantes[1] receives `percentual` percent of visitors when the flag is on.
 */
export interface Flag {
  ativa: boolean
  percentual: number
  variantes: [string, string]
  descricao: string
  /** Page path → alternative document served to the second variant. */
  documentos?: Record<string, string>
}

export interface ConfigFlags {
  versao: number
  atualizadoEm: string
  flags: Record<string, Flag>
}
