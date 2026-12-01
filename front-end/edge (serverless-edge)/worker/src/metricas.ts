export interface RegistroVariante {
  flag: string
  variante: string
}

/**
 * One batch per request keeps the write to a single round trip to D1, which
 * matters because the isolate's CPU budget is shared with the rewrite.
 */
export async function registrarExposicoes(
  db: D1Database,
  visitante: string,
  registros: RegistroVariante[],
  pais: string | null,
): Promise<void> {
  if (registros.length === 0) return

  const agora = Date.now()
  const insercao = db.prepare(
    'INSERT INTO exposicao (flag, variante, visitante, pais, criado_em) VALUES (?, ?, ?, ?, ?)',
  )
  await db.batch(registros.map(({ flag, variante }) => insercao.bind(flag, variante, visitante, pais, agora)))
}

export async function registrarConversoes(
  db: D1Database,
  visitante: string,
  registros: RegistroVariante[],
  plano: string | null,
): Promise<void> {
  if (registros.length === 0) return

  const agora = Date.now()
  const insercao = db.prepare(
    'INSERT INTO conversao (flag, variante, visitante, plano, criado_em) VALUES (?, ?, ?, ?, ?)',
  )
  await db.batch(registros.map(({ flag, variante }) => insercao.bind(flag, variante, visitante, plano, agora)))
}
