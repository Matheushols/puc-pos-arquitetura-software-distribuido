import { formatarNumero } from '../servicos/estado'
import type { Flag, LinhaResultado } from '../servicos/tipos'

interface TabelaResultadoProps {
  chave: string
  flag: Flag
  resultados: LinhaResultado[]
}

interface ResultadoVariante {
  variante: string
  visitantes: number
  exposicoes: number
  convertidos: number
  taxa: number | null
}

const formatarTaxa = new Intl.NumberFormat('pt-BR', {
  style: 'percent',
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
}).format

const formatarPontos = new Intl.NumberFormat('pt-BR', {
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
  signDisplay: 'exceptZero',
}).format

function resumirVariante(resultados: LinhaResultado[], chave: string, variante: string): ResultadoVariante {
  const linha = resultados.find((item) => item.flag === chave && item.variante === variante)
  const visitantes = linha?.visitantes ?? 0
  const convertidos = linha?.convertidos ?? 0
  return {
    variante,
    visitantes,
    exposicoes: linha?.exposicoes ?? 0,
    convertidos,
    taxa: visitantes > 0 ? convertidos / visitantes : null,
  }
}

function descreverDiferenca(padrao: ResultadoVariante, alternativa: ResultadoVariante): string {
  if (padrao.taxa === null || alternativa.taxa === null) return 'sem dados nas duas variantes'
  return `${formatarPontos((alternativa.taxa - padrao.taxa) * 100)} p.p.`
}

export function TabelaResultado({ chave, flag, resultados }: TabelaResultadoProps) {
  const [padrao, alternativa] = flag.variantes.map((variante) => resumirVariante(resultados, chave, variante)) as [
    ResultadoVariante,
    ResultadoVariante,
  ]

  return (
    <section aria-labelledby="titulo-resultado">
      <h2 id="titulo-resultado" className="titulo-secao">
        Resultado por variante
      </h2>
      <div className="quadro quadro--rolavel">
        <table className="tabela">
          <caption className="visualmente-oculto">Exposições e conversões de {chave} por variante</caption>
          <thead>
            <tr>
              <th scope="col">Variante</th>
              <th scope="col" className="numero">
                Visitantes
              </th>
              <th scope="col" className="numero">
                Exposições
              </th>
              <th scope="col" className="numero">
                Conversões
              </th>
              <th scope="col" className="numero">
                Taxa
              </th>
            </tr>
          </thead>
          <tbody>
            {[padrao, alternativa].map((linha) => (
              <tr key={linha.variante}>
                <th scope="row">
                  <code className="chave">{linha.variante}</code>
                </th>
                <td className="numero">{formatarNumero(linha.visitantes)}</td>
                <td className="numero">{formatarNumero(linha.exposicoes)}</td>
                <td className="numero">{formatarNumero(linha.convertidos)}</td>
                <td className="numero">{linha.taxa === null ? '—' : formatarTaxa(linha.taxa)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className="diferenca">
        Diferença de <code>{alternativa.variante}</code> sobre <code>{padrao.variante}</code>:{' '}
        <strong>{descreverDiferenca(padrao, alternativa)}</strong>
      </p>
      <p className="nota">
        Taxa = visitantes que converteram depois de ver a variante ÷ visitantes expostos. Recarregar a página não infla
        nenhum dos dois lados. A amostra é pequena: a diferença não basta para declarar vencedor, e este painel não
        declara.
      </p>
    </section>
  )
}
