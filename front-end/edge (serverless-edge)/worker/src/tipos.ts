export interface Env {
  AMBIENTE: string
  ORIGEM_URL: string
}

export type ContextoApp = { Bindings: Env }
