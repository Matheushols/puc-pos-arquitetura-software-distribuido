import { useState, type FormEvent } from 'react'

interface EntradaProps {
  aviso: string | null
  aoEntrar: (token: string) => void
}

export function Entrada({ aviso, aoEntrar }: EntradaProps) {
  const [token, setToken] = useState('')

  function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (token.trim()) aoEntrar(token.trim())
  }

  return (
    <main className="entrada">
      <form className="quadro entrada__formulario" onSubmit={enviar}>
        <h1 className="titulo-pagina">Farol</h1>
        <label htmlFor="token">Token de administração</label>
        <input
          id="token"
          type="password"
          autoComplete="off"
          value={token}
          onChange={(evento) => setToken(evento.target.value)}
        />
        {aviso && <p className="aviso">{aviso}</p>}
        <button type="submit" className="botao-primario">
          Entrar
        </button>
      </form>
    </main>
  )
}
