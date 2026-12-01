import { DesligamentoEmergencia } from '../componentes/DesligamentoEmergencia'
import { LinhaFlag } from '../componentes/LinhaFlag'
import type { MarcaAlteracao } from '../ganchos/useConfiguracao'
import { somarExposicoes } from '../servicos/estado'
import type { AlteracaoFlag, ConfigFlags, LinhaResultado } from '../servicos/tipos'

interface FlagsProps {
  config: ConfigFlags
  resultados: LinhaResultado[]
  ultimaAlteracao: MarcaAlteracao | null
  aoAlterar: (chave: string, alteracao: AlteracaoFlag) => void
  aoDesligar: (chave: string) => void
}

export function Flags({ config, resultados, ultimaAlteracao, aoAlterar, aoDesligar }: FlagsProps) {
  const flagsAtivas = Object.entries(config.flags).filter(([, flag]) => flag.ativa)

  return (
    <section aria-labelledby="titulo-flags">
      <h1 id="titulo-flags" className="titulo-pagina">
        Flags
      </h1>
      <div className="quadro quadro--rolavel">
        <table className="tabela">
          <caption className="visualmente-oculto">Flags, estado, divisão de tráfego e exposições</caption>
          <thead>
            <tr>
              <th scope="col">Flag</th>
              <th scope="col">Estado</th>
              <th scope="col" className="numero">
                Tráfego
              </th>
              <th scope="col" className="numero">
                Exposições
              </th>
              <th scope="col" className="acao">
                Ligada
              </th>
            </tr>
          </thead>
          <tbody>
            {Object.entries(config.flags).map(([chave, flag]) => (
              <LinhaFlag
                // Remounting the saved row restarts its confirmation animation.
                key={ultimaAlteracao?.chave === chave ? `${chave}@${ultimaAlteracao.versao}` : chave}
                chave={chave}
                flag={flag}
                exposicoes={somarExposicoes(resultados, chave)}
                estaConfirmada={ultimaAlteracao?.chave === chave}
                aoAlternar={(alvo, ativa) => aoAlterar(alvo, { ativa })}
              />
            ))}
          </tbody>
        </table>
      </div>
      <p className="nota">
        Versão {config.versao} da configuração. O identificador <code>farol_id</code> é aleatório e não se liga a
        nenhuma pessoa: nenhum dado pessoal é coletado.
      </p>

      <p className="visualmente-oculto" role="status">
        {ultimaAlteracao && `${ultimaAlteracao.chave}: alteração salva na versão ${ultimaAlteracao.versao}`}
      </p>

      <DesligamentoEmergencia flagsAtivas={flagsAtivas} aoDesligar={aoDesligar} />
    </section>
  )
}
