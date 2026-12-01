import { useCallback, useState } from 'react'
import { useConfiguracao } from './ganchos/useConfiguracao'
import { Entrada } from './paginas/Entrada'
import { Flags } from './paginas/Flags'

// sessionStorage, not localStorage: closing the tab drops the admin token.
const CHAVE_TOKEN = 'farol_token'

interface PainelProps {
  token: string
  aoSair: () => void
  aoRecusarToken: () => void
}

function Painel({ token, aoSair, aoRecusarToken }: PainelProps) {
  const { ambiente, config, resultados, erro, ultimaAlteracao, aplicarAlteracao } = useConfiguracao(
    token,
    aoRecusarToken,
  )

  return (
    <>
      <header className="barra">
        <span className="barra__marca">Farol</span>
        <span className="barra__ambiente">
          Ambiente: <code>{ambiente || '…'}</code>
        </span>
        <button type="button" className="botao-discreto" onClick={aoSair}>
          Sair
        </button>
      </header>
      <main className="conteudo">
        {erro && (
          <p className="aviso" role="alert">
            {erro}
          </p>
        )}
        {config ? (
          <Flags
            config={config}
            resultados={resultados}
            ultimaAlteracao={ultimaAlteracao}
            aoAlterar={aplicarAlteracao}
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
