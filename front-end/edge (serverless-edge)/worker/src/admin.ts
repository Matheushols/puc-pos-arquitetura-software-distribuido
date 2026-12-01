import { Hono, type Context, type MiddlewareHandler } from 'hono'
import { bearerAuth } from 'hono/bearer-auth'
import { cors } from 'hono/cors'
import { timingSafeEqual } from 'hono/utils/buffer'
import { gravarConfiguracao, lerConfiguracaoArmazenada } from './config'
import type { ConfigFlags, ContextoApp, Flag } from './tipos'

interface AlteracaoFlag {
  versao: number
  ativa?: boolean
  percentual?: number
}

interface LinhaResultado {
  flag: string
  variante: string
  exposicoes: number
  visitantes: number
  convertidos: number
}

/**
 * With no secret configured every token is refused: the API fails closed.
 * The comparison is constant-time so the token cannot be guessed by timing.
 */
const exigirToken = bearerAuth({
  verifyToken: (token, c: Context<ContextoApp>) => {
    const esperado = c.env.TOKEN_ADMIN
    return esperado ? timingSafeEqual(token, esperado) : false
  },
})

const permitirPainel: MiddlewareHandler<ContextoApp> = (c, next) =>
  cors({
    origin: c.env.ORIGEM_PAINEL.split(',').map((origem) => origem.trim()),
    allowHeaders: ['Authorization', 'Content-Type'],
    allowMethods: ['GET', 'PATCH', 'POST'],
  })(c, next)

function ehAlteracaoValida(corpo: unknown): corpo is AlteracaoFlag {
  if (typeof corpo !== 'object' || corpo === null) return false
  const { versao, ativa, percentual } = corpo as Record<string, unknown>
  if (typeof versao !== 'number') return false
  if (ativa !== undefined && typeof ativa !== 'boolean') return false
  if (percentual === undefined) return true
  return typeof percentual === 'number' && Number.isInteger(percentual) && percentual >= 0 && percentual <= 100
}

function aplicarAlteracao(config: ConfigFlags, chave: string, alteracao: Partial<Flag>): ConfigFlags {
  const flagAtual = config.flags[chave]
  if (!flagAtual) return config

  return {
    versao: config.versao + 1,
    atualizadoEm: new Date().toISOString(),
    flags: { ...config.flags, [chave]: { ...flagAtual, ...alteracao } },
  }
}

const admin = new Hono<ContextoApp>()

admin.use('*', permitirPainel, exigirToken)

admin.get('/flags', async (c) => {
  const config = await lerConfiguracaoArmazenada(c.env.CONFIG)
  return c.json({ ambiente: c.env.AMBIENTE, config })
})

/**
 * Optimistic concurrency on `versao`: two people editing at once cannot
 * silently overwrite each other; the second one gets 409 and the fresh state.
 */
admin.patch('/flags/:chave', async (c) => {
  const chave = c.req.param('chave')
  const corpo: unknown = await c.req.json().catch(() => null)
  if (!ehAlteracaoValida(corpo)) return c.json({ erro: 'alteracao invalida' }, 400)

  const config = await lerConfiguracaoArmazenada(c.env.CONFIG)
  if (!config.flags[chave]) return c.json({ erro: 'flag inexistente' }, 404)
  if (config.versao !== corpo.versao) return c.json({ erro: 'configuracao alterada por outra pessoa', config }, 409)

  const { ativa, percentual } = corpo
  const novaConfig = aplicarAlteracao(config, chave, {
    ...(ativa !== undefined && { ativa }),
    ...(percentual !== undefined && { percentual }),
  })
  await gravarConfiguracao(c.env.CONFIG, novaConfig)
  return c.json({ config: novaConfig })
})

/**
 * The emergency switch skips the version check on purpose: under pressure,
 * turning a flag off must never fail because someone else saved first.
 */
admin.post('/flags/:chave/emergencia', async (c) => {
  const chave = c.req.param('chave')
  const config = await lerConfiguracaoArmazenada(c.env.CONFIG)
  if (!config.flags[chave]) return c.json({ erro: 'flag inexistente' }, 404)

  const novaConfig = aplicarAlteracao(config, chave, { ativa: false })
  await gravarConfiguracao(c.env.CONFIG, novaConfig)
  return c.json({ config: novaConfig })
})

/**
 * Conversion rate counts distinct visitors who were exposed to a variant and
 * later converted under it, so reloads do not inflate either side.
 */
admin.get('/resultados', async (c) => {
  const { results } = await c.env.METRICAS.prepare(
    `SELECT e.flag,
            e.variante,
            COUNT(*)                    AS exposicoes,
            COUNT(DISTINCT e.visitante) AS visitantes,
            (SELECT COUNT(DISTINCT cv.visitante)
               FROM conversao cv
              WHERE cv.flag = e.flag
                AND cv.variante = e.variante
                AND cv.visitante IN (SELECT visitante FROM exposicao x WHERE x.flag = e.flag AND x.variante = e.variante)
            ) AS convertidos
       FROM exposicao e
      GROUP BY e.flag, e.variante`,
  ).all<LinhaResultado>()
  return c.json({ resultados: results })
})

export default admin
