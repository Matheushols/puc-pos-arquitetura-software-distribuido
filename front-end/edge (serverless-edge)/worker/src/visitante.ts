import type { Context } from 'hono'
import { generateCookie, getCookie } from 'hono/cookie'

export const COOKIE_VISITANTE = 'farol_id'

// Browsers cap cookie lifetime at 400 days; asking for more is silently cut.
const VALIDADE_COOKIE_S = 400 * 24 * 60 * 60

const FORMATO_IDENTIFICADOR = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/

export interface Visitante {
  id: string
  ehNovo: boolean
}

/**
 * The identifier is random and carries no personal data; it only exists so the
 * same browser lands on the same variant on every visit.
 */
export function identificarVisitante(c: Context): Visitante {
  const idSalvo = getCookie(c, COOKIE_VISITANTE)
  if (idSalvo && FORMATO_IDENTIFICADOR.test(idSalvo)) return { id: idSalvo, ehNovo: false }

  return { id: crypto.randomUUID(), ehNovo: true }
}

export function gerarCookieVisitante(visitante: Visitante): string {
  return generateCookie(COOKIE_VISITANTE, visitante.id, {
    path: '/',
    maxAge: VALIDADE_COOKIE_S,
    httpOnly: true,
    secure: true,
    sameSite: 'Lax',
  })
}
