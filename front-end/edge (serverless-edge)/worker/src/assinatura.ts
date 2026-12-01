import type { Context } from 'hono'
import { getCookie } from 'hono/cookie'
import { lerConfiguracaoTolerante } from './config'
import { registrarConversoes, type RegistroVariante } from './metricas'
import { sortearVariantes } from './sorteio'
import type { ContextoApp } from './tipos'
import { COOKIE_VISITANTE } from './visitante'

const FORMATO_PLANO = /^[a-z0-9-]{1,32}$/

function lerPlano(valor: string | undefined): string | null {
  return valor && FORMATO_PLANO.test(valor) ? valor : null
}

/**
 * Conversion is measured without client-side script: the plan button is a
 * plain link through the Worker, which recomputes the visitor's variants with
 * the same hash instead of storing what they saw.
 */
export async function registrarAssinatura(c: Context<ContextoApp>): Promise<Response> {
  const idVisitante = getCookie(c, COOKIE_VISITANTE)
  if (!idVisitante) return c.redirect('/obrigado', 302)

  const config = await lerConfiguracaoTolerante(c.env.CONFIG)
  const atribuicoes = sortearVariantes(config, idVisitante)
  const registros: RegistroVariante[] = Object.entries(atribuicoes)
    .filter(([chave]) => config.flags[chave]?.ativa)
    .map(([flag, variante]) => ({ flag, variante }))

  c.executionCtx.waitUntil(
    registrarConversoes(c.env.METRICAS, idVisitante, registros, lerPlano(c.req.query('plano'))),
  )
  return c.redirect('/obrigado', 302)
}
