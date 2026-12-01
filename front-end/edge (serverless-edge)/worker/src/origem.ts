import type { Env } from './tipos'

/**
 * Rebuilds the request against the origin so the Worker can sit in front of a
 * Pages project on any hostname. Redirects stay manual: the browser must see
 * them, otherwise relative links would resolve against the wrong path.
 */
export function buscarNaOrigem(requisicao: Request, env: Env, caminho?: string): Promise<Response> {
  const urlPedida = new URL(requisicao.url)
  const urlOrigem = new URL(caminho ?? urlPedida.pathname, env.ORIGEM_URL)
  urlOrigem.search = urlPedida.search

  return fetch(new Request(urlOrigem, requisicao), { redirect: 'manual' })
}
