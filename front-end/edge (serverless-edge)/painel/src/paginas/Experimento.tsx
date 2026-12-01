import { ControlePercentual } from '../componentes/ControlePercentual'
import { DesligamentoEmergencia } from '../componentes/DesligamentoEmergencia'
import { SeloEstado } from '../componentes/SeloEstado'
import { TabelaResultado } from '../componentes/TabelaResultado'
import { classificarEstado, descreverTrafego } from '../servicos/estado'
import type { AlteracaoFlag, Flag, LinhaResultado } from '../servicos/tipos'

interface ExperimentoProps {
  chave: string
  flag: Flag
  resultados: LinhaResultado[]
  aoAlterar: (chave: string, alteracao: AlteracaoFlag) => void
  aoAtualizarResultados: () => void
  aoDesligar: (chave: string) => void
}

export function Experimento({
  chave,
  flag,
  resultados,
  aoAlterar,
  aoAtualizarResultados,
  aoDesligar,
}: ExperimentoProps) {
  return (
    <section aria-labelledby="titulo-experimento" className="experimento">
      <a href="#/" className="voltar">
        ← Flags
      </a>
      <header className="experimento__cabecalho">
        <h1 id="titulo-experimento" className="titulo-pagina">
          <code className="chave">{chave}</code>
        </h1>
        <p className="descricao">{flag.descricao}</p>
        <dl className="resumo-flag">
          <div>
            <dt>Estado</dt>
            <dd>
              <SeloEstado estado={classificarEstado(flag)} />
            </dd>
          </div>
          <div>
            <dt>Tráfego</dt>
            <dd>{descreverTrafego(flag)}</dd>
          </div>
          <div>
            <dt>Variantes</dt>
            <dd>
              <code>{flag.variantes[0]}</code> (padrão) · <code>{flag.variantes[1]}</code>
            </dd>
          </div>
        </dl>
      </header>

      <p className="visualmente-oculto" role="status">
        {`${chave}: ${flag.ativa ? 'ligada' : 'desligada'}, tráfego ${descreverTrafego(flag)}`}
      </p>

      <TabelaResultado chave={chave} flag={flag} resultados={resultados} />
      <div>
        <button type="button" className="botao-discreto" onClick={aoAtualizarResultados}>
          Atualizar números
        </button>
      </div>

      <ControlePercentual
        // A new saved value resets the form to what is now stored.
        key={flag.percentual}
        flag={flag}
        aoSalvar={(percentual) => aoAlterar(chave, { percentual })}
      />

      <DesligamentoEmergencia flagsAtivas={flag.ativa ? [[chave, flag]] : []} aoDesligar={aoDesligar} />
    </section>
  )
}
