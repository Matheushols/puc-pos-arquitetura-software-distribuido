import { useCallback, useState } from 'react'
import { useConfiguracao } from './ganchos/useConfiguracao'
import { useFlagSelecionada } from './ganchos/useRota'
import { Entrada } from './paginas/Entrada'
import { Experimento } from './paginas/Experimento'
import { Flags } from './paginas/Flags'

// sessionStorage, not localStorage: closing the tab drops the admin token.
const CHAVE_TOKEN = 'farol_token'

interface PainelProps {
  token: string
  aoSair: () => void
  aoRecusarToken: () => void
}

function Painel({ token, aoSair, aoRecusarToken }: PainelProps) {
  const { ambiente, config, resultados, erro, ultimaAlteracao, aplicarAlteracao, desligar, recarregar } =
    useConfiguracao(
    token,
    aoRecusarToken,
  )
  const chaveSelecionada = useFlagSelecionada()
  const flagSelecionada = chaveSelecionada ? config?.flags[chaveSelecionada] : undefined

  return (
    <>
      <a className="pular" href="#conteudo">
        Pular para o conteúdo
      </a>
      <header className="barra">
        <span className="barra__marca">Farol</span>
        <span className="barra__ambiente">
          Ambiente: <code>{ambiente || '…'}</code>
        </span>
        <button type="button" className="botao-discreto" onClick={aoSair}>
          Sair
        </button>
      </header>
      <main className="conteudo" id="conteudo" tabIndex={-1}>
        {erro && (
          <p className="aviso" role="alert">
            {erro}
          </p>
        )}
        {config && chaveSelecionada && flagSelecionada ? (
          <Experimento
            chave={chaveSelecionada}
            flag={flagSelecionada}
            resultados={resultados}
            aoAlterar={aplicarAlteracao}
            aoAtualizarResultados={recarregar}
            aoDesligar={desligar}
          />
        ) : config ? (
          <Flags
            config={config}
            resultados={resultados}
            ultimaAlteracao={ultimaAlteracao}
            aoAlterar={aplicarAlteracao}
            aoDesligar={desligar}
          />
        ) : (
          <p className="nota">Carregando…</p>
        )}
      </main>
    </>
  )
}

export function App() {
  const [token, setToken] = useState(() => sessionStorage.getItem(CHAVE_TOKEN))
  const [aviso, setAviso] = useState<string | null>(null)

  const entrar = useCallback((novoToken: string) => {
    sessionStorage.setItem(CHAVE_TOKEN, novoToken)
    setAviso(null)
    setToken(novoToken)
  }, [])

  const sair = useCallback(() => {
    sessionStorage.removeItem(CHAVE_TOKEN)
    setToken(null)
  }, [])

  const recusarToken = useCallback(() => {
    sair()
    setAviso('Token recusado. Confira o valor e tente de novo.')
  }, [sair])

  if (!token) return <Entrada aviso={aviso} aoEntrar={entrar} />
  return <Painel token={token} aoSair={sair} aoRecusarToken={recusarToken} />
}
