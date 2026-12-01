import { useRef, useState } from 'react'
import type { Flag } from '../servicos/tipos'

interface DesligamentoEmergenciaProps {
  flagsAtivas: [string, Flag][]
  aoDesligar: (chave: string) => void
}

/**
 * Kept apart from the everyday controls and painted in the risk colour: it is
 * the action people reach for under pressure, so it must be found at a glance
 * and must not be hit by accident.
 */
export function DesligamentoEmergencia({ flagsAtivas, aoDesligar }: DesligamentoEmergenciaProps) {
  const dialogo = useRef<HTMLDialogElement>(null)
  const [chaveEmConfirmacao, setChaveEmConfirmacao] = useState<string | null>(null)

  function pedirConfirmacao(chave: string) {
    setChaveEmConfirmacao(chave)
    dialogo.current?.showModal()
  }

  function confirmar() {
    if (chaveEmConfirmacao) aoDesligar(chaveEmConfirmacao)
    dialogo.current?.close()
  }

  return (
    <section className="emergencia" aria-labelledby="titulo-emergencia">
      <h2 id="titulo-emergencia" className="titulo-secao">
        Desligamento de emergência
      </h2>
      <p className="emergencia__texto">
        Desliga a flag para todo mundo na próxima requisição, sem deploy. Funciona mesmo que alguém tenha salvo outra
        alteração ao mesmo tempo.
      </p>
      {flagsAtivas.length === 0 ? (
        <p className="nota">Nenhuma flag ligada.</p>
      ) : (
        <ul className="emergencia__lista">
          {flagsAtivas.map(([chave]) => (
            <li key={chave}>
              <button type="button" className="botao-risco" onClick={() => pedirConfirmacao(chave)}>
                Desligar <code>{chave}</code>
              </button>
            </li>
          ))}
        </ul>
      )}

      {/*
        The key is not cleared on close on purpose: the close event is queued
        and can land after the next open, wiping the flag just chosen. Every
        open overwrites it anyway.
      */}
      <dialog ref={dialogo} className="dialogo" aria-labelledby="titulo-dialogo">
        <h2 id="titulo-dialogo" className="titulo-secao">
          Desligar <code>{chaveEmConfirmacao}</code> agora?
        </h2>
        <p>Todas as pessoas passam a receber a variante padrão. Experimentos em andamento param de coletar dados.</p>
        <div className="dialogo__acoes">
          <button type="button" className="botao-discreto" onClick={() => dialogo.current?.close()} autoFocus>
            Cancelar
          </button>
          <button type="button" className="botao-risco" onClick={confirmar}>
            Desligar
          </button>
        </div>
      </dialog>
    </section>
  )
}
