// Mirrors the Worker's contract. The panel ships on its own, so it keeps its
// own copy instead of importing from the Worker package.
export interface Flag {
  ativa: boolean
  percentual: number
  variantes: [string, string]
  descricao: string
  documentos?: Record<string, string>
}

export interface ConfigFlags {
  versao: number
  atualizadoEm: string
  flags: Record<string, Flag>
}

export interface LinhaResultado {
  flag: string
  variante: string
  exposicoes: number
  visitantes: number
  convertidos: number
}

export interface AlteracaoFlag {
  ativa?: boolean
  percentual?: number
}
