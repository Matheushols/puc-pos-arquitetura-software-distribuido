import type { AlteracaoFlag, ConfigFlags, LinhaResultado } from './tipos'

const BASE_API = `${import.meta.env.VITE_API_URL ?? ''}/api/admin`

export class ErroApi extends Error {
  readonly status: number
  /** Sent by the Worker on 409 so the panel can refresh without another call. */
  readonly configAtual?: ConfigFlags

  constructor(status: number, mensagem: string, configAtual?: ConfigFlags) {
    super(mensagem)
    this.status = status
    this.configAtual = configAtual
  }
}

async function requisitar<T>(token: string, caminho: string, init: RequestInit = {}): Promise<T> {
  const resposta = await fetch(`${BASE_API}${caminho}`, {
    ...init,
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', ...init.headers },
  })
  const corpo = await resposta.json().catch(() => ({}))
  if (!resposta.ok) throw new ErroApi(resposta.status, corpo.erro ?? `falha ${resposta.status}`, corpo.config)
  return corpo as T
}

export function lerFlags(token: string) {
  return requisitar<{ ambiente: string; config: ConfigFlags }>(token, '/flags')
}

export function lerResultados(token: string) {
  return requisitar<{ resultados: LinhaResultado[] }>(token, '/resultados')
}

export function desligarEmEmergencia(token: string, chave: string) {
  return requisitar<{ config: ConfigFlags }>(token, `/flags/${encodeURIComponent(chave)}/emergencia`, {
    method: 'POST',
  })
}

export function alterarFlag(token: string, chave: string, versao: number, alteracao: AlteracaoFlag) {
  return requisitar<{ config: ConfigFlags }>(token, `/flags/${encodeURIComponent(chave)}`, {
    method: 'PATCH',
    body: JSON.stringify({ versao, ...alteracao }),
  })
}
