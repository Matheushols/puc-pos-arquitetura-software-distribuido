import type { Context } from 'hono'
import { lerConfiguracaoTolerante } from './config'
import { registrarExposicoes, type RegistroVariante } from './metricas'
import { buscarNaOrigem } from './origem'
import { reescreverPagina } from './reescrita'
import { lerVariantesForcadas, sortearVariantes, type Atribuicoes } from './sorteio'
import type { ConfigFlags, ContextoApp } from './tipos'
import { gerarCookieVisitante, identificarVisitante } from './visitante'

function ehHtml(resposta: Response): boolean {
  return resposta.headers.get('Content-Type')?.includes('text/html') ?? false
}

interface DocumentoEscolhido {
  caminho: string
  flagsDecisivas: string[]
}

/**
 * Whole-page variants are separate documents at the origin; the visitor keeps
 * the same URL and never learns that another file was served.
 */
function escolherDocumento(config: ConfigFlags, atribuicoes: Atribuicoes, caminho: string): DocumentoEscolhido {
  const flagsDecisivas: string[] = []
  let escolhido = caminho

  for (const [chave, flag] of Object.entries(config.flags)) {
    const alternativo = flag.documentos?.[caminho]
    if (!alternativo) continue

    flagsDecisivas.push(chave)
    if (atribuicoes[chave] === flag.variantes[1]) escolhido = alternativo
  }
  return { caminho: escolhido, flagsDecisivas }
}

/**
 * Only running experiments the visitor actually met count as exposure. A
 * variant chosen through the query string is the visitor's choice, not the
 * draw, and would bias the comparison.
 */
function listarExposicoes(
  config: ConfigFlags,
  atribuicoes: Atribuicoes,
  forcadas: Atribuicoes,
  flagsVistas: Iterable<string>,
): RegistroVariante[] {
  const registros: RegistroVariante[] = []
  for (const chave of new Set(flagsVistas)) {
    const variante = atribuicoes[chave]
    if (!config.flags[chave]?.ativa || !variante || chave in forcadas) continue
    registros.push({ flag: chave, variante })
  }
  return registros
}

export async function servirPagina(c: Context<ContextoApp>): Promise<Response> {
  const visitante = identificarVisitante(c)
  const config = await lerConfiguracaoTolerante(c.env.CONFIG)
  const url = new URL(c.req.url)
  const forcadas = lerVariantesForcadas(url.searchParams, config)
  const atribuicoes = { ...sortearVariantes(config, visitante.id), ...forcadas }

  const documento = escolherDocumento(config, atribuicoes, url.pathname)
  const respostaOrigem = await buscarNaOrigem(c.req.raw, c.env, documento.caminho)
  if (!ehHtml(respostaOrigem)) return respostaOrigem

  const pagina = reescreverPagina(respostaOrigem, atribuicoes)
  const pais = (c.req.raw.cf?.country as string | undefined) ?? null

  // waitUntil lets the write finish after the response is already on its way:
  // the visitor never waits for the metric.
  c.executionCtx.waitUntil(
    pagina.flagsVistas.then((vistas) =>
      registrarExposicoes(
        c.env.METRICAS,
        visitante.id,
        listarExposicoes(config, atribuicoes, forcadas, [...documento.flagsDecisivas, ...vistas]),
        pais,
      ),
    ),
  )

  const resposta = new Response(pagina.resposta.body, respostaOrigem)
  // The HTML is now personal: a shared cache must never hand one visitor's
  // variant to another.
  resposta.headers.set('Cache-Control', 'private, no-store')
  resposta.headers.delete('ETag')
  resposta.headers.delete('Content-Length')
  if (visitante.ehNovo) resposta.headers.append('Set-Cookie', gerarCookieVisitante(visitante))

  return resposta
}
